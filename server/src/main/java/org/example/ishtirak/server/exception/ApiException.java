package org.example.ishtirak.server.exception;

import lombok.Getter;
import org.example.ishtirak.common.dto.FieldErrorResponse;
import org.springframework.http.HttpStatus;

import java.util.List;

/** Base of every expected error: carries the HTTP status and the proposal's error code. */
@Getter
public class ApiException extends RuntimeException {
    private final HttpStatus status;
    private final String code;
    private final List<FieldErrorResponse> fieldErrors;

    /**
     * Creates an error without field errors.
     *
     * @param status  HTTP status of the answer
     * @param code    error code of the proposal, e.g. NOT_FOUND
     * @param message text shown to the user
     */
    public ApiException(HttpStatus status, String code, String message) {
        this(status, code, message, List.of());
    }

    /**
     * Creates an error with the fields that are wrong.
     *
     * @param status      HTTP status of the answer
     * @param code        error code of the proposal, e.g. VALIDATION_ERROR
     * @param message     text shown to the user
     * @param fieldErrors one entry per invalid field; empty when the error is not about a field
     */
    public ApiException(HttpStatus status, String code, String message, List<FieldErrorResponse> fieldErrors) {
        super(message);
        this.status = status;
        this.code = code;
        this.fieldErrors = fieldErrors;
    }
}
