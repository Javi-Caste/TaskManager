package org.javigamer.user.registration;

import jakarta.validation.Valid;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class RegistrationPageController {

    private final RegistrationService registrationService;

    public RegistrationPageController(RegistrationService registrationService) {
        this.registrationService = registrationService;
    }

    @GetMapping("/login")
    public String loginPage() {
        return "auth/login";
    }

    @GetMapping("/register")
    public String registrationForm(Model model) {
        model.addAttribute("registrationForm", new RegistrationForm());
        return "auth/register";
    }

    @PostMapping("/register")
    public String register(
            @Valid @ModelAttribute("registrationForm") RegistrationForm form,
            BindingResult bindingResult,
            Model model) {
        if (bindingResult.hasErrors()) {
            return "auth/register";
        }

        try {
            registrationService.register(form);
        } catch (RegistrationException exception) {
            bindingResult.rejectValue(exception.getField(), "registration", exception.getMessage());
            return "auth/register";
        }

        return "redirect:/register/confirmation";
    }

    @GetMapping("/register/confirmation")
    public String registrationConfirmation() {
        return "auth/registration-confirmation";
    }

    @GetMapping("/verify-email")
    public String verifyEmail(@RequestParam String token, Model model) {
        try {
            registrationService.verifyEmail(token);
            model.addAttribute("verificationSuccessful", true);
        } catch (InvalidVerificationTokenException exception) {
            model.addAttribute("verificationSuccessful", false);
            model.addAttribute("errorMessage", exception.getMessage());
        }
        return "auth/verification-result";
    }

    @GetMapping("/resend-verification")
    public String resendVerificationForm(Model model) {
        model.addAttribute("resendVerificationForm", new ResendVerificationForm());
        return "auth/resend-verification";
    }

    @PostMapping("/resend-verification")
    public String resendVerification(
            @Valid @ModelAttribute("resendVerificationForm") ResendVerificationForm form,
            BindingResult bindingResult,
            RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            return "auth/resend-verification";
        }

        registrationService.resendVerification(form.getEmail());
        redirectAttributes.addFlashAttribute("successMessage",
                "Si existe una cuenta pendiente, recibiras un nuevo enlace de verificacion");
        return "redirect:/resend-verification";
    }
}
