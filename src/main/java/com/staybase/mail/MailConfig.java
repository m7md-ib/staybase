package com.staybase.mail;

import com.staybase.shared.StayBaseProperties;
import java.nio.file.Path;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSender;

@Configuration
class MailConfig {

    @Bean
    Mailer mailer(StayBaseProperties properties, JavaMailSender sender) {
        String directory = properties.mail().directory();
        return directory == null || directory.isBlank()
                ? new SmtpMailer(sender, properties)
                : new FileMailer(Path.of(directory));
    }
}
