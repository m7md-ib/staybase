package com.staybase.account;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Async;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Emailed links for choosing a password: after forgetting it, or for a new employee. */
@Service
public class PasswordLinkService {

    private static final Duration RESET_VALIDITY = Duration.ofMinutes(30);
    private static final Duration INVITATION_VALIDITY = Duration.ofHours(24);
    private static final Duration MIN_INTERVAL = Duration.ofMinutes(1);

    private final AppUserRepository users;
    private final PasswordResetTokenRepository tokens;
    private final PasswordEncoder passwords;
    private final ApplicationEventPublisher events;
    private final UserSessions sessions;
    private final SecureRandom random = new SecureRandom();

    public PasswordLinkService(
            AppUserRepository users,
            PasswordResetTokenRepository tokens,
            PasswordEncoder passwords,
            ApplicationEventPublisher events,
            UserSessions sessions) {
        this.users = users;
        this.tokens = tokens;
        this.passwords = passwords;
        this.events = events;
        this.sessions = sessions;
    }

    /** Runs in the background, so the response time does not reveal whether the account exists. */
    @Async
    @Transactional
    public void requestReset(String email) {
        users.findByEmail(ContactDetails.email(email))
                .filter(AppUser::isEnabled)
                .filter(user -> !tokens.existsByUserIdAndCreatedAtAfter(
                        user.getId(), Instant.now().minus(MIN_INTERVAL)))
                .ifPresent(user -> createLink(user, RESET_VALIDITY, false));
    }

    void sendInvitation(AppUser user) {
        createLink(user, INVITATION_VALIDITY, true);
    }

    @Transactional(readOnly = true)
    public boolean isUsable(String token) {
        return tokens.findByTokenHash(hash(token))
                .filter(found -> found.isUsable(Instant.now()))
                .isPresent();
    }

    /** Returns false when the link is unknown, used or expired. */
    @Transactional
    public boolean changePassword(String token, String newPassword) {
        byte[] hash = hash(token);
        Instant now = Instant.now();
        if (tokens.markUsed(hash, now) == 0) {
            return false;
        }
        Long userId = tokens.findByTokenHash(hash).orElseThrow().getUserId();
        tokens.cancelAll(userId, now);
        users.findById(userId).orElseThrow().changePassword(passwords.encode(newPassword));
        sessions.endAll(userId);
        return true;
    }

    private void createLink(AppUser user, Duration validity, boolean invitation) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Instant now = Instant.now();
        tokens.save(new PasswordResetToken(user.getId(), hash(token), now, now.plus(validity)));
        events.publishEvent(
                new PasswordLinkCreated(user.getId(), user.getEmail(), user.getLanguage(), token, invitation));
    }

    private static byte[] hash(String token) {
        try {
            return MessageDigest.getInstance("SHA-256")
                    .digest((token == null ? "" : token).getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }
}
