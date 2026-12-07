package org.example.ishtirak.client.api;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.example.ishtirak.client.session.SessionContext;
import org.example.ishtirak.common.audit.AuditEventResponse;
import org.example.ishtirak.common.auth.LoginRequest;
import org.example.ishtirak.common.auth.LoginResponse;
import org.example.ishtirak.common.auth.PasswordChangeRequest;
import org.example.ishtirak.common.dto.*;
import org.example.ishtirak.common.dto.ErrorResponse;
import org.example.ishtirak.common.dto.PageResponse;
import org.example.ishtirak.common.invoice.InvoiceResponse;
import org.example.ishtirak.common.invoice.VoidInvoiceRequest;
import org.example.ishtirak.common.payment.PaymentRequest;
import org.example.ishtirak.common.payment.PaymentResponse;
import org.example.ishtirak.common.reading.ReadingBatchRequest;
import org.example.ishtirak.common.reading.ReadingBatchResponse;
import org.example.ishtirak.common.reading.ReadingEntry;
import org.example.ishtirak.common.reading.ReadingSheetRow;
import org.example.ishtirak.common.subscriber.SubscriberDetailResponse;
import org.example.ishtirak.common.subscriber.SubscriberRequest;
import org.example.ishtirak.common.subscriber.SubscriberResponse;
import org.example.ishtirak.common.subscription.SubscriptionEndRequest;
import org.example.ishtirak.common.subscription.SubscriptionRequest;
import org.example.ishtirak.common.subscription.SubscriptionResponse;
import org.example.ishtirak.common.tariff.TariffRequest;
import org.example.ishtirak.common.tariff.TariffResponse;
import org.example.ishtirak.common.user.PasswordResetRequest;
import org.example.ishtirak.common.user.UserCreateRequest;
import org.example.ishtirak.common.user.UserResponse;
import org.example.ishtirak.common.user.UserUpdateRequest;
import org.example.ishtirak.common.zone.ZoneRequest;
import org.example.ishtirak.common.zone.ZoneResponse;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;

/**
 * The REST half of the client layer (GrpcClient is the gRPC half): JSON over HTTP with the DTOs of the
 * common module. The read-only lists, the reports and the billing run go through GrpcClient instead.
 * Every controller uses this one shared instance. Calls are blocking, so controllers run them in a
 * background javafx.concurrent.Task (see Tasks.run).
 * <p>
 * Errors common to every call: ApiException with status 0 and code CONNECTION_LOST when the server cannot
 * be reached or does not answer within 30 seconds; ApiException 401 (UNAUTHORIZED, INVALID_TOKEN or
 * TOKEN_EXPIRED) when the session is missing or over; ApiException 403 FORBIDDEN when a collector calls a
 * service reserved for the administrator; IllegalStateException when the answer is not valid JSON.
 * The method comments below add the error codes that are specific to each service.
 */
public class ApiClient {
    private static final ApiClient INSTANCE =
            new ApiClient(System.getProperty("ishtirak.api.url", "http://localhost:8080"));

    private final String baseUrl;
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();
    private final ObjectMapper mapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);

    /**
     * Prepares a client for one server. Nothing is sent until the first call.
     *
     * @param baseUrl address of the server, e.g. "http://localhost:8080"; a "/" at the end is removed
     */
    public ApiClient(String baseUrl) {
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    }

    /**
     * Gives the client used by the whole application. Its address comes from the system property
     * "ishtirak.api.url" (default http://localhost:8080).
     *
     * @return the instance shared by the whole application
     */
    public static ApiClient get() {
        return INSTANCE;
    }

    /**
     * Gives the address of the server this client talks to.
     *
     * @return the base URL without a "/" at the end, e.g. "http://localhost:8080"
     */
    public String getBaseUrl() {
        return baseUrl;
    }

    // ---------------- auth ----------------

    /**
     * Logs in with POST /api/auth/login. It is the only call sent without a token.
     *
     * @param username login name of the user
     * @param password plain password of the user
     * @return the signed token with the role, the name and the id of the user
     * @throws ApiException          400 VALIDATION_ERROR (blank username or password), 401 INVALID_CREDENTIALS,
     *                               403 ACCOUNT_DISABLED, or "connection lost" when the server cannot be reached
     *                               or the 30 s timeout expires
     * @throws IllegalStateException if the answer of the server is not valid JSON
     */
    public LoginResponse login(String username, String password) {
        return send("POST", "/api/auth/login", new LoginRequest(username, password), new TypeReference<>() {}, false);
    }

    /**
     * The logged-in user changes their own password (POST /api/auth/password).
     *
     * @param request the current password and the new one
     * @throws ApiException          400 VALIDATION_ERROR (current password wrong, new password too short or
     *                               unchanged), 401 (session missing or over), or "connection lost" when the
     *                               server cannot be reached or the 30 s timeout expires
     * @throws IllegalStateException if the request cannot be written as JSON or the answer is not valid JSON
     */
    public void changePassword(PasswordChangeRequest request) {
        send("POST", "/api/auth/password", request, new TypeReference<Void>() {});
    }

    // ---------------- users (admin) ----------------

    /**
     * Creates a user account (POST /api/users, administrator only).
     *
     * @param request username, full name, role and initial password
     * @return the new, active user
     * @throws ApiException          400 VALIDATION_ERROR (username format, password length, missing fields),
     *                               409 DUPLICATE_USERNAME, 401, 403 FORBIDDEN, or "connection lost" when the
     *                               server cannot be reached or the 30 s timeout expires
     * @throws IllegalStateException if the request cannot be written as JSON or the answer is not valid JSON
     */
    public UserResponse createUser(UserCreateRequest request) {
        return send("POST", "/api/users", request, new TypeReference<>() {});
    }

    /**
     * Renames a user, changes the role, enables or disables the account (PUT /api/users/{id},
     * administrator only).
     *
     * @param id      id of the user to change
     * @param request the new full name, role and active flag
     * @return the updated user
     * @throws ApiException          400 VALIDATION_ERROR, 404 NOT_FOUND, 409 OWN_ACCOUNT (changing one's own
     *                               role or disabling oneself), 401, 403 FORBIDDEN, or "connection lost" when
     *                               the server cannot be reached or the 30 s timeout expires
     * @throws IllegalStateException if the request cannot be written as JSON or the answer is not valid JSON
     */
    public UserResponse updateUser(int id, UserUpdateRequest request) {
        return send("PUT", "/api/users/" + id, request, new TypeReference<>() {});
    }

    /**
     * The administrator replaces the password of a user (POST /api/users/{id}/password).
     *
     * @param id      id of the user whose password is replaced
     * @param request the new password
     * @throws ApiException          400 VALIDATION_ERROR (password not 6 to 72 characters), 404 NOT_FOUND, 401,
     *                               403 FORBIDDEN, or "connection lost" when the server cannot be reached or
     *                               the 30 s timeout expires
     * @throws IllegalStateException if the request cannot be written as JSON or the answer is not valid JSON
     */
    public void resetPassword(int id, PasswordResetRequest request) {
        send("POST", "/api/users/" + id + "/password", request, new TypeReference<Void>() {});
    }

    // ---------------- zones ----------------

    /**
     * Creates a zone (POST /api/zones, administrator only).
     *
     * @param request name of the zone and whether it is rural
     * @return the new zone
     * @throws ApiException          400 VALIDATION_ERROR, 409 DUPLICATE_NAME, 401, 403 FORBIDDEN, or
     *                               "connection lost" when the server cannot be reached or the 30 s timeout
     *                               expires
     * @throws IllegalStateException if the request cannot be written as JSON or the answer is not valid JSON
     */
    public ZoneResponse createZone(ZoneRequest request) {
        return send("POST", "/api/zones", request, new TypeReference<>() {});
    }

    /**
     * Changes the name or the rural flag of a zone (PUT /api/zones/{id}, administrator only).
     *
     * @param id      id of the zone to change
     * @param request the new name and rural flag
     * @return the updated zone
     * @throws ApiException          400 VALIDATION_ERROR, 404 NOT_FOUND, 409 DUPLICATE_NAME, 401,
     *                               403 FORBIDDEN, or "connection lost" when the server cannot be reached or
     *                               the 30 s timeout expires
     * @throws IllegalStateException if the request cannot be written as JSON or the answer is not valid JSON
     */
    public ZoneResponse updateZone(int id, ZoneRequest request) {
        return send("PUT", "/api/zones/" + id, request, new TypeReference<>() {});
    }

    /**
     * Deletes a zone that has no subscribers (DELETE /api/zones/{id}, administrator only).
     *
     * @param id id of the zone to delete
     * @throws ApiException          404 NOT_FOUND, 409 ZONE_IN_USE (the zone still has subscribers), 401,
     *                               403 FORBIDDEN, or "connection lost" when the server cannot be reached or
     *                               the 30 s timeout expires
     * @throws IllegalStateException if the answer of the server is not valid JSON
     */
    public void deleteZone(int id) {
        send("DELETE", "/api/zones/" + id, null, new TypeReference<Void>() {});
    }

    // ---------------- subscribers ----------------

    /**
     * Searches the subscribers, one page at a time (GET /api/subscribers). Filters that are null or blank
     * are not sent.
     *
     * @param zoneId only subscribers of this zone, or null for all zones
     * @param status "ACTIVE" or "CLOSED", or null for both
     * @param search text looked for in the name or the phone, or null
     * @param page   page number, starting at 0
     * @param size   number of subscribers per page, 1 to 500
     * @return one page of subscribers sorted by name, each with its balance
     * @throws ApiException          400 VALIDATION_ERROR (bad status, negative page, size not 1 to 500),
     *                               404 NOT_FOUND (unknown zone), 401, or "connection lost" when the server
     *                               cannot be reached or the 30 s timeout expires
     * @throws IllegalStateException if the answer of the server is not valid JSON
     */
    public PageResponse<SubscriberResponse> getSubscribers(Integer zoneId, String status, String search, int page, int size) {
        Map<String, Object> query = new LinkedHashMap<>();
        query.put("zoneId", zoneId);
        query.put("status", status);
        query.put("search", search);
        query.put("page", page);
        query.put("size", size);
        return send("GET", "/api/subscribers" + query(query), null, new TypeReference<>() {});
    }

    /**
     * Loads one subscriber for the details screen (GET /api/subscribers/{id}).
     *
     * @param id id of the subscriber
     * @return the subscriber with its balance and all its subscriptions, oldest first
     * @throws ApiException          404 NOT_FOUND, 401, or "connection lost" when the server cannot be reached
     *                               or the 30 s timeout expires
     * @throws IllegalStateException if the answer of the server is not valid JSON
     */
    public SubscriberDetailResponse getSubscriber(int id) {
        return send("GET", "/api/subscribers/" + id, null, new TypeReference<>() {});
    }

    /**
     * Registers a subscriber (POST /api/subscribers, administrator only).
     *
     * @param request full name, phone, address and zone of the subscriber
     * @return the new subscriber, with the status ACTIVE
     * @throws ApiException          400 VALIDATION_ERROR, 404 NOT_FOUND (unknown zone), 409 DUPLICATE_PHONE,
     *                               401, 403 FORBIDDEN, or "connection lost" when the server cannot be reached
     *                               or the 30 s timeout expires
     * @throws IllegalStateException if the request cannot be written as JSON or the answer is not valid JSON
     */
    public SubscriberResponse createSubscriber(SubscriberRequest request) {
        return send("POST", "/api/subscribers", request, new TypeReference<>() {});
    }

    /**
     * Changes the name, phone, address or zone of a subscriber (PUT /api/subscribers/{id},
     * administrator only).
     *
     * @param id      id of the subscriber to change
     * @param request the new full name, phone, address and zone
     * @return the updated subscriber
     * @throws ApiException          400 VALIDATION_ERROR, 404 NOT_FOUND (subscriber or zone),
     *                               409 DUPLICATE_PHONE, 401, 403 FORBIDDEN, or "connection lost" when the
     *                               server cannot be reached or the 30 s timeout expires
     * @throws IllegalStateException if the request cannot be written as JSON or the answer is not valid JSON
     */
    public SubscriberResponse updateSubscriber(int id, SubscriberRequest request) {
        return send("PUT", "/api/subscribers/" + id, request, new TypeReference<>() {});
    }

    /**
     * Closes a subscriber who owes nothing and has no active subscription (PATCH /api/subscribers/{id}/close,
     * administrator only).
     *
     * @param id id of the subscriber to close
     * @return the subscriber, now with the status CLOSED
     * @throws ApiException          404 NOT_FOUND, 409 HAS_OPEN_ITEMS (an active subscription or an unpaid
     *                               balance remains), 401, 403 FORBIDDEN, or "connection lost" when the server
     *                               cannot be reached or the 30 s timeout expires
     * @throws IllegalStateException if the answer of the server is not valid JSON
     */
    public SubscriberResponse closeSubscriber(int id) {
        return send("PATCH", "/api/subscribers/" + id + "/close", null, new TypeReference<>() {});
    }

    // ---------------- subscriptions ----------------

    /**
     * Adds a meter to a subscriber (POST /api/subscriptions, administrator only).
     *
     * @param request subscriber, meter serial, amperage, initial reading and start date
     * @return the new subscription
     * @throws ApiException          400 VALIDATION_ERROR (e.g. amperage not a multiple of 5), 404 NOT_FOUND
     *                               (subscriber), 409 SUBSCRIBER_CLOSED, 409 DUPLICATE_METER, 401,
     *                               403 FORBIDDEN, or "connection lost" when the server cannot be reached or
     *                               the 30 s timeout expires
     * @throws IllegalStateException if the request cannot be written as JSON or the answer is not valid JSON
     */
    public SubscriptionResponse createSubscription(SubscriptionRequest request) {
        return send("POST", "/api/subscriptions", request, new TypeReference<>() {});
    }

    /**
     * Changes the meter serial, amperage, initial reading or start date of a subscription
     * (PUT /api/subscriptions/{id}, administrator only).
     *
     * @param id      id of the subscription to change
     * @param request the new values; the subscriberId must stay the same
     * @return the updated subscription
     * @throws ApiException          400 VALIDATION_ERROR (amperage, or a different subscriberId), 404 NOT_FOUND,
     *                               409 SUBSCRIBER_CLOSED, DUPLICATE_METER, SUBSCRIPTION_HAS_READINGS or
     *                               INVALID_END_DATE, 401, 403 FORBIDDEN, or "connection lost" when the server
     *                               cannot be reached or the 30 s timeout expires
     * @throws IllegalStateException if the request cannot be written as JSON or the answer is not valid JSON
     */
    public SubscriptionResponse updateSubscription(int id, SubscriptionRequest request) {
        return send("PUT", "/api/subscriptions/" + id, request, new TypeReference<>() {});
    }

    /**
     * Ends a subscription on a given day (PATCH /api/subscriptions/{id}/end, administrator only).
     *
     * @param id      id of the subscription to end
     * @param endDate last day of the subscription; not before its start date or its last reading
     * @return the subscription with its end date
     * @throws ApiException          400 VALIDATION_ERROR (no date), 404 NOT_FOUND, 409 INVALID_END_DATE (before
     *                               the start date or the last reading), 401, 403 FORBIDDEN, or "connection
     *                               lost" when the server cannot be reached or the 30 s timeout expires
     * @throws IllegalStateException if the request cannot be written as JSON or the answer is not valid JSON
     */
    public SubscriptionResponse endSubscription(int id, LocalDate endDate) {
        return send("PATCH", "/api/subscriptions/" + id + "/end", new SubscriptionEndRequest(endDate), new TypeReference<>() {});
    }

    // ---------------- tariffs ----------------

    /**
     * Creates the tariff of a month (POST /api/tariffs, administrator only).
     *
     * @param request the month, the price per kWh, the fixed fees and the rural uplift
     * @return the new tariff
     * @throws ApiException          400 VALIDATION_ERROR, 409 DUPLICATE_MONTH (the month already has a tariff),
     *                               401, 403 FORBIDDEN, or "connection lost" when the server cannot be reached
     *                               or the 30 s timeout expires
     * @throws IllegalStateException if the request cannot be written as JSON or the answer is not valid JSON
     */
    public TariffResponse createTariff(TariffRequest request) {
        return send("POST", "/api/tariffs", request, new TypeReference<>() {});
    }

    /**
     * Changes a tariff whose month is not invoiced yet (PUT /api/tariffs/{id}, administrator only).
     *
     * @param id      id of the tariff to change
     * @param request the new month, price per kWh, fixed fees and rural uplift
     * @return the updated tariff
     * @throws ApiException          400 VALIDATION_ERROR, 404 NOT_FOUND, 409 TARIFF_LOCKED (month already
     *                               invoiced), 409 DUPLICATE_MONTH, 401, 403 FORBIDDEN, or "connection lost"
     *                               when the server cannot be reached or the 30 s timeout expires
     * @throws IllegalStateException if the request cannot be written as JSON or the answer is not valid JSON
     */
    public TariffResponse updateTariff(int id, TariffRequest request) {
        return send("PUT", "/api/tariffs/" + id, request, new TypeReference<>() {});
    }

    // ---------------- readings ----------------

    /**
     * Loads the reading sheet of a zone for a month (GET /api/readings/sheet).
     *
     * @param month  month of the readings (sent as yyyy-MM)
     * @param zoneId id of the zone
     * @return one row per subscription active in the month, with the previous reading and the reading of the
     *         month if it is already entered
     * @throws ApiException          404 NOT_FOUND (unknown zone), 401, or "connection lost" when the server
     *                               cannot be reached or the 30 s timeout expires
     * @throws IllegalStateException if the answer of the server is not valid JSON
     */
    public List<ReadingSheetRow> getReadingSheet(YearMonth month, int zoneId) {
        return send("GET", "/api/readings/sheet" + query(Map.of("month", month, "zoneId", zoneId)), null,
                new TypeReference<>() {});
    }

    /**
     * Saves the readings of a month (POST /api/readings/batch). The server checks every row on its own: a
     * bad row is listed in the answer and does not block the others, so it does not raise an exception.
     *
     * @param month   month of the readings; cannot be in the future
     * @param entries one reading in kWh per subscription
     * @return the number of saved rows, the rejected rows (codes VALIDATION_ERROR, NOT_FOUND, INACTIVE,
     *         READING_BELOW_PREVIOUS, READING_ABOVE_NEXT, READING_LOCKED) and the warnings (HIGH_CONSUMPTION)
     * @throws ApiException          400 VALIDATION_ERROR (month missing or in the future), 401, or "connection
     *                               lost" when the server cannot be reached or the 30 s timeout expires
     * @throws IllegalStateException if the request cannot be written as JSON or the answer is not valid JSON
     */
    public ReadingBatchResponse saveReadings(YearMonth month, List<ReadingEntry> entries) {
        return send("POST", "/api/readings/batch", new ReadingBatchRequest(month, entries), new TypeReference<>() {});
    }

    // ---------------- invoices and payments ----------------

    /**
     * Lists the invoices that match the filters (GET /api/invoices). Filters that are null or blank are
     * not sent.
     *
     * @param month        only invoices of this billing month, or null for all months
     * @param subscriberId only invoices of this subscriber, or null for all subscribers
     * @param status       "UNPAID", "PARTIAL", "PAID" or "VOID", or null for all
     * @return the matching invoices; paid, balance and status are computed from the payments
     * @throws ApiException          400 VALIDATION_ERROR (bad month or status), 404 NOT_FOUND (unknown
     *                               subscriber), 401, or "connection lost" when the server cannot be reached
     *                               or the 30 s timeout expires
     * @throws IllegalStateException if the answer of the server is not valid JSON
     */
    public List<InvoiceResponse> getInvoices(YearMonth month, Integer subscriberId, String status) {
        Map<String, Object> query = new LinkedHashMap<>();
        query.put("month", month);
        query.put("subscriberId", subscriberId);
        query.put("status", status);
        return send("GET", "/api/invoices" + query(query), null, new TypeReference<>() {});
    }

    /**
     * Voids an invoice that has no payment (POST /api/invoices/{id}/void, administrator only).
     *
     * @param id     id of the invoice to void
     * @param reason why it is voided (required, at most 200 characters)
     * @return the invoice, now with the status VOID
     * @throws ApiException          400 VALIDATION_ERROR (reason missing), 404 NOT_FOUND, 409 INVOICE_VOID
     *                               (already void), 409 INVOICE_HAS_PAYMENTS, 401, 403 FORBIDDEN, or
     *                               "connection lost" when the server cannot be reached or the 30 s timeout
     *                               expires
     * @throws IllegalStateException if the request cannot be written as JSON or the answer is not valid JSON
     */
    public InvoiceResponse voidInvoice(int id, String reason) {
        return send("POST", "/api/invoices/" + id + "/void", new VoidInvoiceRequest(reason), new TypeReference<>() {});
    }

    /**
     * Records a payment on an invoice (POST /api/invoices/{id}/payments). Partial payments are allowed.
     *
     * @param invoiceId id of the invoice that is paid
     * @param request   the amount in whole LBP and the method (CASH or TRANSFER)
     * @return the receipt number and what is still owed on the invoice
     * @throws ApiException          400 VALIDATION_ERROR, 404 NOT_FOUND, 409 INVOICE_VOID, 409 OVERPAYMENT
     *                               (amount above the balance), 401, or "connection lost" when the server
     *                               cannot be reached or the 30 s timeout expires
     * @throws IllegalStateException if the request cannot be written as JSON or the answer is not valid JSON
     */
    public PaymentResponse recordPayment(int invoiceId, PaymentRequest request) {
        return send("POST", "/api/invoices/" + invoiceId + "/payments", request, new TypeReference<>() {});
    }

    // ---------------- audit trail (admin) ----------------

    /**
     * Reads one page of the audit trail (GET /api/audit), newest event first.
     *
     * @param type kind of event to show (PAYMENT_RECORDED, INVOICE_VOIDED, BILLING_RUN_COMPLETED), or null for all
     * @param page page number, starting at 0
     * @param size number of lines per page
     * @return the page with its position in the whole trail
     * @throws ApiException          400 VALIDATION_ERROR (unknown type), 401, 403 FORBIDDEN, or the server
     *                               cannot be reached
     * @throws IllegalStateException if the answer of the server is not valid JSON
     */
    public PageResponse<AuditEventResponse> getAuditEvents(String type, int page, int size) {
        Map<String, Object> query = new LinkedHashMap<>();
        query.put("type", type);
        query.put("page", page);
        query.put("size", size);
        return send("GET", "/api/audit" + query(query), null, new TypeReference<>() {});
    }

    // ---------------- plumbing ----------------

    /**
     * Sends a call with the token of the session; shortcut for the five-argument send.
     *
     * @param method HTTP method, e.g. "GET" or "POST"
     * @param path   path and query string after the base URL, e.g. "/api/zones/3"
     * @param body   object sent as the JSON body, or null for no body
     * @param type   type the JSON answer is read into
     * @param <T>    type of the answer
     * @return the answer of the server, or null when it has no body (204 No Content)
     * @throws ApiException          if the server answers with a status of 400 or more, cannot be reached or
     *                               does not answer within 30 s
     * @throws IllegalStateException if the body cannot be written as JSON or the answer is not valid JSON
     */
    private <T> T send(String method, String path, Object body, TypeReference<T> type) {
        return send(method, path, body, type, true);
    }

    /**
     * Sends one HTTP call and reads its answer: writes the body as JSON, adds the "Authorization: Bearer"
     * header, waits at most 30 seconds, and turns an error status into an ApiException.
     *
     * @param method        HTTP method, e.g. "GET" or "POST"
     * @param path          path and query string after the base URL, e.g. "/api/zones/3"
     * @param body          object sent as the JSON body, or null for no body
     * @param type          type the JSON answer is read into
     * @param authenticated true to send the token of the session if there is one; false for the login call
     * @param <T>           type of the answer
     * @return the answer of the server, or null when it has no body (204 No Content)
     * @throws ApiException          with the server's JSON error (HTTP status and code) if the status is 400
     *                               or more; as "connection lost" (status 0) if the server cannot be reached,
     *                               the 30 s timeout expires or the calling thread is interrupted
     * @throws IllegalStateException if the body cannot be written as JSON or the answer is not valid JSON
     */
    private <T> T send(String method, String path, Object body, TypeReference<T> type, boolean authenticated) {
        // Serialise first: a JSON error is a programming error, not a lost connection
        String json;
        try {
            json = body == null ? null : mapper.writeValueAsString(body);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Cannot convert the request to JSON", e);
        }
        HttpResponse<String> response;
        try {
            HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(baseUrl + path))
                    .timeout(Duration.ofSeconds(30))
                    .header("Accept", "application/json")
                    .header("Content-Type", "application/json")
                    .method(method, json == null ? HttpRequest.BodyPublishers.noBody()
                            : HttpRequest.BodyPublishers.ofString(json));
            if (authenticated && SessionContext.getToken() != null) {
                request.header("Authorization", "Bearer " + SessionContext.getToken());
            }
            response = http.send(request.build(), HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw ApiException.connectionLost(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw ApiException.connectionLost(e);
        }

        try {
            if (response.statusCode() >= 400) {
                throw new ApiException(readError(response));
            }
            if (response.body() == null || response.body().isBlank()) {
                return null;   // 204 No Content
            }
            return mapper.readValue(response.body(), type);
        } catch (IOException e) {
            throw new IllegalStateException("Unexpected answer from the server: " + response.body(), e);
        }
    }

    /**
     * Reads the error of an answer whose status is 400 or more.
     *
     * @param response the HTTP answer with its body as text
     * @return the server's JSON error; if the body is not in that shape (e.g. a proxy page), an error built
     *         from the HTTP status with the code "HTTP_" followed by the status
     */
    private ErrorResponse readError(HttpResponse<String> response) {
        try {
            return mapper.readValue(response.body(), ErrorResponse.class);
        } catch (IOException e) {
            // not our JSON error shape (e.g. a proxy page): keep the status, describe it plainly
            return new ErrorResponse(response.statusCode(), "HTTP_" + response.statusCode(),
                    "The server answered with status " + response.statusCode(), List.of(), LocalDateTime.now());
        }
    }

    /**
     * Builds the query string of a URL. Values are URL-encoded; parameters whose value is null or blank
     * are left out.
     *
     * @param params parameter names and their values, in the order they are written
     * @return e.g. "?month=2026-10&amp;zoneId=3", or an empty text when no parameter has a value
     */
    private static String query(Map<String, Object> params) {
        StringJoiner joiner = new StringJoiner("&", "?", "");
        joiner.setEmptyValue("");
        params.forEach((key, value) -> {
            if (value != null && !value.toString().isBlank()) {
                joiner.add(key + "=" + URLEncoder.encode(value.toString(), StandardCharsets.UTF_8));
            }
        });
        return joiner.toString();
    }
}
