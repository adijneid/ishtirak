package org.example.ishtirak.server.exception;

import org.springframework.http.HttpStatus;

/** 409 business-rule conflict, with the specific code from the proposal (DUPLICATE_PHONE, OVERPAYMENT, ...). */
public class ConflictException extends ApiException {
    /**
     * Creates a 409 error.
     *
     * @param code    business error code, e.g. OVERPAYMENT
     * @param message text shown to the user
     */
    public ConflictException(String code, String message) {
        super(HttpStatus.CONFLICT, code, message);
    }
}
