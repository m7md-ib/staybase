package com.staybase.account;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Finds users by email or phone, and locks an account after repeated wrong passwords. */
@Service
public class LoginService implements UserDetailsService {

    static final int MAX_FAILURES = 5;
    static final Duration LOCK_TIME = Duration.ofMinutes(15);

    private final AppUserRepository users;

    public LoginService(AppUserRepository users) {
        this.users = users;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String emailOrPhone) {
        return find(emailOrPhone)
                .map(SignedInUser::new)
                .orElseThrow(() -> new UsernameNotFoundException("Unknown email or phone"));
    }

    @EventListener
    @Transactional
    public void onWrongPassword(AuthenticationFailureBadCredentialsEvent event) {
        Instant now = Instant.now();
        find(event.getAuthentication().getName())
                .ifPresent(user -> users.recordFailedLogin(user.getId(), MAX_FAILURES, now, now.plus(LOCK_TIME)));
    }

    @EventListener
    @Transactional
    public void onSuccess(AuthenticationSuccessEvent event) {
        if (event.getAuthentication().getPrincipal() instanceof SignedInUser user) {
            users.clearFailedLogins(user.getId());
        }
    }

    private Optional<AppUser> find(String emailOrPhone) {
        return emailOrPhone.contains("@")
                ? users.findByEmail(ContactDetails.email(emailOrPhone))
                : users.findByPhone(ContactDetails.phone(emailOrPhone));
    }
}
