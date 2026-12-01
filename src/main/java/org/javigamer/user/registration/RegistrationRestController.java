package org.javigamer.user.registration;

import java.util.Map;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/public/registration")
public class RegistrationRestController {

    private final RegistrationService registrationService;

    public RegistrationRestController(RegistrationService registrationService) {
        this.registrationService = registrationService;
    }

    @PostMapping
    public ResponseEntity<Map<String, String>> register(@Valid @RequestBody RegistrationForm form) {
        registrationService.register(form);
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(Map.of("message", "Revisa tu correo para verificar la cuenta"));
    }

    @PostMapping("/verify-email")
    public Map<String, String> verifyEmail(@Valid @RequestBody TokenForm form) {
        registrationService.verifyEmail(form.getToken());
        return Map.of("message", "Correo verificado correctamente");
    }

    @PostMapping("/resend-verification")
    public ResponseEntity<Map<String, String>> resendVerification(
            @Valid @RequestBody ResendVerificationForm form) {
        registrationService.resendVerification(form.getEmail());
        return ResponseEntity.accepted()
                .body(Map.of("message", "Si existe una cuenta pendiente, recibira un nuevo enlace"));
    }

    @ExceptionHandler(RegistrationException.class)
    ResponseEntity<Map<String, String>> handleRegistrationError(RegistrationException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(Map.of("field", exception.getField(), "error", exception.getMessage()));
    }

    @ExceptionHandler(InvalidVerificationTokenException.class)
    ResponseEntity<Map<String, String>> handleInvalidToken(InvalidVerificationTokenException exception) {
        return ResponseEntity.badRequest().body(Map.of("error", exception.getMessage()));
    }
}
