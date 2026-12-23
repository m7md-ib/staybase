package com.staybase.mail;

import com.staybase.shared.StayBaseProperties;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

class SmtpMailer implements Mailer {

    private final JavaMailSender sender;
    private final StayBaseProperties properties;

    SmtpMailer(JavaMailSender sender, StayBaseProperties properties) {
        this.sender = sender;
        this.properties = properties;
    }

    @Override
    public void send(String to, String subject, String text) {
        var message = new SimpleMailMessage();
        message.setFrom(properties.mail().from());
        message.setTo(to);
        message.setSubject(subject);
        message.setText(text);
        sender.send(message);
    }
}
