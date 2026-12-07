package org.example.ishtirak.server.billing;

import org.example.ishtirak.server.event.DomainEventType;
import org.example.ishtirak.server.event.DomainEvents;
import org.example.ishtirak.server.reading.ReadingService;
import org.example.ishtirak.common.billing.BillingRunResponse;
import org.example.ishtirak.common.billing.MissingReading;
import org.example.ishtirak.server.exception.ConflictException;
import org.example.ishtirak.server.exception.ResourceNotFoundException;
import org.example.ishtirak.server.tariff.TariffMapper;
import org.example.ishtirak.server.invoice.Invoice;
import org.example.ishtirak.server.reading.MeterReading;
import org.example.ishtirak.server.subscription.Subscription;
import org.example.ishtirak.server.tariff.TariffMonth;
import org.example.ishtirak.server.invoice.InvoiceRepository;
import org.example.ishtirak.server.reading.MeterReadingRepository;
import org.example.ishtirak.server.subscription.SubscriptionRepository;
import org.example.ishtirak.server.tariff.TariffMonthRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The monthly billing run: turns each reading of the month into an invoice, using the month's tariff
 * and BillingCalculator. Called by BillingController. Throws 404 TARIFF_NOT_FOUND when the month has no tariff.
 */
@Service
public class BillingService {
    private final TariffMonthRepository tariffRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final MeterReadingRepository readingRepository;
    private final InvoiceRepository invoiceRepository;
    private final ReadingService readingService;
    private final TariffMapper tariffMapper;
    private final DomainEvents events;
    private final BillingCalculator calculator = new BillingCalculator();

    /**
     * Months whose billing run is executing right now. This is state shared by every request thread
     * (REST and gRPC), so it is a concurrent set: add() checks and inserts in one atomic step, which a
     * plain HashSet cannot guarantee when two administrators start the same month at the same moment.
     */
    private final Set<YearMonth> runningMonths = ConcurrentHashMap.newKeySet();

    /**
     * Creates the service with its collaborators.
     *
     * @param tariffRepository       repository of the monthly tariffs
     * @param subscriptionRepository repository of the subscriptions
     * @param readingRepository      repository of the meter readings
     * @param invoiceRepository      repository of the invoices
     * @param readingService         gives the previous reading of a subscription
     * @param tariffMapper           builds the calculator rates from a tariff
     * @param events                 announces a finished run as a domain event
     */
    public BillingService(TariffMonthRepository tariffRepository, SubscriptionRepository subscriptionRepository,
                          MeterReadingRepository readingRepository, InvoiceRepository invoiceRepository,
                          ReadingService readingService, TariffMapper tariffMapper, DomainEvents events) {
        this.tariffRepository = tariffRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.readingRepository = readingRepository;
        this.invoiceRepository = invoiceRepository;
        this.readingService = readingService;
        this.tariffMapper = tariffMapper;
        this.events = events;
    }

    /**
     * Generates every invoice of a month in ONE transaction. Idempotent: readings that already have a
     * non-voided invoice are skipped (also enforced by the partial unique index uq_invoice_reading_not_voided).
     *
     * @param month the month to bill
     * @return the number of invoices created and skipped, the subscriptions without a reading and the
     *         total billed
     * @throws ResourceNotFoundException 404 TARIFF_NOT_FOUND if no tariff has been entered for the month
     * @throws ConflictException 409 BILLING_IN_PROGRESS if the same month is being billed by another call
     *         right now
     * @throws IllegalArgumentException if a stored reading is below the previous one or a stored amperage
     *         is invalid (not expected: both are validated when they are saved)
     */
    @Transactional
    public BillingRunResponse generateInvoices(YearMonth month) {
        return generateInvoices(month, BillingProgressListener.NONE);
    }

    /**
     * Same billing run, reporting its progress to a listener before each subscription is handled
     * (used by the gRPC server-streaming call). If the listener throws, e.g. because the caller
     * cancelled, the exception leaves this method and the whole run is rolled back.
     *
     * @param month    the month to bill
     * @param listener receives the progress; BillingProgressListener.NONE to ignore it
     * @return the number of invoices created and skipped, the subscriptions without a reading and the
     *         total billed
     * @throws ResourceNotFoundException 404 TARIFF_NOT_FOUND if no tariff has been entered for the month
     * @throws ConflictException 409 BILLING_IN_PROGRESS when the same month is being billed by another
     *         call right now
     * @throws IllegalArgumentException if a stored reading is below the previous one or a stored amperage
     *         is invalid (not expected: both are validated when they are saved)
     * @throws RuntimeException any exception thrown by the listener, e.g. a CancellationException when
     *         the caller cancelled
     */
    @Transactional
    public BillingRunResponse generateInvoices(YearMonth month, BillingProgressListener listener) {
        if (!runningMonths.add(month)) {
            throw new ConflictException("BILLING_IN_PROGRESS",
                    "The billing run of " + month + " is already in progress");
        }
        try {
            return runBilling(month, listener);
        } finally {
            runningMonths.remove(month);
        }
    }

    /**
     * The billing run itself: locks the tariff of the month, then creates one invoice for every active
     * subscription that has a reading and no non-voided invoice yet. Runs inside the caller's transaction.
     *
     * @param month    the month to bill
     * @param listener called before each subscription is handled
     * @return the number of invoices created and skipped, the subscriptions without a reading and the
     *         total billed
     * @throws ResourceNotFoundException 404 TARIFF_NOT_FOUND if no tariff has been entered for the month
     * @throws IllegalArgumentException if a stored reading is below the previous one or a stored amperage
     *         is invalid (not expected: both are validated when they are saved)
     * @throws RuntimeException any exception thrown by the listener
     */
    private BillingRunResponse runBilling(YearMonth month, BillingProgressListener listener) {
        LocalDate monthStart = month.atDay(1);
        // row lock on the tariff: a run of the same month that got past runningMonths (it started in the
        // instant before this one commits, or on another server instance) waits here until the commit,
        // then finds the invoices and skips them
        TariffMonth tariff = tariffRepository.findForUpdateByBillingMonth(monthStart)
                .orElseThrow(() -> new ResourceNotFoundException("TARIFF_NOT_FOUND",
                        "No tariff has been entered for " + month));
        BillingCalculator.Rates rates = tariffMapper.toRates(tariff);

        int created = 0;
        int skipped = 0;
        BigDecimal totalBilled = BigDecimal.ZERO;
        List<MissingReading> missing = new ArrayList<>();

        List<Subscription> subscriptions = subscriptionRepository.findActiveInMonth(monthStart, month.atEndOfMonth());
        int processed = 0;
        for (Subscription subscription : subscriptions) {
            listener.onProgress(++processed, subscriptions.size(), subscription.getSubscriber().getFullName());
            Optional<MeterReading> reading = readingRepository.findBySubscriptionIdAndBillingMonth(subscription.getId(), monthStart);
            if (reading.isEmpty()) {
                missing.add(new MissingReading(subscription.getId(), subscription.getSubscriber().getFullName(),
                        subscription.getMeterSerial(), subscription.getSubscriber().getZone().getName()));
                continue;
            }
            if (invoiceRepository.existsByReadingIdAndVoidedFalse(reading.get().getId())) {
                skipped++;
                continue;
            }
            BigDecimal previous = readingService.previousReading(subscription, monthStart);
            BillingCalculator.Result result = calculator.calculate(
                    previous,
                    reading.get().getReadingValue(),
                    subscription.getAmperage(),
                    subscription.getSubscriber().getZone().isRural(),
                    rates);

            Invoice invoice = new Invoice();
            invoice.setReading(reading.get());
            invoice.setConsumptionKwh(result.consumptionKwh());
            invoice.setAmountDue(result.amountDue());
            invoice.setIssuedAt(LocalDateTime.now());
            invoiceRepository.save(invoice);
            created++;
            totalBilled = totalBilled.add(result.amountDue());
        }
        // published to Kafka only after the run has committed; a cancelled run publishes nothing
        events.publish(DomainEventType.BILLING_RUN_COMPLETED, Map.of(
                "month", month.toString(),
                "created", created,
                "skipped", skipped,
                "missingReadings", missing.size(),
                "totalBilled", totalBilled));
        return new BillingRunResponse(month, created, skipped, missing, totalBilled);
    }
}
