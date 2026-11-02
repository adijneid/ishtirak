package org.example.ishtirak.common.dto;

import jakarta.validation.constraints.NotBlank;

/** Body of POST /api/auth/login (request): username and plain password, both required. */
public record LoginRequest(
        @NotBlank
        String username,
        @NotBlank
        String password
) {
}
