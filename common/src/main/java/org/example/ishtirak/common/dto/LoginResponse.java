package org.example.ishtirak.common.dto;

/**
 * Result of POST /api/auth/login (response).
 *
 * @param token signed token, sent back on every later call as the header "Authorization: Bearer token"
 * @param role  ADMIN or COLLECTOR (name of the Role enum)
 */
public record LoginResponse(
        String token,
        String role,
        String fullName,
        Integer userId,
        String username
) {
}
