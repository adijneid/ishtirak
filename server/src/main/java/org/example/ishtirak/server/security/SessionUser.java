package org.example.ishtirak.server.security;

import org.example.ishtirak.common.user.Role;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;

/**
 * The authenticated caller of the current request; it is the principal stored in the Spring
 * Security context for REST and gRPC calls alike.
 *
 * @param id       id of the user
 * @param username login name of the user
 * @param role     role of the user, read from the database for this request
 */
public record SessionUser(Integer id, String username, Role role) {

    /**
     * @return this user as an authenticated Spring Security token with the authority ROLE_ADMIN or
     *         ROLE_COLLECTOR, which is what {@code @PreAuthorize("hasRole('ADMIN')")} checks
     */
    public Authentication toAuthentication() {
        return UsernamePasswordAuthenticationToken.authenticated(this, null,
                List.of(new SimpleGrantedAuthority("ROLE_" + role.name())));
    }
}
