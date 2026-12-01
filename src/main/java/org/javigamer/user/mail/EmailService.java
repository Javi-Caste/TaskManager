package org.javigamer.user.mail;

public interface EmailService {

    void sendVerificationEmail(String recipientEmail, String username, String verificationUrl);

    void sendPasswordResetEmail(String recipientEmail, String username, String resetUrl);
}
