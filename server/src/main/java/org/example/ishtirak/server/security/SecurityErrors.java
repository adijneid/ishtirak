package org.example.ishtirak.server.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.example.ishtirak.common.dto.ErrorResponse;
import org.example.ishtirak.server.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Writes the errors of the security filter chain. They happen before a controller is reached, so
 * GlobalExceptionHandler never sees them; this class gives them the same JSON body
 * ({status, code, message, fieldErrors[], timestamp}), so the client handles every error the same way.
 */
@Component
public class SecurityErrors {
    private final JsonMapper json;

    /**
     * @param json the JSON mapper of the application, so dates look the same as in every other answer
     */
    public SecurityErrors(JsonMapper json) {
        this.json = json;
    }

    /**
     * Authentication entry point: a protected service was called without a token.
     *
     * @param request  the request that was refused
     * @param response where 401 UNAUTHORIZED is written
     * @param error    why Spring Security refused the request
     * @throws IOException if the response cannot be written
     */
    public void unauthenticated(HttpServletRequest request, HttpServletResponse response,
                                AuthenticationException error) throws IOException {
        write(response, HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Missing token, please log in");
    }

    /**
     * Access-denied handler: the caller is logged in but the URL rules do not allow the call.
     *
     * @param request  the request that was refused
     * @param response where 403 FORBIDDEN is written
     * @param error    why Spring Security refused the request
     * @throws IOException if the response cannot be written
     */
    public void denied(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException error) throws IOException {
        write(response, HttpStatus.FORBIDDEN, "FORBIDDEN", "This service is reserved for the administrator");
    }

    /**
     * Writes an expected error (bad or expired token, disabled account) found by the JWT filter.
     *
     * @param response where the error is written
     * @param error    the error, with its HTTP status and code
     * @throws IOException if the response cannot be written
     */
    public void write(HttpServletResponse response, ApiException error) throws IOException {
        write(response, error.getStatus(), error.getCode(), error.getMessage());
    }

    /**
     * Writes the JSON error body with the given status; the list of field errors is empty.
     *
     * @param response where the error is written
     * @param status   HTTP status of the answer
     * @param code     error code, for example UNAUTHORIZED or TOKEN_EXPIRED
     * @param message  text shown to the user
     * @throws IOException if the response cannot be written
     */
    private void write(HttpServletResponse response, HttpStatus status, String code, String message) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(json.writeValueAsString(
                new ErrorResponse(status.value(), code, message, List.of(), LocalDateTime.now())));
    }
}
