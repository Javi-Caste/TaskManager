package org.javigamer.user.mail;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

@Service
@Profile({ "dev", "test" })
public class LoggingEmailService implements EmailService {

    private static final Logger logger = LoggerFactory.getLogger(LoggingEmailService.class);

    @Override
    public void sendVerificationEmail(String recipientEmail, String username, String verificationUrl) {
        logger.info("Verificacion local para {}: {}", username, verificationUrl);
    }

    @Override
    public void sendPasswordResetEmail(String recipientEmail, String username, String resetUrl) {
        logger.info("Restablecimiento local para {}: {}", username, resetUrl);
    }
}
