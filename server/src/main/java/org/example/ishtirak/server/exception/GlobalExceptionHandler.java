package org.example.ishtirak.server.exception;

import org.example.ishtirak.common.dto.ErrorResponse;
import org.example.ishtirak.common.dto.FieldErrorResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Turns every exception into the single JSON error shape of the proposal:
 * {status, code, message, fieldErrors[], timestamp}.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** Database constraint name -> proposal error code, for races the service checks cannot see. */
    private static final Map<String, String> CONSTRAINT_CODES = Map.of(
            "uq_zone_name", "DUPLICATE_NAME",
            "uq_subscriber_phone", "DUPLICATE_PHONE",
            "uq_subscription_meter_serial", "DUPLICATE_METER",
            "uq_tariff_month_billing_month", "DUPLICATE_MONTH",
            "uq_invoice_reading_not_voided", "DUPLICATE_INVOICE",
            "uq_app_user_username", "DUPLICATE_USERNAME"
    );

    /**
     * Expected errors raised by the services and the security layer: answered with the status, code,
     * message and field errors carried by the exception.
     *
     * @param ex the expected error
     * @return the error answer with the status and the code of the exception
     */
    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ErrorResponse> handleApi(ApiException ex) {
        return build(ex.getStatus(), ex.getCode(), ex.getMessage(), ex.getFieldErrors());
    }

    /**
     * A request body that fails Bean Validation (@Valid): one field error per invalid field.
     *
     * @param ex the validation failure with its binding result
     * @return the error answer: 400 VALIDATION_ERROR with the field errors
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException ex) {
        List<FieldErrorResponse> fields = ex.getBindingResult().getFieldErrors().stream()
                .map(e -> new FieldErrorResponse(e.getField(), e.getDefaultMessage()))
                .toList();
        return build(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Validation failed", fields);
    }

    /**
     * A required query parameter is missing.
     *
     * @param ex the exception naming the missing parameter
     * @return the error answer: 400 VALIDATION_ERROR with one field error "is required"
     */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ErrorResponse> handleMissingParam(MissingServletRequestParameterException ex) {
        return build(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Validation failed",
                List.of(new FieldErrorResponse(ex.getParameterName(), "is required")));
    }

    /**
     * A path variable or query parameter cannot be converted to its type (e.g. a month that is not yyyy-MM).
     *
     * @param ex the exception with the name and the rejected value of the parameter
     * @return the error answer: 400 VALIDATION_ERROR with one field error
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        return build(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Validation failed",
                List.of(new FieldErrorResponse(ex.getName(), "has an invalid value: " + ex.getValue())));
    }

    /**
     * The request body is missing or is not JSON that fits the expected DTO.
     *
     * @param ex the exception raised while reading the body
     * @return the error answer: 400 VALIDATION_ERROR without field errors
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleUnreadable(HttpMessageNotReadableException ex) {
        return build(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                "Request body is missing or is not valid JSON for this service", List.of());
    }

    /**
     * No service is mapped to the requested path.
     *
     * @param ex the exception with the requested path
     * @return the error answer: 404 NOT_FOUND
     */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorResponse> handleNoResource(NoResourceFoundException ex) {
        return build(HttpStatus.NOT_FOUND, "NOT_FOUND", "No service at " + ex.getResourcePath(), List.of());
    }

    /**
     * The path exists but not for this HTTP method (e.g. DELETE on a service that only has GET).
     *
     * @param ex the exception naming the refused method
     * @return the error answer: 405 METHOD_NOT_ALLOWED
     */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleMethod(HttpRequestMethodNotSupportedException ex) {
        return build(HttpStatus.METHOD_NOT_ALLOWED, "METHOD_NOT_ALLOWED", ex.getMessage(), List.of());
    }

    /**
     * A database constraint was broken. A known unique constraint gives its proposal code (CONSTRAINT_CODES);
     * anything else is logged and answered with CONSTRAINT_VIOLATION.
     *
     * @param ex the constraint violation reported by the database
     * @return the error answer: 409 with the code of the constraint, or 409 CONSTRAINT_VIOLATION
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleIntegrity(DataIntegrityViolationException ex) {
        String text = String.valueOf(ex.getMostSpecificCause().getMessage());
        for (Map.Entry<String, String> entry : CONSTRAINT_CODES.entrySet()) {
            if (text.contains(entry.getKey())) {
                return build(HttpStatus.CONFLICT, entry.getValue(), "The value is already in use", List.of());
            }
        }
        log.warn("Constraint violation: {}", text);
        return build(HttpStatus.CONFLICT, "CONSTRAINT_VIOLATION",
                "The operation breaks a database rule", List.of());
    }

    /**
     * Optimistic locking (@Version): the row was changed by somebody else between the moment this
     * request read it and the moment it tried to save it. Nothing was overwritten; the caller reloads.
     *
     * @param ex the optimistic locking failure
     * @return the error answer: 409 CONCURRENT_UPDATE
     */
    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ResponseEntity<ErrorResponse> handleOptimisticLock(OptimisticLockingFailureException ex) {
        return build(HttpStatus.CONFLICT, "CONCURRENT_UPDATE",
                "The record was changed by another user at the same time. Reload it and try again", List.of());
    }

    /**
     * {@code @PreAuthorize} refused the caller's role (a collector calling a service of the administrator).
     *
     * @param ex the refusal raised by Spring Security
     * @return the error answer: 403 FORBIDDEN
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAccessDenied(AccessDeniedException ex) {
        return build(HttpStatus.FORBIDDEN, "FORBIDDEN", "This service is reserved for the administrator", List.of());
    }

    /**
     * Any exception that no other handler takes. It is logged with its stack trace.
     *
     * @param ex the unexpected exception
     * @return the error answer: 500 INTERNAL_ERROR with a generic message
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpected(Exception ex) {
        // details are logged on the server, the client only gets a generic message
        log.error("Unexpected error", ex);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR",
                "An unexpected error occurred", List.of());
    }

    /**
     * Builds the JSON error body, stamped with the current time.
     *
     * @param status      HTTP status of the answer
     * @param code        error code of the proposal
     * @param message     text shown to the user
     * @param fieldErrors one entry per invalid field, may be empty
     * @return the answer with the status and the ErrorResponse body
     */
    private ResponseEntity<ErrorResponse> build(HttpStatus status, String code, String message,
                                                List<FieldErrorResponse> fieldErrors) {
        return ResponseEntity.status(status)
                .body(new ErrorResponse(status.value(), code, message, fieldErrors, LocalDateTime.now()));
    }
}
