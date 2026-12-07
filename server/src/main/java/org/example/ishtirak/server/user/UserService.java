package org.example.ishtirak.server.user;

import org.example.ishtirak.common.user.PasswordResetRequest;
import org.example.ishtirak.common.user.UserCreateRequest;
import org.example.ishtirak.common.user.UserResponse;
import org.example.ishtirak.common.user.UserUpdateRequest;
import org.example.ishtirak.server.exception.ConflictException;
import org.example.ishtirak.server.exception.ResourceNotFoundException;
import org.example.ishtirak.server.security.CurrentUser;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * User management for the administrator: list, create, edit (name, role, enabled) and reset passwords.
 * Called by UserController; passwords are stored only as BCrypt hashes.
 * Users are never deleted, only disabled, because readings and payments keep a reference to who made them.
 */
@Service
public class UserService {
    private final AppUserRepository repository;
    private final UserMapper mapper;
    private final PasswordEncoder passwordEncoder;

    /**
     * Creates the service.
     *
     * @param repository      access to the app_user table
     * @param mapper          converts between AppUser entities and DTOs
     * @param passwordEncoder BCrypt encoder used to hash passwords
     */
    public UserService(AppUserRepository repository, UserMapper mapper, PasswordEncoder passwordEncoder) {
        this.repository = repository;
        this.mapper = mapper;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * Every user, administrators first, then by name.
     *
     * @return all user accounts in that order
     */
    @Transactional(readOnly = true)
    public List<UserResponse> findAll() {
        return repository.findAllByOrderByRoleAscFullNameAsc().stream()
                .map(mapper::toResponse)
                .toList();
    }

    /**
     * Creates an active account.
     *
     * @param request username, full name, role and plain password of the new user
     * @return the created user, without its password
     * @throws ConflictException 409 DUPLICATE_USERNAME if the username is already taken
     */
    @Transactional
    public UserResponse create(UserCreateRequest request) {
        String username = request.username().trim();
        if (repository.existsByUsername(username)) {
            throw new ConflictException("DUPLICATE_USERNAME", "The username '" + username + "' is already taken");
        }
        AppUser user = mapper.toEntity(request, passwordEncoder.encode(request.password()));
        return mapper.toResponse(repository.save(user));
    }

    /**
     * Renames a user, changes their role or enables/disables the account. A disabled account is refused
     * on its next call (AuthService.authenticate re-reads the user on every call).
     * An administrator may not change their own role or disable themselves, which also guarantees that at
     * least one active administrator always remains.
     *
     * @param id      id of the user to update
     * @param request new full name, role and active flag
     * @return the updated user
     * @throws ResourceNotFoundException 404 NOT_FOUND if no user has this id
     * @throws ConflictException         409 OWN_ACCOUNT if the caller changes their own role or disables
     *                                   their own account
     * @throws org.example.ishtirak.server.exception.UnauthorizedException 401 UNAUTHORIZED if the call is
     *         not authenticated (from CurrentUser.get)
     */
    @Transactional
    public UserResponse update(Integer id, UserUpdateRequest request) {
        AppUser user = findEntity(id);
        boolean self = user.getId().equals(CurrentUser.get().id());
        if (self && (request.role() != user.getRole() || !request.active())) {
            throw new ConflictException("OWN_ACCOUNT", "You cannot change your own role or disable your own account");
        }
        mapper.updateEntity(user, request);
        return mapper.toResponse(repository.save(user));
    }

    /**
     * Sets a new password for a user who forgot theirs.
     *
     * @param id      id of the user
     * @param request the new plain password, stored as a BCrypt hash
     * @throws ResourceNotFoundException 404 NOT_FOUND if no user has this id
     */
    @Transactional
    public void resetPassword(Integer id, PasswordResetRequest request) {
        AppUser user = findEntity(id);
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        repository.save(user);
    }

    /**
     * Helper methods
     */

    /**
     * Loads the entity or throws 404 NOT_FOUND.
     *
     * @param id id of the user
     * @return the user entity
     * @throws ResourceNotFoundException 404 NOT_FOUND if no user has this id
     */
    private AppUser findEntity(Integer id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + id));
    }
}
