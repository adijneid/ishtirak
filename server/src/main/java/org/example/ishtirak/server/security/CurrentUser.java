package org.example.ishtirak.server.security;

import org.example.ishtirak.server.exception.UnauthorizedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Gives services access to the authenticated caller. The Spring Security context is filled by
 * JwtAuthenticationFilter for REST calls and by GrpcAuthInterceptor for gRPC calls, so a service
 * does not need to know how the call came in.
 */
public final class CurrentUser {

    /** Not instantiable: the class only has a static method. */
    private CurrentUser() {
    }

    /**
     * Reads the principal of the current thread's Spring Security context.
     *
     * @return the user who makes the current call
     * @throws UnauthorizedException 401 UNAUTHORIZED if the call is not authenticated
     */
    public static SessionUser get() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof SessionUser user)) {
            throw new UnauthorizedException("UNAUTHORIZED", "Not logged in");
        }
        return user;
    }
}
