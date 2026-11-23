package org.javigamer.user;

public interface EmailService {

    void sendVerificationEmail(String recipientEmail, String username, String verificationUrl);
}
