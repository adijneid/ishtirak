package org.example.ishtirak.server.controller;

import jakarta.validation.Valid;
import org.example.ishtirak.common.dto.LoginRequest;
import org.example.ishtirak.common.dto.LoginResponse;
import org.example.ishtirak.common.dto.PasswordChangeRequest;
import org.example.ishtirak.server.service.AuthService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller for logging in. It only validates the LoginRequest and delegates to AuthService.
 * /api/auth/login is the only service the AuthInterceptor lets through without a token.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    /**
     * POST /api/auth/login - open to everyone, no token needed.
     * 200 with a signed token, the role and the name of the user.
     * Errors: 400 VALIDATION_ERROR (blank username or password), 401 INVALID_CREDENTIALS,
     * 403 ACCOUNT_DISABLED.
     */
    @PostMapping("/login")
    public LoginResponse login(
            @Valid
            @RequestBody
            LoginRequest request) {
        return authService.login(request);
    }

    /**
     * POST /api/auth/password - any logged-in user (admin or collector), token required.
     * 204: the caller's own password is changed.
     * Errors: 400 VALIDATION_ERROR (current password wrong, new password too short or unchanged), 401.
     */
    @PostMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(
            @Valid
            @RequestBody
            PasswordChangeRequest request) {
        authService.changePassword(request);
    }
}
