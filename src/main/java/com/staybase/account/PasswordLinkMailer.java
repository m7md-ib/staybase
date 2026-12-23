package com.staybase.account;

import com.staybase.mail.Mailer;
import com.staybase.shared.StayBaseProperties;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.MessageSource;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/** Sends the link only after the account and token are safely saved. */
@Component
class PasswordLinkMailer {

    private static final Logger log = LoggerFactory.getLogger(PasswordLinkMailer.class);

    private final Mailer mailer;
    private final MessageSource messages;
    private final StayBaseProperties properties;

    PasswordLinkMailer(Mailer mailer, MessageSource messages, StayBaseProperties properties) {
        this.mailer = mailer;
        this.messages = messages;
        this.properties = properties;
    }

    @Async
    @TransactionalEventListener
    public void send(PasswordLinkCreated event) {
        Locale locale = Locale.forLanguageTag(event.language());
        String kind = event.invitation() ? "mail.invitation" : "mail.reset";
        String link = properties.baseUrl() + "/reset-password/new?lang=" + event.language() + "&token=" + event.token();
        try {
            mailer.send(
                    event.email(),
                    messages.getMessage(kind + ".subject", null, locale),
                    messages.getMessage(kind + ".body", new Object[] {link}, locale));
        } catch (RuntimeException e) {
            // The cause can contain the address, so only its type is logged. The user can ask for a new link.
            log.error(
                    "Password email failed for user {}: {}",
                    event.userId(),
                    e.getClass().getName());
        }
    }
}
