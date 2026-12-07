package org.example.ishtirak.client.service;

import org.example.ishtirak.client.api.ApiClient;
import org.example.ishtirak.client.api.ApiException;
import org.example.ishtirak.client.model.AppStatus;
import org.example.ishtirak.client.session.SessionContext;
import org.example.ishtirak.common.auth.LoginResponse;
import org.example.ishtirak.common.auth.PasswordChangeRequest;

/** Logging in and out, and changing one's own password. Owns the life of the session. */
public class AuthService {
    private final ApiClient rest;

    /**
     * Creates the service. Called once, by {@link Services}.
     *
     * @param rest REST client used for the calls
     */
    public AuthService(ApiClient rest) {
        this.rest = rest;
    }

    /**
     * Logs in and starts the session: from now on every REST and gRPC call carries the JWT.
     *
     * @param username username typed on the login screen
     * @param password password typed on the login screen
     * @return who logged in (name and role)
     * @throws ApiException 401 INVALID_CREDENTIALS, 403 ACCOUNT_DISABLED, or the server cannot be reached
     */
    public LoginResponse login(String username, String password) {
        LoginResponse login = rest.login(username.trim(), password);
        SessionContext.start(login);
        return login;
    }

    /** Ends the session on this computer: the token is forgotten and the status area is reset. */
    public void logout() {
        SessionContext.clear();
        AppStatus.reset();
    }

    /**
     * Changes the password of the logged-in user.
     *
     * @param currentPassword the password in use, to prove who is asking
     * @param newPassword     the password to use from now on
     * @throws ApiException 400 VALIDATION_ERROR (current password wrong, new one too short or unchanged),
     *                      or the server cannot be reached
     */
    public void changePassword(String currentPassword, String newPassword) {
        rest.changePassword(new PasswordChangeRequest(currentPassword, newPassword));
    }
}
