package com.staybase.account;

import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.stereotype.Component;

/** Logs a user out everywhere, after a password change or when the account is switched off. */
@Component
public class UserSessions {

    private final SessionRegistry registry;

    public UserSessions(SessionRegistry registry) {
        this.registry = registry;
    }

    public void endAll(Long userId) {
        registry.getAllPrincipals().stream()
                .filter(principal ->
                        principal instanceof SignedInUser user && user.getId().equals(userId))
                .flatMap(principal -> registry.getAllSessions(principal, false).stream())
                .forEach(SessionInformation::expireNow);
    }
}
