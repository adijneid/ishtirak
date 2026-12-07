package org.example.ishtirak.server.auth;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.example.ishtirak.common.auth.LoginRequest;
import org.example.ishtirak.common.auth.LoginResponse;
import org.example.ishtirak.common.auth.PasswordChangeRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller for logging in. It only validates the LoginRequest and delegates to AuthService.
 * /api/auth/login is the only service the security filter chain lets through without a token.
 */
@RestController
@Tag(name = "Authentication", description = "Logging in and changing your own password")
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;

    /**
     * Creates the controller with the service it delegates to.
     *
     * @param authService business logic of logging in and of changing a password
     */
    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    /**
     * POST /api/auth/login - open to everyone, no token needed.
     * 200 with a signed token, the role and the name of the user.
     * Errors: 400 VALIDATION_ERROR (blank username or password), 401 INVALID_CREDENTIALS,
     * 403 ACCOUNT_DISABLED.
     * A body that fails Bean Validation is answered with 400 VALIDATION_ERROR before this method runs.
     *
     * @param request username and password, both required
     * @return the signed token with the role, full name, id and username of the user
     * @throws org.example.ishtirak.server.exception.UnauthorizedException 401 INVALID_CREDENTIALS if the
     *         username is unknown or the password is wrong
     * @throws org.example.ishtirak.server.exception.ForbiddenException 403 ACCOUNT_DISABLED if the account
     *         is disabled
     */
    @Operation(summary = "Log in and get a JWT",
            description = "POST /api/auth/login - open to everyone, no token needed. 200 with a signed token, the "
                    + "role and the name of the user. Errors: 400 VALIDATION_ERROR (blank username or "
                    + "password), 401 INVALID_CREDENTIALS, 403 ACCOUNT_DISABLED.")
    @SecurityRequirements   // the only service that needs no token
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
     * A body that fails Bean Validation (blank field, new password too short) is answered with
     * 400 VALIDATION_ERROR before this method runs.
     *
     * @param request the current password and the new password
     * @throws org.example.ishtirak.server.exception.BadRequestException 400 VALIDATION_ERROR if the current
     *         password is wrong or the new password is equal to it
     * @throws org.example.ishtirak.server.exception.UnauthorizedException 401 UNAUTHORIZED if the call is
     *         not authenticated, 401 INVALID_TOKEN if the user of the token no longer exists
     */
    @Operation(summary = "Change your own password",
            description = "POST /api/auth/password - any logged-in user (admin or collector), token required. 204: "
                    + "the caller's own password is changed. Errors: 400 VALIDATION_ERROR (current password "
                    + "wrong, new password too short or unchanged), 401.")
    @PostMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(
            @Valid
            @RequestBody
            PasswordChangeRequest request) {
        authService.changePassword(request);
    }
}
