package org.example.ishtirak.server.service;

import org.example.ishtirak.common.dto.LoginRequest;
import org.example.ishtirak.common.dto.LoginResponse;
import org.example.ishtirak.common.dto.PasswordChangeRequest;
import org.example.ishtirak.server.exception.BadRequestException;
import org.example.ishtirak.server.exception.ForbiddenException;
import org.example.ishtirak.server.exception.UnauthorizedException;
import org.example.ishtirak.server.model.AppUser;
import org.example.ishtirak.server.repository.AppUserRepository;
import org.example.ishtirak.server.security.CurrentUser;
import org.example.ishtirak.server.security.TokenService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Business logic of logging in and of changing one's own password: checks the BCrypt password hash and
 * issues a signed token (TokenService). Called by AuthController; reads users through AppUserRepository.
 */
@Service
public class AuthService {
    private final AppUserRepository userRepository;
    private final TokenService tokenService;
    private final BCryptPasswordEncoder passwordEncoder =
            new BCryptPasswordEncoder();

    public AuthService(AppUserRepository userRepository, TokenService tokenService) {
        this.userRepository = userRepository;
        this.tokenService = tokenService;
    }

    /**
     * Logs a user in and returns the token with the user's role and name. An unknown username and a
     * wrong password give the same answer, so usernames cannot be guessed.
     * Throws 401 INVALID_CREDENTIALS, 403 ACCOUNT_DISABLED.
     */
    public LoginResponse login(LoginRequest request) {
        AppUser user = userRepository
                .findByUsername(request.username().trim())
                .orElseThrow(() -> new UnauthorizedException("INVALID_CREDENTIALS", "Invalid username or password"));

        boolean validPassword = passwordEncoder.matches(request.password(), user.getPasswordHash());
        if (!validPassword) {
            throw new UnauthorizedException("INVALID_CREDENTIALS", "Invalid username or password");
        }
        // checked after the password, so a disabled account is only revealed to its real owner
        if (!user.isActive()) {
            throw new ForbiddenException("ACCOUNT_DISABLED", "This account is disabled");
        }

        return new LoginResponse(
                tokenService.createToken(user.getId(), user.getUsername(), user.getRole()),
                user.getRole().name(),
                user.getFullName(),
                user.getId(),
                user.getUsername()
        );
    }

    /**
     * The logged-in user changes their own password. The current password must be given, so someone using
     * a session left open cannot take over the account.
     * Throws 400 VALIDATION_ERROR (currentPassword wrong, or newPassword equal to it).
     */
    @Transactional
    public void changePassword(PasswordChangeRequest request) {
        AppUser user = userRepository.findById(CurrentUser.get().id())
                .orElseThrow(() -> new UnauthorizedException("INVALID_TOKEN", "Unknown user, please log in again"));
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new BadRequestException("currentPassword", "is not correct");
        }
        if (request.currentPassword().equals(request.newPassword())) {
            throw new BadRequestException("newPassword", "must be different from the current password");
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
    }
}
