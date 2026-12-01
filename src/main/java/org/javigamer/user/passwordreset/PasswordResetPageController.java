package org.javigamer.user.passwordreset;

import jakarta.validation.Valid;

import org.javigamer.user.settings.AccountSettingsException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Expone el flujo público de recuperación de contraseña.
 *
 * <p>La respuesta a una solicitud de enlace es deliberadamente genérica para no
 * revelar si un correo está registrado.</p>
 */
@Controller
public class PasswordResetPageController {

    private final PasswordResetService passwordResetService;

    public PasswordResetPageController(PasswordResetService passwordResetService) {
        this.passwordResetService = passwordResetService;
    }

    @GetMapping("/forgot-password")
    public String forgotPasswordForm(Model model) {
        model.addAttribute("passwordResetRequestForm", new PasswordResetRequestForm());
        return "auth/forgot-password";
    }

    @PostMapping("/forgot-password")
    public String requestReset(
            @Valid @ModelAttribute("passwordResetRequestForm") PasswordResetRequestForm form,
            BindingResult bindingResult,
            RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            return "auth/forgot-password";
        }

        passwordResetService.requestReset(form.getEmail());
        // El mismo mensaje se muestra tanto si la cuenta existe como si no.
        redirectAttributes.addFlashAttribute("successMessage",
                "Si existe una cuenta activa para ese correo, recibiras un enlace de restablecimiento");
        return "redirect:/forgot-password";
    }

    @GetMapping("/reset-password")
    public String resetPasswordForm(@RequestParam String token, Model model) {
        // El token se valida al enviar el formulario para no consumirlo al abrir el enlace.
        PasswordResetForm form = new PasswordResetForm();
        form.setToken(token);
        model.addAttribute("passwordResetForm", form);
        return "auth/reset-password";
    }

    @PostMapping("/reset-password")
    public String resetPassword(
            @Valid @ModelAttribute("passwordResetForm") PasswordResetForm form,
            BindingResult bindingResult,
            Model model) {
        if (bindingResult.hasErrors()) {
            return "auth/reset-password";
        }

        try {
            passwordResetService.resetPassword(form);
        } catch (AccountSettingsException | InvalidPasswordResetTokenException exception) {
            String field = exception instanceof AccountSettingsException accountException
                    ? accountException.getField()
                    : "token";
            bindingResult.rejectValue(field, "passwordReset", exception.getMessage());
            model.addAttribute("passwordResetForm", form);
            return "auth/reset-password";
        }

        return "redirect:/login?passwordReset";
    }
}
