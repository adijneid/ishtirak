package org.example.ishtirak.client.api;

import org.example.ishtirak.common.dto.ErrorResponse;
import org.example.ishtirak.common.dto.FieldErrorResponse;

import java.util.List;

/** A failed service call: either the server's JSON error, or no connection at all (status 0). */
public class ApiException extends RuntimeException {
    private final int status;
    private final ErrorResponse error;

    /**
     * A call the server refused. The message of the exception is the message of the error.
     *
     * @param error the server's JSON error, with its HTTP status, code, message and field errors
     */
    public ApiException(ErrorResponse error) {
        super(error.message());
        this.status = error.status();
        this.error = error;
    }

    /**
     * A call that got no answer from the server: status 0 and no error body.
     *
     * @param message text shown to the user
     * @param cause   the network failure, timeout or interruption behind it
     */
    private ApiException(String message, Throwable cause) {
        super(message, cause);
        this.status = 0;
        this.error = null;
    }

    /**
     * Builds the exception for a server that cannot be reached or did not answer in time.
     *
     * @param cause the network failure, timeout or interruption behind it
     * @return an exception with status 0, the code CONNECTION_LOST and the message "The server cannot be reached"
     */
    public static ApiException connectionLost(Throwable cause) {
        return new ApiException("The server cannot be reached", cause);
    }

    /**
     * Tells a lost connection from an error answered by the server.
     *
     * @return true if the server could not be reached (status 0), false if it answered with an error
     */
    public boolean isConnectionLost() {
        return status == 0;
    }

    /**
     * Gives the HTTP status of the failure.
     *
     * @return the HTTP status of the error (e.g. 400, 401, 403, 404, 409), or 0 for a lost connection
     */
    public int getStatus() {
        return status;
    }

    /**
     * Gives the error code, which the controllers use to choose what to show.
     *
     * @return the code of the server's error, e.g. "VALIDATION_ERROR" or "NOT_FOUND"; "CONNECTION_LOST" for a
     *         lost connection
     */
    public String getCode() {
        return error == null ? "CONNECTION_LOST" : error.code();
    }

    /**
     * Gives the invalid fields of a 400 VALIDATION_ERROR, to show each message next to its input.
     *
     * @return one entry per invalid field; an empty list when the error has none or the connection is lost
     */
    public List<FieldErrorResponse> getFieldErrors() {
        return error == null || error.fieldErrors() == null ? List.of() : error.fieldErrors();
    }
}
