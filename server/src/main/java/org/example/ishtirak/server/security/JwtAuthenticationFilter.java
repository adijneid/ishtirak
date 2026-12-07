package org.example.ishtirak.server.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.example.ishtirak.server.auth.AuthService;
import org.example.ishtirak.server.exception.ApiException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Stateless JWT authentication of the REST API. For every /api/** request except the login it reads
 * "Authorization: Bearer token", has the token and the account checked, and puts the caller in the
 * Spring Security context for the duration of the request. Nothing is stored in an HTTP session.
 * <ul>
 *   <li>no token: the request continues unauthenticated and the entry point answers 401 UNAUTHORIZED;</li>
 *   <li>bad or expired token: 401 INVALID_TOKEN / TOKEN_EXPIRED;</li>
 *   <li>disabled account: 403 ACCOUNT_DISABLED.</li>
 * </ul>
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {
    private static final String BEARER = "Bearer ";

    private final AuthService authService;
    private final SecurityErrors errors;

    /**
     * @param authService verifies the token and reads the account
     * @param errors      writes the error body when the token is refused
     */
    public JwtAuthenticationFilter(AuthService authService, SecurityErrors errors) {
        this.authService = authService;
        this.errors = errors;
    }

    /**
     * @param request the incoming request
     * @return true for requests this filter leaves alone: everything outside /api and the login itself
     */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getServletPath();
        return !path.startsWith("/api/") || path.equals("/api/auth/login");
    }

    /**
     * @param request  the incoming request
     * @param response the response, written here only when the token is refused
     * @param chain    the rest of the filter chain
     * @throws ServletException if a later filter fails
     * @throws IOException      if the request or response cannot be read or written
     */
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith(BEARER)) {
            try {
                SessionUser user = authService.authenticate(header.substring(BEARER.length()).trim());
                SecurityContextHolder.getContext().setAuthentication(user.toAuthentication());
            } catch (ApiException e) {
                SecurityContextHolder.clearContext();
                errors.write(response, e);
                return;
            }
        }
        chain.doFilter(request, response);
    }
}
