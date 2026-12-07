package org.example.ishtirak.server.exception;

import org.springframework.http.HttpStatus;

/** 404 NOT_FOUND (or a more specific code such as TARIFF_NOT_FOUND). */
public class ResourceNotFoundException extends ApiException {
    /**
     * Creates a 404 error with the general code NOT_FOUND.
     *
     * @param message text shown to the user, e.g. "Invoice not found: 12"
     */
    public ResourceNotFoundException(String message) {
        super(HttpStatus.NOT_FOUND, "NOT_FOUND", message);
    }

    /**
     * Creates a 404 error with a more specific code.
     *
     * @param code    error code, e.g. TARIFF_NOT_FOUND
     * @param message text shown to the user
     */
    public ResourceNotFoundException(String code, String message) {
        super(HttpStatus.NOT_FOUND, code, message);
    }
}
