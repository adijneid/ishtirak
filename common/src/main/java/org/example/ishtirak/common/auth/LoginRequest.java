package org.example.ishtirak.common.auth;

import jakarta.validation.constraints.NotBlank;

/**
 * Body of POST /api/auth/login (request): username and plain password, both required.
 *
 * @param username login name of the user; must not be blank
 * @param password plain password, checked on the server against the stored hash; must not be blank
 */
public record LoginRequest(
        @NotBlank
        String username,
        @NotBlank
        String password
) {
}
