package org.example.ishtirak.common.user;


/**
 * One application user, returned by GET /api/users, POST /api/users and PUT /api/users/{id} (response).
 * The password hash is never sent.
 *
 * @param id       id of the user account
 * @param username login name, unique
 * @param fullName name of the person
 * @param role     ADMIN or COLLECTOR
 * @param active   false when the account is disabled (it cannot log in)
 */
public record UserResponse(
        Integer id,
        String username,
        String fullName,
        Role role,
        boolean active
) {
}
