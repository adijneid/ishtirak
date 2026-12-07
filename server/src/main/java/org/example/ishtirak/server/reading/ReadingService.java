package org.example.ishtirak.server.reading;

import org.example.ishtirak.common.reading.ReadingBatchRequest;
import org.example.ishtirak.common.reading.ReadingBatchResponse;
import org.example.ishtirak.common.reading.ReadingEntry;
import org.example.ishtirak.common.reading.ReadingIssue;
import org.example.ishtirak.common.reading.ReadingSheetRow;
import org.example.ishtirak.server.exception.BadRequestException;
import org.example.ishtirak.server.exception.ResourceNotFoundException;
import org.example.ishtirak.server.user.AppUser;
import org.example.ishtirak.server.subscription.Subscription;
import org.example.ishtirak.server.user.AppUserRepository;
import org.example.ishtirak.server.invoice.InvoiceRepository;
import org.example.ishtirak.server.subscription.SubscriptionRepository;
import org.example.ishtirak.server.zone.ZoneRepository;
import org.example.ishtirak.server.security.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Monthly meter readings: the reading sheet of a zone and saving a batch of readings.
 * Called by ReadingController; previousReading is also used by BillingService.
 */
@Service
public class ReadingService {
    /** HIGH_CONSUMPTION warning above this multiple of the 3-month average (proposal). */
    private static final BigDecimal HIGH_CONSUMPTION_FACTOR = new BigDecimal("3");
    private static final int AVERAGE_MONTHS = 3;

    private final MeterReadingRepository repository;
    private final SubscriptionRepository subscriptionRepository;
    private final InvoiceRepository invoiceRepository;
    private final ZoneRepository zoneRepository;
    private final AppUserRepository userRepository;
    private final ReadingMapper mapper;

    /**
     * Creates the service with its collaborators.
     *
     * @param repository             repository of the meter readings
     * @param subscriptionRepository repository of the subscriptions
     * @param invoiceRepository      repository of the invoices, used to know if a reading is invoiced
     * @param zoneRepository         repository of the zones, used to check the zone of a sheet
     * @param userRepository         repository of the users, used to reference the user who enters readings
     * @param mapper                 converts subscriptions and readings into reading sheet rows
     */
    public ReadingService(MeterReadingRepository repository, SubscriptionRepository subscriptionRepository,
                          InvoiceRepository invoiceRepository, ZoneRepository zoneRepository,
                          AppUserRepository userRepository, ReadingMapper mapper) {
        this.repository = repository;
        this.subscriptionRepository = subscriptionRepository;
        this.invoiceRepository = invoiceRepository;
        this.zoneRepository = zoneRepository;
        this.userRepository = userRepository;
        this.mapper = mapper;
    }

    /**
     * The reading sheet of a zone for a month: every subscription active in the month with its previous
     * reading, its current reading (null if not entered yet) and whether it is already invoiced.
     *
     * @param month  the month of the sheet
     * @param zoneId id of the zone
     * @return one row per subscription of the zone active in the month; empty if there is none
     * @throws ResourceNotFoundException 404 NOT_FOUND if the zone does not exist
     */
    @Transactional(readOnly = true)
    public List<ReadingSheetRow> getSheet(YearMonth month, Integer zoneId) {
        if (!zoneRepository.existsById(zoneId)) {
            throw new ResourceNotFoundException("Zone not found: " + zoneId);
        }
        LocalDate monthStart = month.atDay(1);
        return subscriptionRepository.findActiveInMonthByZone(zoneId, monthStart, month.atEndOfMonth()).stream()
                .map(s -> {
                    Optional<MeterReading> current = repository.findBySubscriptionIdAndBillingMonth(s.getId(), monthStart);
                    return mapper.toSheetRow(
                            s,
                            previousReading(s, monthStart),
                            current.map(MeterReading::getReadingValue).orElse(null),
                            current.map(r -> invoiceRepository.existsByReadingIdAndVoidedFalse(r.getId())).orElse(false));
                })
                .toList();
    }

    /**
     * Saves a zone's readings. Every row is checked on its own: valid rows are saved even if others are rejected.
     * A rejected row is reported in the response with a code (VALIDATION_ERROR, NOT_FOUND, INACTIVE,
     * READING_BELOW_PREVIOUS, READING_ABOVE_NEXT, READING_LOCKED), not with an exception. A saved row
     * above 3 times the recent average consumption adds a HIGH_CONSUMPTION warning.
     *
     * @param request the month and the readings to save, one entry per subscription
     * @return the number of saved rows, the rejected rows with their code and the warnings
     * @throws BadRequestException 400 VALIDATION_ERROR if the month is in the future
     * @throws org.example.ishtirak.server.exception.UnauthorizedException 401 UNAUTHORIZED if the call is
     *         not authenticated
     */
    @Transactional
    public ReadingBatchResponse saveBatch(ReadingBatchRequest request) {
        YearMonth month = request.month();
        if (month.isAfter(YearMonth.now())) {
            throw new BadRequestException("month", "cannot be in the future");
        }
        LocalDate monthStart = month.atDay(1);
        AppUser reader = userRepository.getReferenceById(CurrentUser.get().id());

        int saved = 0;
        List<ReadingIssue> rejected = new ArrayList<>();
        List<ReadingIssue> warnings = new ArrayList<>();

        for (ReadingEntry entry : request.entries()) {
            Integer subscriptionId = entry.subscriptionId();   // never null: checked by Bean Validation
            Optional<Subscription> found = subscriptionRepository.findById(subscriptionId);
            if (found.isEmpty()) {
                rejected.add(new ReadingIssue(subscriptionId, "NOT_FOUND", "Subscription not found"));
                continue;
            }
            Subscription subscription = found.get();
            if (!subscription.isActiveIn(month)) {
                rejected.add(new ReadingIssue(subscriptionId, "INACTIVE", "The subscription is not active in " + month));
                continue;
            }
            BigDecimal value = entry.value();
            if (value == null || value.signum() < 0 || value.stripTrailingZeros().scale() > 1
                    || value.precision() - value.scale() > 9) {
                rejected.add(new ReadingIssue(subscriptionId, "VALIDATION_ERROR",
                        "The reading must be a number of at most one decimal and not negative"));
                continue;
            }
            BigDecimal previous = previousReading(subscription, monthStart);
            if (value.compareTo(previous) < 0) {
                rejected.add(new ReadingIssue(subscriptionId, "READING_BELOW_PREVIOUS",
                        "The reading " + value.toPlainString() + " is below the previous one (" + previous.toPlainString() + ")"));
                continue;
            }
            Optional<MeterReading> next = repository
                    .findTopBySubscriptionIdAndBillingMonthGreaterThanOrderByBillingMonthAsc(subscriptionId, monthStart);
            if (next.isPresent() && value.compareTo(next.get().getReadingValue()) > 0) {
                rejected.add(new ReadingIssue(subscriptionId, "READING_ABOVE_NEXT",
                        "The reading is above the one already saved for " + YearMonth.from(next.get().getBillingMonth())));
                continue;
            }

            Optional<MeterReading> existing = repository.findBySubscriptionIdAndBillingMonth(subscriptionId, monthStart);
            if (existing.isPresent() && invoiceRepository.existsByReadingIdAndVoidedFalse(existing.get().getId())) {
                if (existing.get().getReadingValue().compareTo(value) != 0) {
                    rejected.add(new ReadingIssue(subscriptionId, "READING_LOCKED",
                            "The reading is already invoiced and cannot change"));
                }
                continue; // same value as the invoiced one: nothing to do
            }

            MeterReading reading = existing.orElseGet(MeterReading::new);
            reading.setSubscription(subscription);
            reading.setBillingMonth(monthStart);
            reading.setReadingValue(value.setScale(1, RoundingMode.UNNECESSARY));
            reading.setReadAt(LocalDateTime.now());
            reading.setReadBy(reader);
            repository.save(reading);
            saved++;

            BigDecimal average = averageConsumption(subscription, monthStart);
            BigDecimal consumption = value.subtract(previous);
            if (average != null && average.signum() > 0
                    && consumption.compareTo(average.multiply(HIGH_CONSUMPTION_FACTOR)) > 0) {
                warnings.add(new ReadingIssue(subscriptionId, "HIGH_CONSUMPTION",
                        consumption.toPlainString() + " kWh is more than 3 times the recent average ("
                                + average.setScale(1, RoundingMode.HALF_UP).toPlainString() + " kWh)"));
            }
        }
        return new ReadingBatchResponse(saved, rejected, warnings);
    }

    /**
     * Helpers
     */
    /**
     * Latest reading before the month, or the subscription's initial reading for its first month.
     *
     * @param subscription the subscription
     * @param monthStart   first day of the month
     * @return the meter value in kWh the consumption of the month is counted from
     */
    public BigDecimal previousReading(Subscription subscription, LocalDate monthStart) {
        return repository
                .findTopBySubscriptionIdAndBillingMonthLessThanOrderByBillingMonthDesc(subscription.getId(), monthStart)
                .map(MeterReading::getReadingValue)
                .orElse(subscription.getInitialReading());
    }

    /**
     * Average consumption of the (up to) 3 months before this one; null when there is no history yet.
     *
     * @param subscription the subscription
     * @param monthStart   first day of the month
     * @return the average in kWh with 4 decimals, or null if the subscription has no earlier reading
     */
    private BigDecimal averageConsumption(Subscription subscription, LocalDate monthStart) {
        List<MeterReading> history = repository
                .findBySubscriptionIdAndBillingMonthLessThanOrderByBillingMonthAsc(subscription.getId(), monthStart);
        if (history.isEmpty()) {
            return null;
        }
        List<BigDecimal> consumptions = new ArrayList<>();
        BigDecimal before = subscription.getInitialReading();
        for (MeterReading reading : history) {
            consumptions.add(reading.getReadingValue().subtract(before));
            before = reading.getReadingValue();
        }
        List<BigDecimal> recent = consumptions.subList(Math.max(0, consumptions.size() - AVERAGE_MONTHS), consumptions.size());
        BigDecimal total = recent.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        return total.divide(BigDecimal.valueOf(recent.size()), 4, RoundingMode.HALF_UP);
    }
}
