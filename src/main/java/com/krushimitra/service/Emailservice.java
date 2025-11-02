package com.krushimitra.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async; //
import org.springframework.stereotype.Service;

@Service
public class Emailservice {

    private final JavaMailSender javaMailSender;

    @Autowired
    public Emailservice(JavaMailSender javaMailSender) {
        this.javaMailSender = javaMailSender;
    }

    /**
     * The core method to send the Password Reset Email.
     * Running asynchronously ensures the calling transaction (token saving) is not rolled back if mail fails.
     */
    @Async // <--- FINAL FIX: Email sending will run on a new thread
    public void sendResetPasswordEmail(String toEmail, String token) {

        // The URL the user will click on (You have correctly set this to a local URL)
        String resetUrl = "http://127.0.0.1:5500/frontend/reset-password.html?token=" + token;

        SimpleMailMessage message = new SimpleMailMessage();

        message.setTo(toEmail);
        message.setSubject("Password Reset Request for Krushimitra Account");

        // Constructing the email body
        String body = "Dear User,\n\n"
                + "We received a request to reset the password for your Krushimitra account.\n\n"
                + "Please click the link below to set a new password:\n"
                + resetUrl + "\n\n"
                + "This link will expire in 24 hours for security reasons.\n"
                + "If you did not request a password reset, please ignore this email.\n\n"
                + "Thank you,\n"
                + "The Krushimitra Team";

        message.setText(body);

        // Sending the email
        javaMailSender.send(message);


    }
}