package org.javigamer.track;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.UUID;

import org.javigamer.user.EmailAddressProtector;
import org.javigamer.user.Role;
import org.javigamer.user.UserAccount;
import org.javigamer.user.UserAccountRepository;
import org.javigamer.user.mail.EmailService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AccountSecurityIntegrationTest {

    private static final String OLD_PASSWORD = "OldPassword1!";
    private static final String NEW_PASSWORD = "NewPassword1!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private EmailAddressProtector emailAddressProtector;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockitoBean
    private EmailService emailService;

    @BeforeEach
    void resetEmailService() {
        reset(emailService);
    }

    @Test
    void passwordResetChangesPasswordAndInvalidatesTheToken() throws Exception {
        TestAccount account = createVerifiedAccount();

        mockMvc.perform(post("/forgot-password")
                        .with(csrf())
                        .param("email", account.email()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/forgot-password"));
        String token = captureToken(false);

        mockMvc.perform(post("/reset-password")
                        .with(csrf())
                        .param("token", token)
                        .param("password", NEW_PASSWORD)
                        .param("passwordConfirmation", NEW_PASSWORD))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?passwordReset"));

        UserAccount updatedAccount = userAccountRepository.findByUsername(account.username()).orElseThrow();
        assertThat(passwordEncoder.matches(NEW_PASSWORD, updatedAccount.getPassword())).isTrue();

        mockMvc.perform(get("/tasks").with(httpBasic(account.username(), OLD_PASSWORD)))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/tasks").with(httpBasic(account.username(), NEW_PASSWORD)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/reset-password")
                        .with(csrf())
                        .param("token", token)
                        .param("password", NEW_PASSWORD)
                        .param("passwordConfirmation", NEW_PASSWORD))
                .andExpect(status().isOk());
    }

    @Test
    void authenticatedPasswordChangeRequiresCurrentPasswordAndLogsInWithNewOne() throws Exception {
        TestAccount account = createVerifiedAccount();

        mockMvc.perform(post("/forgot-password")
                        .with(csrf())
                        .param("email", account.email()))
                .andExpect(status().is3xxRedirection());
        String pendingResetToken = captureToken(false);
        reset(emailService);

        mockMvc.perform(post("/app/settings/password")
                        .with(httpBasic(account.username(), OLD_PASSWORD))
                        .with(csrf())
                        .param("currentPassword", OLD_PASSWORD)
                        .param("password", NEW_PASSWORD)
                        .param("passwordConfirmation", NEW_PASSWORD))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?passwordChanged"));

        mockMvc.perform(get("/tasks").with(httpBasic(account.username(), OLD_PASSWORD)))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/tasks").with(httpBasic(account.username(), NEW_PASSWORD)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/reset-password")
                        .with(csrf())
                        .param("token", pendingResetToken)
                        .param("password", "AnotherPassword1!")
                        .param("passwordConfirmation", "AnotherPassword1!"))
                .andExpect(status().isOk());
    }

    @Test
    void changingEmailDisablesAccountUntilNewEmailIsVerified() throws Exception {
        TestAccount account = createVerifiedAccount();
        String newEmail = "new-" + UUID.randomUUID() + "@example.test";

        mockMvc.perform(post("/app/settings/profile")
                        .with(httpBasic(account.username(), OLD_PASSWORD))
                        .with(csrf())
                        .param("username", account.username())
                        .param("email", newEmail))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?profileUpdatedVerificationRequired"));

        UserAccount updatedAccount = userAccountRepository.findByUsername(account.username()).orElseThrow();
        assertThat(updatedAccount.isEnabled()).isFalse();
        assertThat(updatedAccount.isEmailVerified()).isFalse();
        assertThat(emailAddressProtector.decrypt(updatedAccount.getEmailCiphertext())).isEqualTo(newEmail);
        String token = captureToken(true);

        mockMvc.perform(get("/verify-email").param("token", token))
                .andExpect(status().isOk());
        assertThat(userAccountRepository.findByUsername(account.username()).orElseThrow().isEnabled()).isTrue();
    }

    private TestAccount createVerifiedAccount() {
        String identifier = UUID.randomUUID().toString();
        String username = "user-" + identifier;
        String email = identifier + "@example.test";
        UserAccount account = new UserAccount(
                username,
                emailAddressProtector.protect(email),
                passwordEncoder.encode(OLD_PASSWORD),
                Role.USER);
        account.markEmailVerified(LocalDateTime.now());
        userAccountRepository.save(account);
        return new TestAccount(username, email);
    }

    private String captureToken(boolean verification) {
        ArgumentCaptor<String> urlCaptor = ArgumentCaptor.forClass(String.class);
        if (verification) {
            verify(emailService).sendVerificationEmail(anyString(), anyString(), urlCaptor.capture());
        } else {
            verify(emailService).sendPasswordResetEmail(anyString(), anyString(), urlCaptor.capture());
        }
        return urlCaptor.getValue().substring(urlCaptor.getValue().indexOf("token=") + "token=".length());
    }

    private record TestAccount(String username, String email) {
    }
}
