package org.example.ishtirak.common.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Body of POST /api/auth/password (request): the logged-in user changes their own password.
 *
 * @param currentPassword must match the current password, so a borrowed open session cannot take over the account
 * @param newPassword     6-72 characters
 */
public record PasswordChangeRequest(
        @NotBlank
        String currentPassword,
        @NotBlank
        @Size(min = 6, max = 72, message = "must be 6 to 72 characters")
        String newPassword
) {
}
