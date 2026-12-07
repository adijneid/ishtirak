package org.example.ishtirak.common.auth;

/**
 * Result of POST /api/auth/login (response).
 *
 * @param token    signed token, sent back on every later call as the header "Authorization: Bearer token"
 * @param role     ADMIN or COLLECTOR (name of the Role enum)
 * @param fullName full name of the user, shown in the client
 * @param userId   id of the user account
 * @param username login name of the user
 */
public record LoginResponse(
        String token,
        String role,
        String fullName,
        Integer userId,
        String username
) {
}
