package org.javigamer.track;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.javigamer.user.EmailAddressProtector;
import org.javigamer.user.UserAccount;
import org.javigamer.user.UserAccountRepository;
import org.javigamer.user.mail.EmailService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RegistrationIntegrationTest {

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
    void publicApiRegistersDisabledAccountWithProtectedEmailAndVerifiesIt() throws Exception {
        String identifier = UUID.randomUUID().toString();
        String username = "user-" + identifier;
        String email = identifier + "@example.test";
        String password = "ValidPassword1!";

        mockMvc.perform(post("/api/public/registration")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registrationJson(username, email, password)))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.message").value("Revisa tu correo para verificar la cuenta"));

        UserAccount account = userAccountRepository.findByEmailLookupHash(emailAddressProtector.hmac(email)).orElseThrow();
        assertThat(account.getUsername()).isEqualTo(username);
        assertThat(account.isEnabled()).isFalse();
        assertThat(account.isEmailVerified()).isFalse();
        assertThat(account.getEmailCiphertext()).isNotEqualTo(email);
        assertThat(emailAddressProtector.decrypt(account.getEmailCiphertext())).isEqualTo(email);
        assertThat(passwordEncoder.matches(password, account.getPassword())).isTrue();

        mockMvc.perform(get("/tasks").with(httpBasic(username, password)))
                .andExpect(status().isUnauthorized());

        String token = captureToken();
        mockMvc.perform(get("/verify-email").param("token", token))
                .andExpect(status().isOk());

        UserAccount verifiedAccount = userAccountRepository.findByEmailLookupHash(emailAddressProtector.hmac(email))
                .orElseThrow();
        assertThat(verifiedAccount.isEnabled()).isTrue();
        assertThat(verifiedAccount.isEmailVerified()).isTrue();

        mockMvc.perform(get("/tasks").with(httpBasic(username, password)))
                .andExpect(status().isOk());
    }

    @Test
    void resendingVerificationInvalidatesThePreviousToken() throws Exception {
        String identifier = UUID.randomUUID().toString();
        String email = identifier + "@example.test";
        String password = "ValidPassword1!";

        mockMvc.perform(post("/register")
                        .with(csrf())
                        .param("username", "user-" + identifier)
                        .param("email", email)
                        .param("password", password)
                        .param("passwordConfirmation", password))
                .andExpect(status().is3xxRedirection());
        String firstToken = captureToken();

        reset(emailService);
        mockMvc.perform(post("/api/public/registration/resend-verification")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\"}"))
                .andExpect(status().isAccepted());
        String secondToken = captureToken();
        assertThat(secondToken).isNotEqualTo(firstToken);

        mockMvc.perform(post("/api/public/registration/verify-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + firstToken + "\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/public/registration/verify-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + secondToken + "\"}"))
                .andExpect(status().isOk());
    }

    private String captureToken() {
        ArgumentCaptor<String> urlCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailService).sendVerificationEmail(anyString(), anyString(), urlCaptor.capture());
        return urlCaptor.getValue().substring(urlCaptor.getValue().indexOf("token=") + "token=".length());
    }

    private String registrationJson(String username, String email, String password) {
        return """
                {
                  "username": "%s",
                  "email": "%s",
                  "password": "%s",
                  "passwordConfirmation": "%s"
                }
                """.formatted(username, email, password, password);
    }
}
