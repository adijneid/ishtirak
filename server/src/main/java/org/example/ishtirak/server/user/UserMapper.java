package org.example.ishtirak.server.user;

import org.example.ishtirak.common.user.UserCreateRequest;
import org.example.ishtirak.common.user.UserResponse;
import org.example.ishtirak.common.user.UserUpdateRequest;
import org.springframework.stereotype.Component;

/**
 * Converts between AppUser entities and the user DTOs. The password hash is set by UserService
 * (it needs the encoder) and is never copied into a response.
 */
@Component
public class UserMapper {
    /**
     * Builds a new, unsaved and active user from a request. Username and full name are trimmed.
     *
     * @param request      username, full name and role of the user
     * @param passwordHash BCrypt hash of the user's password
     * @return the new entity, without an id
     */
    public AppUser toEntity(UserCreateRequest request, String passwordHash) {
        AppUser user = new AppUser();
        user.setUsername(request.username().trim());
        user.setFullName(request.fullName().trim());
        user.setRole(request.role());
        user.setPasswordHash(passwordHash);
        user.setActive(true);
        return user;
    }

    /**
     * Copies the full name, role and active flag of a request into a user. Username and password stay.
     *
     * @param user    the entity to change
     * @param request the new values
     */
    public void updateEntity(AppUser user, UserUpdateRequest request) {
        user.setFullName(request.fullName().trim());
        user.setRole(request.role());
        user.setActive(request.active());
    }

    /**
     * Builds the DTO of a user. The password hash is left out.
     *
     * @param user the entity to convert
     * @return the user as sent to the client
     */
    public UserResponse toResponse(AppUser user) {
        return new UserResponse(user.getId(), user.getUsername(), user.getFullName(), user.getRole(), user.isActive());
    }
}
