package com.staybase.shared;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.web.filter.OncePerRequestFilter;

/** Slows down automated guessing on the public account forms. */
class AccountFormLimitFilter extends OncePerRequestFilter {

    private static final Set<String> PATHS = Set.of("/login", "/register", "/reset-password", "/reset-password/new");

    private final RequestLimiter limiter;

    AccountFormLimitFilter(int attemptsPerMinute) {
        limiter = new RequestLimiter(attemptsPerMinute);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        boolean limited = "POST".equals(request.getMethod()) && PATHS.contains(request.getServletPath());
        if (limited && !limiter.allow(request.getRemoteAddr(), System.currentTimeMillis())) {
            response.sendError(HttpStatus.TOO_MANY_REQUESTS.value());
            return;
        }
        chain.doFilter(request, response);
    }
}
