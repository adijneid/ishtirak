package org.example.ishtirak.server.exception;

import org.springframework.http.HttpStatus;

/** 401: wrong credentials, missing or invalid token. */
public class UnauthorizedException extends ApiException {
    /**
     * Creates a 401 error.
     *
     * @param code    error code, e.g. INVALID_CREDENTIALS, INVALID_TOKEN, TOKEN_EXPIRED or UNAUTHORIZED
     * @param message text shown to the user
     */
    public UnauthorizedException(String code, String message) {
        super(HttpStatus.UNAUTHORIZED, code, message);
    }
}
