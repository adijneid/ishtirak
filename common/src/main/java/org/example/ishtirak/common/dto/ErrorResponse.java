package org.example.ishtirak.common.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * The single JSON error shape returned by the server for every error.
 *
 * @param status      HTTP status of the answer, e.g. 400, 401, 403, 404 or 409
 * @param code        stable error code the client can test, e.g. VALIDATION_ERROR, NOT_FOUND or OVERPAYMENT
 * @param message     sentence that explains the error to the user
 * @param fieldErrors the invalid fields of a 400 VALIDATION_ERROR; empty for the other errors
 * @param timestamp   when the error happened, server time
 */
public record ErrorResponse(
        int status,
        String code,
        String message,
        List<FieldErrorResponse> fieldErrors,
        LocalDateTime timestamp
) {
}
