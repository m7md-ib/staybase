package com.staybase.shared;

import com.staybase.account.Role;
import com.staybase.account.SignedInUser;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.session.SessionRegistryImpl;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import org.springframework.security.web.savedrequest.DefaultSavedRequest;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;
import org.springframework.security.web.savedrequest.SavedRequest;
import org.springframework.security.web.session.HttpSessionEventPublisher;

@Configuration
public class SecurityConfig {

    private static final String CONTENT_POLICY = "default-src 'self'; img-src 'self' data:; object-src 'none';"
            + " base-uri 'self'; form-action 'self'; frame-ancestors 'none'";

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http, StayBaseProperties properties, SessionRegistry sessionRegistry) throws Exception {
        return http.authorizeHttpRequests(
                        requests -> requests.dispatcherTypeMatchers(DispatcherType.ERROR, DispatcherType.FORWARD)
                                .permitAll()
                                .requestMatchers(
                                        "/",
                                        "/search",
                                        "/register",
                                        // Dishes, opened from a printed QR code.
                                        "/menu/**",
                                        "/login",
                                        "/reset-password/**",
                                        "/css/**",
                                        "/fonts/**",
                                        "/js/**",
                                        // Signed by the payment provider instead of a login.
                                        "/webhooks/payment",
                                        // Exists in the dev profile only.
                                        "/fake-gateway")
                                .permitAll()
                                .requestMatchers("/bookings/**", "/notifications", "/profile")
                                .hasRole("GUEST")
                                .requestMatchers("/desk/**")
                                .hasRole("RECEPTIONIST")
                                .requestMatchers("/manage/**")
                                .hasRole("MANAGER")
                                .anyRequest()
                                .authenticated())
                .formLogin(form -> form.loginPage("/login")
                        .failureUrl("/login?error")
                        .successHandler((request, response, authentication) -> {
                            var user = (SignedInUser) authentication.getPrincipal();
                            String booking = user.getRole() == Role.GUEST ? startedBooking(request, response) : null;
                            response.sendRedirect(
                                    booking != null
                                            ? booking
                                            : request.getContextPath()
                                                    + user.getRole().homePath());
                        }))
                .logout(logout -> logout.logoutSuccessUrl("/login?logout"))
                .sessionManagement(session -> session.sessionConcurrency(
                        // Unlimited sessions; the registry only lets us end them after a password change.
                        limit -> limit.maximumSessions(-1)
                                .sessionRegistry(sessionRegistry)
                                .expiredUrl("/login?expired")))
                .exceptionHandling(errors -> errors.accessDeniedHandler((request, response, denied) -> {
                    // A form left open past the idle limit has no valid token any more: ask to log in again.
                    if (denied instanceof CsrfException) {
                        response.sendRedirect(request.getContextPath() + "/login?expired");
                    } else {
                        response.sendError(HttpStatus.FORBIDDEN.value());
                    }
                }))
                .csrf(csrf -> csrf.ignoringRequestMatchers("/webhooks/payment"))
                .headers(headers -> headers.contentSecurityPolicy(csp -> csp.policyDirectives(CONTENT_POLICY))
                        .referrerPolicy(referrer -> referrer.policy(ReferrerPolicy.NO_REFERRER)))
                .addFilterBefore(new IdleSessionFilter(), CsrfFilter.class)
                .addFilterBefore(new AccountFormLimitFilter(properties.attemptsPerMinute()), CsrfFilter.class)
                .build();
    }

    /** Where a visitor was when asked to log in, if that was booking a room; otherwise null. */
    private static String startedBooking(HttpServletRequest request, HttpServletResponse response) {
        SavedRequest saved = new HttpSessionRequestCache().getRequest(request, response);
        if (!(saved instanceof DefaultSavedRequest page)
                || !page.getRequestURI().equals(request.getContextPath() + "/bookings/new")) {
            return null;
        }
        return page.getRequestURI() + (page.getQueryString() == null ? "" : "?" + page.getQueryString());
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    SessionRegistry sessionRegistry() {
        return new SessionRegistryImpl();
    }

    @Bean
    HttpSessionEventPublisher httpSessionEventPublisher() {
        return new HttpSessionEventPublisher();
    }
}
