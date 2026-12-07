package org.example.ishtirak.server.exception;

import io.grpc.Metadata;
import io.grpc.Status;
import io.grpc.StatusException;
import org.example.ishtirak.common.dto.FieldErrorResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.grpc.server.exception.GrpcExceptionHandler;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

/**
 * The gRPC twin of GlobalExceptionHandler: turns every exception thrown by a gRPC service into a
 * proper status code, so the same service layer gives consistent errors over REST and gRPC.
 * The proposal's error code travels in the "error-code" trailer and field errors in "field-error"
 * trailers ("field=message"), so the client can rebuild the same error as for a REST call.
 * <pre>
 * 400 -> INVALID_ARGUMENT     401 -> UNAUTHENTICATED      403 -> PERMISSION_DENIED
 * 404 -> NOT_FOUND            409 -> FAILED_PRECONDITION  optimistic lock -> ABORTED
 * anything else -> INTERNAL with a generic message (details stay in the server log)
 * </pre>
 */
@Component
public class GrpcErrors implements GrpcExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GrpcErrors.class);

    public static final Metadata.Key<String> ERROR_CODE =
            Metadata.Key.of("error-code", Metadata.ASCII_STRING_MARSHALLER);
    public static final Metadata.Key<String> FIELD_ERROR =
            Metadata.Key.of("field-error", Metadata.ASCII_STRING_MARSHALLER);

    /**
     * Converts an exception thrown by a gRPC service into the status sent to the caller. Unexpected
     * exceptions are logged with their stack trace.
     *
     * @param error the exception thrown by the service method or by the security layer
     * @return the status with its description and the "error-code" (and "field-error") trailers
     */
    @Override
    public StatusException handleException(Throwable error) {
        if (error instanceof ApiException api) {
            return status(api).asException(trailers(api));
        }
        if (error instanceof AccessDeniedException) {
            // @PreAuthorize refused the caller's role
            return Status.PERMISSION_DENIED.withDescription("This service is reserved for the administrator")
                    .asException(trailers("FORBIDDEN"));
        }
        if (error instanceof OptimisticLockingFailureException) {
            return Status.ABORTED
                    .withDescription("The record was changed by another user at the same time. Reload it and try again")
                    .asException(trailers("CONCURRENT_UPDATE"));
        }
        log.error("Unexpected error in a gRPC call", error);
        return Status.INTERNAL.withDescription("An unexpected error occurred").asException(trailers("INTERNAL_ERROR"));
    }

    /**
     * The gRPC status that corresponds to the HTTP status of an expected error.
     *
     * @param error the expected error
     * @return the matching gRPC status, with the message of the error as description
     */
    public static Status status(ApiException error) {
        Status status = switch (error.getStatus()) {
            case BAD_REQUEST -> Status.INVALID_ARGUMENT;
            case UNAUTHORIZED -> Status.UNAUTHENTICATED;
            case FORBIDDEN -> Status.PERMISSION_DENIED;
            case NOT_FOUND -> Status.NOT_FOUND;
            case CONFLICT -> Status.FAILED_PRECONDITION;
            default -> Status.INTERNAL;
        };
        return status.withDescription(error.getMessage());
    }

    /**
     * Trailers carrying the error code and the field errors of an expected error.
     *
     * @param error the expected error
     * @return metadata with one "error-code" entry and one "field-error" entry per field error
     */
    public static Metadata trailers(ApiException error) {
        Metadata trailers = trailers(error.getCode());
        for (FieldErrorResponse field : error.getFieldErrors()) {
            trailers.put(FIELD_ERROR, field.field() + "=" + field.message());
        }
        return trailers;
    }

    /**
     * Trailers carrying only an error code.
     *
     * @param code the error code, e.g. FORBIDDEN
     * @return metadata with one "error-code" entry
     */
    private static Metadata trailers(String code) {
        Metadata trailers = new Metadata();
        trailers.put(ERROR_CODE, code);
        return trailers;
    }
}
