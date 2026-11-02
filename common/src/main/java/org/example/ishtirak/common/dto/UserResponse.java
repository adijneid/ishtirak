package org.example.ishtirak.common.dto;

import org.example.ishtirak.common.model.Role;

/**
 * One application user, returned by GET /api/users, POST /api/users and PUT /api/users/{id} (response).
 * The password hash is never sent.
 *
 * @param active false when the account is disabled (it cannot log in)
 */
public record UserResponse(
        Integer id,
        String username,
        String fullName,
        Role role,
        boolean active
) {
}
