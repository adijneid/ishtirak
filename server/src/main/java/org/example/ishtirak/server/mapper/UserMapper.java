package org.example.ishtirak.server.mapper;

import org.example.ishtirak.common.dto.UserCreateRequest;
import org.example.ishtirak.common.dto.UserResponse;
import org.example.ishtirak.common.dto.UserUpdateRequest;
import org.example.ishtirak.server.model.AppUser;
import org.springframework.stereotype.Component;

/**
 * Converts between AppUser entities and the user DTOs. The password hash is set by UserService
 * (it needs the encoder) and is never copied into a response.
 */
@Component
public class UserMapper {
    public AppUser toEntity(UserCreateRequest request, String passwordHash) {
        AppUser user = new AppUser();
        user.setUsername(request.username().trim());
        user.setFullName(request.fullName().trim());
        user.setRole(request.role());
        user.setPasswordHash(passwordHash);
        user.setActive(true);
        return user;
    }

    public void updateEntity(AppUser user, UserUpdateRequest request) {
        user.setFullName(request.fullName().trim());
        user.setRole(request.role());
        user.setActive(request.active());
    }

    public UserResponse toResponse(AppUser user) {
        return new UserResponse(user.getId(), user.getUsername(), user.getFullName(), user.getRole(), user.isActive());
    }
}
