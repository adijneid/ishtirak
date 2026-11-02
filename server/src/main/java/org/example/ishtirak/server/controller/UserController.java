package org.example.ishtirak.server.controller;

import jakarta.validation.Valid;
import org.example.ishtirak.common.dto.PasswordResetRequest;
import org.example.ishtirak.common.dto.UserCreateRequest;
import org.example.ishtirak.common.dto.UserResponse;
import org.example.ishtirak.common.dto.UserUpdateRequest;
import org.example.ishtirak.server.security.AdminOnly;
import org.example.ishtirak.server.service.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST controller for user management (Users screen). The whole class is @AdminOnly, so a COLLECTOR
 * gets 403 FORBIDDEN. Controller -> UserService -> AppUserRepository.
 * Changing one's own password is in AuthController, because every user may do it.
 */
@RestController
@RequestMapping("/api/users")
@AdminOnly
public class UserController {
    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    /** GET /api/users - admin only. 200 with every user, administrators first. */
    @GetMapping
    public List<UserResponse> findAll() {
        return userService.findAll();
    }

    /**
     * POST /api/users - admin only. 201 with the new, active user.
     * Errors: 400 VALIDATION_ERROR (username format, password length, missing fields),
     * 409 DUPLICATE_USERNAME.
     */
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
     */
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
     */
    @PostMapping("/{id}/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetPassword(@PathVariable Integer id,
                              @Valid
                              @RequestBody
                              PasswordResetRequest request) {
        userService.resetPassword(id, request);
    }
}
