package org.example.ishtirak.server.exception;

import org.springframework.http.HttpStatus;

/** 403: disabled account or a role that may not call the service. */
public class ForbiddenException extends ApiException {
    /**
     * Creates a 403 error.
     *
     * @param code    error code, e.g. ACCOUNT_DISABLED or FORBIDDEN
     * @param message text shown to the user
     */
    public ForbiddenException(String code, String message) {
        super(HttpStatus.FORBIDDEN, code, message);
    }
}
