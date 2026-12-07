package org.example.ishtirak.client.service;

import org.example.ishtirak.client.api.ApiClient;
import org.example.ishtirak.client.api.ApiException;
import org.example.ishtirak.client.api.GrpcClient;
import org.example.ishtirak.common.user.PasswordResetRequest;
import org.example.ishtirak.common.user.Role;
import org.example.ishtirak.common.user.UserCreateRequest;
import org.example.ishtirak.common.user.UserResponse;
import org.example.ishtirak.common.user.UserUpdateRequest;

import java.util.List;

/** User accounts (administrator only): the list comes over gRPC, changes go over REST. */
public class UserService {
    private final ApiClient rest;
    private final GrpcClient grpc;

    /**
     * Creates the service. Called once, by {@link Services}.
     *
     * @param rest REST client used for the changes
     * @param grpc gRPC client used for the list
     */
    public UserService(ApiClient rest, GrpcClient grpc) {
        this.rest = rest;
        this.grpc = grpc;
    }

    /**
     * Loads the user accounts over gRPC.
     *
     * @return all user accounts
     * @throws ApiException if the server refuses the call or cannot be reached
     */
    public List<UserResponse> list() {
        return grpc.getUsers();
    }

    /**
     * Creates a user account.
     *
     * @param username login name of the new account
     * @param fullName name of the person
     * @param role     administrator or collector
     * @param password first password of the account
     * @return the created account
     * @throws ApiException 400 VALIDATION_ERROR, 409 DUPLICATE_USERNAME, or the server cannot be reached
     */
    public UserResponse create(String username, String fullName, Role role, String password) {
        return rest.createUser(new UserCreateRequest(username.trim(), fullName, role, password));
    }

    /**
     * Changes the name, the role or the active state of an account.
     *
     * @param id       account to change
     * @param fullName new name of the person
     * @param role     new role
     * @param active   false to disable the account
     * @return the changed account
     * @throws ApiException 400 VALIDATION_ERROR, 404 NOT_FOUND, 409 OWN_ACCOUNT, or the server cannot be reached
     */
    public UserResponse update(int id, String fullName, Role role, boolean active) {
        return rest.updateUser(id, new UserUpdateRequest(fullName, role, active));
    }

    /**
     * Replaces the password of another user's account.
     *
     * @param id          account whose password is replaced
     * @param newPassword the new password
     * @throws ApiException 400 VALIDATION_ERROR, 404 NOT_FOUND, or the server cannot be reached
     */
    public void resetPassword(int id, String newPassword) {
        rest.resetPassword(id, new PasswordResetRequest(newPassword));
    }

    /**
     * Gives the display name of a role. Makes no call to the server.
     *
     * @param role a role, or null
     * @return the role as shown to the user: "Administrator" or "Collector"; empty for null
     */
    public static String roleName(Role role) {
        return role == null ? "" : role == Role.ADMIN ? "Administrator" : "Collector";
    }
}
