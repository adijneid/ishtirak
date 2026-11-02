package org.example.ishtirak.common.dto;

/**
 * One invalid field inside an ErrorResponse (response of any endpoint answering 400 VALIDATION_ERROR).
 *
 * @param field   name of the request field or query parameter
 * @param message what is wrong with it, e.g. "must not be blank"
 */
public record FieldErrorResponse(
        String field,
        String message
) {
}
