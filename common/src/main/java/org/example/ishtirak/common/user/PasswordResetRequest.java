package org.example.ishtirak.common.user;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Body of POST /api/users/{id}/password (request): the administrator sets a new password for a user
 * who forgot theirs.
 *
 * @param newPassword 6-72 characters
 */
public record PasswordResetRequest(
        @NotBlank
        @Size(min = 6, max = 72, message = "must be 6 to 72 characters")
        String newPassword
) {
}
