package org.example.ishtirak.server.service;

import org.example.ishtirak.common.dto.PasswordResetRequest;
import org.example.ishtirak.common.dto.UserCreateRequest;
import org.example.ishtirak.common.dto.UserResponse;
import org.example.ishtirak.common.dto.UserUpdateRequest;
import org.example.ishtirak.server.exception.ConflictException;
import org.example.ishtirak.server.exception.ResourceNotFoundException;
import org.example.ishtirak.server.mapper.UserMapper;
import org.example.ishtirak.server.model.AppUser;
import org.example.ishtirak.server.repository.AppUserRepository;
import org.example.ishtirak.server.security.CurrentUser;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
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
    private final BCryptPasswordEncoder passwordEncoder =
            new BCryptPasswordEncoder();

    public UserService(AppUserRepository repository, UserMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    /** Every user, administrators first, then by name. */
    @Transactional(readOnly = true)
    public List<UserResponse> findAll() {
        return repository.findAllByOrderByRoleAscFullNameAsc().stream()
                .map(mapper::toResponse)
                .toList();
    }

    /** Creates an active account. Throws 409 DUPLICATE_USERNAME. */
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
     * on its next call (the AuthInterceptor re-reads the user every time).
     * An administrator may not change their own role or disable themselves, which also guarantees that at
     * least one active administrator always remains. Throws 404 NOT_FOUND, 409 OWN_ACCOUNT.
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

    /** Sets a new password for a user who forgot theirs. Throws 404 NOT_FOUND. */
    @Transactional
    public void resetPassword(Integer id, PasswordResetRequest request) {
        AppUser user = findEntity(id);
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        repository.save(user);
    }

    /**
     * Helper methods
     */

    private AppUser findEntity(Integer id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + id));
    }
}
