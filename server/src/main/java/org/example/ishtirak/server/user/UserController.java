package org.example.ishtirak.server.user;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.example.ishtirak.common.user.PasswordResetRequest;
import org.example.ishtirak.common.user.UserCreateRequest;
import org.example.ishtirak.common.user.UserResponse;
import org.example.ishtirak.common.user.UserUpdateRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST controller for user management (Users screen). The whole class is @PreAuthorize, so a COLLECTOR
 * gets 403 FORBIDDEN. Controller -> UserService -> AppUserRepository.
 * Changing one's own password is in AuthController, because every user may do it.
 */
@RestController
@Tag(name = "Users", description = "User accounts (administrator)")
@RequestMapping("/api/users")
@PreAuthorize("hasRole('ADMIN')")
public class UserController {
    private final UserService userService;

    /**
     * Creates the controller.
     *
     * @param userService business rules for user accounts
     */
    public UserController(UserService userService) {
        this.userService = userService;
    }

    /**
     * GET /api/users - admin only. 200 with every user, administrators first.
     *
     * @return all user accounts, administrators first, then by name
     */
    @Operation(summary = "List the user accounts",
            description = "GET /api/users - admin only. 200 with every user, administrators first.")
    @GetMapping
    public List<UserResponse> findAll() {
        return userService.findAll();
    }

    /**
     * POST /api/users - admin only. 201 with the new, active user.
     * Errors: 400 VALIDATION_ERROR (username format, password length, missing fields),
     * 409 DUPLICATE_USERNAME.
     *
     * @param request username, full name, role and password of the new user; an invalid body gives
     *                400 VALIDATION_ERROR
     * @return the created user, without its password
     * @throws org.example.ishtirak.server.exception.ConflictException 409 DUPLICATE_USERNAME if the
     *         username is already taken
     */
    @Operation(summary = "Create a user account",
            description = "POST /api/users - admin only. 201 with the new, active user. Errors: 400 "
                    + "VALIDATION_ERROR (username format, password length, missing fields), 409 "
                    + "DUPLICATE_USERNAME.")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse create(
            @Valid
            @RequestBody
            UserCreateRequest request) {
        return userService.create(request);
    }

    /**
     * PUT /api/users/{id} - admin only. 200 with the updated user (name, role, active).
     * Errors: 400 VALIDATION_ERROR, 404 NOT_FOUND, 409 OWN_ACCOUNT (own role change or self-disable).
     *
     * @param id      id of the user to update
     * @param request new full name, role and active flag; an invalid body gives 400 VALIDATION_ERROR
     * @return the updated user
     * @throws org.example.ishtirak.server.exception.ResourceNotFoundException 404 NOT_FOUND if no user
     *         has this id
     * @throws org.example.ishtirak.server.exception.ConflictException 409 OWN_ACCOUNT if the caller
     *         changes their own role or disables their own account
     */
    @Operation(summary = "Update a user account",
            description = "PUT /api/users/{id} - admin only. 200 with the updated user (name, role, active). "
                    + "Errors: 400 VALIDATION_ERROR, 404 NOT_FOUND, 409 OWN_ACCOUNT (own role change or "
                    + "self-disable).")
    @PutMapping("/{id}")
    public UserResponse update(@PathVariable Integer id,
                               @Valid
                               @RequestBody
                               UserUpdateRequest request) {
        return userService.update(id, request);
    }

    /**
     * POST /api/users/{id}/password - admin only. 204: the user's password is replaced.
     * Errors: 400 VALIDATION_ERROR (6-72 characters), 404 NOT_FOUND.
     *
     * @param id      id of the user whose password is replaced
     * @param request the new password; an invalid body gives 400 VALIDATION_ERROR
     * @throws org.example.ishtirak.server.exception.ResourceNotFoundException 404 NOT_FOUND if no user
     *         has this id
     */
    @Operation(summary = "Reset the password of a user",
            description = "POST /api/users/{id}/password - admin only. 204: the user's password is replaced. "
                    + "Errors: 400 VALIDATION_ERROR (6-72 characters), 404 NOT_FOUND.")
    @PostMapping("/{id}/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetPassword(@PathVariable Integer id,
                              @Valid
                              @RequestBody
                              PasswordResetRequest request) {
        userService.resetPassword(id, request);
    }
}
