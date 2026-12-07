package org.example.ishtirak.client.service;

import org.example.ishtirak.client.api.ApiClient;
import org.example.ishtirak.client.api.GrpcClient;

/**
 * Creates the services once and hands them to the controllers. This is the only place where the
 * services are wired to the client layer: a controller asks for a service here and never sees
 * ApiClient or GrpcClient.
 * <pre>
 * controller -> service (this package) -> api (ApiClient for REST, GrpcClient for gRPC) -> server
 * </pre>
 */
public final class Services {
    private static final ApiClient REST = ApiClient.get();
    private static final GrpcClient GRPC = GrpcClient.get();

    private static final AuthService AUTH = new AuthService(REST);
    private static final UserService USERS = new UserService(REST, GRPC);
    private static final ZoneService ZONES = new ZoneService(REST, GRPC);
    private static final SubscriberService SUBSCRIBERS = new SubscriberService(REST);
    private static final SubscriptionService SUBSCRIPTIONS = new SubscriptionService(REST);
    private static final TariffService TARIFFS = new TariffService(REST, GRPC);
    private static final ReadingService READINGS = new ReadingService(REST);
    private static final BillingService BILLING = new BillingService(REST, GRPC);
    private static final InvoiceService INVOICES = new InvoiceService(REST, GRPC);
    private static final PaymentService PAYMENTS = new PaymentService(REST);
    private static final ReportService REPORTS = new ReportService(GRPC);
    private static final AuditService AUDIT = new AuditService(REST);

    /** Not used: the class only has static methods and is never instantiated. */
    private Services() {
    }

    /**
     * Gives the authentication service.
     *
     * @return logging in and out, and changing one's own password
     */
    public static AuthService auth() {
        return AUTH;
    }

    /**
     * Gives the user service.
     *
     * @return user accounts
     */
    public static UserService users() {
        return USERS;
    }

    /**
     * Gives the zone service.
     *
     * @return zones
     */
    public static ZoneService zones() {
        return ZONES;
    }

    /**
     * Gives the subscriber service.
     *
     * @return subscribers
     */
    public static SubscriberService subscribers() {
        return SUBSCRIBERS;
    }

    /**
     * Gives the subscription service.
     *
     * @return subscriptions (meters)
     */
    public static SubscriptionService subscriptions() {
        return SUBSCRIPTIONS;
    }

    /**
     * Gives the tariff service.
     *
     * @return monthly tariffs
     */
    public static TariffService tariffs() {
        return TARIFFS;
    }

    /**
     * Gives the reading service.
     *
     * @return the monthly reading sheet
     */
    public static ReadingService readings() {
        return READINGS;
    }

    /**
     * Gives the billing service.
     *
     * @return the billing run
     */
    public static BillingService billing() {
        return BILLING;
    }

    /**
     * Gives the invoice service.
     *
     * @return invoices and their payment history
     */
    public static InvoiceService invoices() {
        return INVOICES;
    }

    /**
     * Gives the payment service.
     *
     * @return recording payments
     */
    public static PaymentService payments() {
        return PAYMENTS;
    }

    /**
     * Gives the report service.
     *
     * @return the admin reports
     */
    public static ReportService reports() {
        return REPORTS;
    }

    /**
     * Gives the audit service.
     *
     * @return the audit trail
     */
    public static AuditService audit() {
        return AUDIT;
    }

    /** Releases the network resources of the client layer; called once when the application exits. */
    public static void shutdown() {
        GRPC.shutdown();
    }
}
