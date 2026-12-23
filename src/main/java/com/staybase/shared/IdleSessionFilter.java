package com.staybase.shared;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Open pages ask for alerts every few seconds, which alone would keep a session alive for ever. This ends the
 * session when the person did nothing for as long as the session may be idle (N11).
 */
class IdleSessionFilter extends OncePerRequestFilter {

    static final String LAST_ACTIVITY = "lastActivity";

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        HttpSession session = request.getSession(false);
        if (session != null) {
            long now = System.currentTimeMillis();
            boolean automatic = "/alerts".equals(request.getServletPath());
            Long last = (Long) session.getAttribute(LAST_ACTIVITY);
            if (automatic && last != null && now - last >= session.getMaxInactiveInterval() * 1000L) {
                session.invalidate();
                response.setStatus(HttpStatus.UNAUTHORIZED.value());
                return;
            }
            if (!automatic || last == null) {
                session.setAttribute(LAST_ACTIVITY, now);
            }
        }
        chain.doFilter(request, response);
    }
}
