package org.example.ishtirak.common.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.example.ishtirak.common.model.Role;

/**
 * Body of POST /api/users (request): a new ADMIN or COLLECTOR account.
 *
 * @param username 3-40 characters: lowercase letters, digits, dot, dash or underscore
 * @param password the initial password, 6-72 characters (stored only as a BCrypt hash)
 */
public record UserCreateRequest(
        @NotBlank
        @Pattern(regexp = "[a-z0-9._-]{3,40}", message = "must be 3-40 lowercase letters, digits, '.', '-' or '_'")
        String username,
        @NotBlank
        @Size(max = 80)
        String fullName,
        @NotNull
        Role role,
        @NotBlank
        @Size(min = 6, max = 72, message = "must be 6 to 72 characters")
        String password
) {
}
