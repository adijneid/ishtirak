package org.example.ishtirak.common.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.example.ishtirak.common.model.Role;

/**
 * Body of PUT /api/users/{id} (request): rename, change role, enable or disable an account.
 * The username cannot change; passwords have their own endpoints.
 *
 * @param active false disables the account immediately (its open sessions are refused too)
 */
public record UserUpdateRequest(
        @NotBlank
        @Size(max = 80)
        String fullName,
        @NotNull
        Role role,
        @NotNull
        Boolean active
) {
}
