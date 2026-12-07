package org.example.ishtirak.server.auth;

import org.example.ishtirak.common.auth.LoginRequest;
import org.example.ishtirak.common.auth.LoginResponse;
import org.example.ishtirak.common.auth.PasswordChangeRequest;
import org.example.ishtirak.server.exception.BadRequestException;
import org.example.ishtirak.server.exception.ForbiddenException;
import org.example.ishtirak.server.exception.UnauthorizedException;
import org.example.ishtirak.server.user.AppUser;
import org.example.ishtirak.server.user.AppUserRepository;
import org.example.ishtirak.server.security.CurrentUser;
import org.example.ishtirak.server.security.SessionUser;
import org.example.ishtirak.server.security.JwtService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Business logic of logging in and of changing one's own password: checks the BCrypt password hash and
 * issues a signed JWT (JwtService). Called by AuthController; reads users through AppUserRepository.
 */
@Service
public class AuthService {
    private final AppUserRepository userRepository;
    private final JwtService jwtService;
    private final PasswordEncoder passwordEncoder;

    /**
     * Creates the service with its collaborators.
     *
     * @param userRepository  repository of the application users
     * @param jwtService      creates and verifies the JWT
     * @param passwordEncoder BCrypt encoder used to check and to hash passwords
     */
    public AuthService(AppUserRepository userRepository, JwtService jwtService, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.jwtService = jwtService;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * Logs a user in and returns the token with the user's role and name. An unknown username and a
     * wrong password give the same answer, so usernames cannot be guessed.
     *
     * @param request username and password
     * @return the signed token with the role, full name, id and username of the user
     * @throws UnauthorizedException 401 INVALID_CREDENTIALS if the username is unknown or the password is wrong
     * @throws ForbiddenException 403 ACCOUNT_DISABLED if the password is right but the account is disabled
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
                jwtService.createToken(user.getId(), user.getUsername(), user.getRole()),
                user.getRole().name(),
                user.getFullName(),
                user.getId(),
                user.getUsername()
        );
    }

    /**
     * Checks a token on every call (REST and gRPC) and returns the caller. The user is read again from
     * the database, so disabling an account or changing a role takes effect immediately.
     *
     * @param token the JWT sent by the caller (without the "Bearer " prefix)
     * @return the caller, with the id, username and role currently stored in the database
     * @throws UnauthorizedException 401 TOKEN_EXPIRED if the token is too old, 401 INVALID_TOKEN if it is
     *         malformed, has a wrong signature or belongs to a user that no longer exists
     * @throws ForbiddenException 403 ACCOUNT_DISABLED if the account is disabled
     */
    @Transactional(readOnly = true)
    public SessionUser authenticate(String token) {
        SessionUser tokenUser = jwtService.verify(token);
        AppUser user = userRepository.findById(tokenUser.id())
                .orElseThrow(() -> new UnauthorizedException("INVALID_TOKEN", "Unknown user, please log in again"));
        if (!user.isActive()) {
            throw new ForbiddenException("ACCOUNT_DISABLED", "This account is disabled");
        }
        return new SessionUser(user.getId(), user.getUsername(), user.getRole());
    }

    /**
     * The logged-in user changes their own password. The current password must be given, so someone using
     * a session left open cannot take over the account.
     *
     * @param request the current password and the new password
     * @throws UnauthorizedException 401 UNAUTHORIZED if the call is not authenticated, 401 INVALID_TOKEN if
     *         the user of the token no longer exists
     * @throws BadRequestException 400 VALIDATION_ERROR if currentPassword is wrong or newPassword is equal to it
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
