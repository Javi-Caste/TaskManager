package org.javigamer.user.mail;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
@Profile("smtp")
public class SmtpEmailService implements EmailService {

    private final JavaMailSender mailSender;
    private final String from;

    public SmtpEmailService(JavaMailSender mailSender, @Value("${app.mail.from}") String from) {
        this.mailSender = mailSender;
        this.from = from;
    }

    @Override
    public void sendVerificationEmail(String recipientEmail, String username, String verificationUrl) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(recipientEmail);
        message.setSubject("Confirma tu cuenta de Track");
        message.setText("Hola " + username + ",\n\nConfirma tu cuenta abriendo este enlace:\n"
                + verificationUrl + "\n\nEl enlace vence en 24 horas.");
        mailSender.send(message);
    }

    @Override
    public void sendPasswordResetEmail(String recipientEmail, String username, String resetUrl) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(recipientEmail);
        message.setSubject("Restablece tu contrasena de Track");
        message.setText("Hola " + username + ",\n\nPuedes establecer una contrasena nueva aqui:\n"
                + resetUrl + "\n\nEl enlace vence en 30 minutos.");
        mailSender.send(message);
    }
}
