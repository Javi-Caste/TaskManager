package org.javigamer.user.settings;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

import org.javigamer.user.CurrentUser;
import org.javigamer.user.CurrentUserResolver;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Presenta y procesa las opciones de cuenta disponibles para la sesión autenticada.
 *
 * <p>Los cambios que alteran las credenciales con las que se identifica una sesión
 * (usuario, correo o contraseña) terminan la sesión actual para evitar que continúe
 * usando datos obsoletos.</p>
 */
@Controller
public class AccountSettingsController {

    private final AccountSettingsService accountSettingsService;
    private final CurrentUserResolver currentUserResolver;

    public AccountSettingsController(
            AccountSettingsService accountSettingsService,
            CurrentUserResolver currentUserResolver) {
        this.accountSettingsService = accountSettingsService;
        this.currentUserResolver = currentUserResolver;
    }

    @GetMapping("/app/settings")
    public String settings(Model model, Authentication authentication) {
        AccountSettingsService.AccountSettings settings = accountSettingsService
                .getSettings(currentUserResolver.resolve(authentication));
        model.addAttribute("profileUpdateForm", profileForm(settings));
        model.addAttribute("passwordChangeForm", new PasswordChangeForm());
        model.addAttribute("accountSettings", settings);
        return "account/settings";
    }

    @PostMapping("/app/settings/profile")
    public String updateProfile(
            @Valid @ModelAttribute("profileUpdateForm") ProfileUpdateForm form,
            BindingResult bindingResult,
            Model model,
            Authentication authentication,
            HttpServletRequest request,
            HttpServletResponse response,
            RedirectAttributes redirectAttributes) {
        CurrentUser currentUser = currentUserResolver.resolve(authentication);
        if (bindingResult.hasErrors()) {
            populateSettingsModel(model, currentUser, form, new PasswordChangeForm());
            return "account/settings";
        }

        AccountSettingsService.ProfileUpdateResult result;
        try {
            result = accountSettingsService.updateProfile(currentUser, form);
        } catch (AccountSettingsException exception) {
            bindingResult.rejectValue(exception.getField(), "accountSettings", exception.getMessage());
            populateSettingsModel(model, currentUser, form, new PasswordChangeForm());
            return "account/settings";
        }

        if (result.logoutRequired()) {
            // El principal de Spring Security conserva el usuario anterior hasta una nueva autenticación.
            new SecurityContextLogoutHandler().logout(request, response, authentication);
            String message = result.emailVerificationRequired()
                    ? "profileUpdatedVerificationRequired"
                    : "profileUpdated";
            return "redirect:/login?" + message;
        }

        redirectAttributes.addFlashAttribute("successMessage", "No hay cambios para guardar");
        return "redirect:/app/settings";
    }

    @PostMapping("/app/settings/password")
    public String changePassword(
            @Valid @ModelAttribute("passwordChangeForm") PasswordChangeForm form,
            BindingResult bindingResult,
            Model model,
            Authentication authentication,
            HttpServletRequest request,
            HttpServletResponse response) {
        CurrentUser currentUser = currentUserResolver.resolve(authentication);
        if (bindingResult.hasErrors()) {
            populateSettingsModel(model, currentUser, new ProfileUpdateForm(), form);
            return "account/settings";
        }

        try {
            accountSettingsService.changePassword(currentUser, form);
        } catch (AccountSettingsException exception) {
            bindingResult.rejectValue(exception.getField(), "accountSettings", exception.getMessage());
            populateSettingsModel(model, currentUser, new ProfileUpdateForm(), form);
            return "account/settings";
        }

        new SecurityContextLogoutHandler().logout(request, response, authentication);
        return "redirect:/login?passwordChanged";
    }

    /**
     * Reconstruye ambos formularios al volver a renderizar la vista tras un error.
     * Así, un error en un formulario no elimina los datos del otro.
     */
    private void populateSettingsModel(
            Model model,
            CurrentUser currentUser,
            ProfileUpdateForm profileUpdateForm,
            PasswordChangeForm passwordChangeForm) {
        AccountSettingsService.AccountSettings settings = accountSettingsService.getSettings(currentUser);
        if (profileUpdateForm.getUsername() == null) {
            profileUpdateForm = profileForm(settings);
        }
        model.addAttribute("profileUpdateForm", profileUpdateForm);
        model.addAttribute("passwordChangeForm", passwordChangeForm);
        model.addAttribute("accountSettings", settings);
    }

    private ProfileUpdateForm profileForm(AccountSettingsService.AccountSettings settings) {
        ProfileUpdateForm form = new ProfileUpdateForm();
        form.setUsername(settings.username());
        form.setEmail(settings.email());
        return form;
    }
}
