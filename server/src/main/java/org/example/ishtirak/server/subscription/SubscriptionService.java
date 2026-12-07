package org.example.ishtirak.server.subscription;

import org.example.ishtirak.common.subscription.SubscriptionEndRequest;
import org.example.ishtirak.common.subscription.SubscriptionRequest;
import org.example.ishtirak.common.subscription.SubscriptionResponse;
import org.example.ishtirak.common.subscriber.SubscriberStatus;
import org.example.ishtirak.server.exception.BadRequestException;
import org.example.ishtirak.server.exception.ConflictException;
import org.example.ishtirak.server.exception.ResourceNotFoundException;
import org.example.ishtirak.server.reading.MeterReading;
import org.example.ishtirak.server.subscriber.Subscriber;
import org.example.ishtirak.server.reading.MeterReadingRepository;
import org.example.ishtirak.server.subscriber.SubscriberRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * Business rules for subscriptions: amperage in steps of 5 A, unique meter serial, and ending a
 * subscription. Called by SubscriptionController.
 */
@Service
public class SubscriptionService {
    private final SubscriptionRepository repository;
    private final SubscriberRepository subscriberRepository;
    private final MeterReadingRepository readingRepository;
    private final SubscriptionMapper mapper;

    /**
     * Creates the service.
     *
     * @param repository           access to the subscription table
     * @param subscriberRepository used to load the subscriber of a new subscription
     * @param readingRepository    used to check the readings of a subscription
     * @param mapper               converts between Subscription entities and DTOs
     */
    public SubscriptionService(SubscriptionRepository repository, SubscriberRepository subscriberRepository,
                               MeterReadingRepository readingRepository, SubscriptionMapper mapper) {
        this.repository = repository;
        this.subscriberRepository = subscriberRepository;
        this.readingRepository = readingRepository;
        this.mapper = mapper;
    }

    /**
     * Returns one subscription.
     *
     * @param id id of the subscription
     * @return the subscription
     * @throws ResourceNotFoundException 404 NOT_FOUND if no subscription has this id
     */
    @Transactional(readOnly = true)
    public SubscriptionResponse findById(Integer id) {
        return mapper.toResponse(findEntity(id));
    }

    /**
     * Opens a subscription for an ACTIVE subscriber.
     *
     * @param request subscriber, meter serial, amperage, initial reading and start date
     * @return the created subscription
     * @throws BadRequestException       400 VALIDATION_ERROR if the amperage is not a multiple of 5
     * @throws ResourceNotFoundException 404 NOT_FOUND if no subscriber has the requested id
     * @throws ConflictException         409 SUBSCRIBER_CLOSED if the subscriber is closed,
     *                                   409 DUPLICATE_METER if the meter serial is already registered
     */
    @Transactional
    public SubscriptionResponse create(SubscriptionRequest request) {
        checkAmperage(request.amperage());
        Subscriber subscriber = subscriberRepository.findById(request.subscriberId())
                .orElseThrow(() -> new ResourceNotFoundException("Subscriber not found: " + request.subscriberId()));
        if (subscriber.getStatus() != SubscriberStatus.ACTIVE) {
            throw new ConflictException("SUBSCRIBER_CLOSED", "The subscriber is closed");
        }
        if (repository.existsByMeterSerialIgnoreCase(request.meterSerial().trim())) {
            throw new ConflictException("DUPLICATE_METER", "Meter " + request.meterSerial().trim() + " is already registered");
        }
        return mapper.toResponse(repository.save(mapper.toEntity(request, subscriber)));
    }

    /**
     * Changes meter serial or amperage. Issued invoices keep their snapshot amounts, so a new amperage
     * applies from the next billing month that has not been invoiced yet.
     *
     * @param id      id of the subscription to update
     * @param request new meter serial, amperage, initial reading and start date, with the unchanged
     *                subscriberId
     * @return the updated subscription
     * @throws BadRequestException       400 VALIDATION_ERROR if the amperage is not a multiple of 5 or the
     *                                   subscriberId differs from the subscription's subscriber
     * @throws ResourceNotFoundException 404 NOT_FOUND if no subscription has this id
     * @throws ConflictException         409 SUBSCRIBER_CLOSED if the subscriber is closed,
     *                                   409 DUPLICATE_METER if another subscription has this meter serial,
     *                                   409 SUBSCRIPTION_HAS_READINGS if the initial reading or start date
     *                                   changes while readings exist,
     *                                   409 INVALID_END_DATE if the new start date is after the end date
     */
    @Transactional
    public SubscriptionResponse update(Integer id, SubscriptionRequest request) {
        checkAmperage(request.amperage());
        Subscription subscription = findEntity(id);
        if (!subscription.getSubscriber().getId().equals(request.subscriberId())) {
            throw new BadRequestException("subscriberId", "a subscription cannot be moved to another subscriber");
        }
        if (subscription.getSubscriber().getStatus() != SubscriberStatus.ACTIVE) {
            throw new ConflictException("SUBSCRIBER_CLOSED", "The subscriber is closed");
        }
        if (repository.existsByMeterSerialIgnoreCaseAndIdNot(request.meterSerial().trim(), id)) {
            throw new ConflictException("DUPLICATE_METER", "Meter " + request.meterSerial().trim() + " is already registered");
        }
        boolean baseChanged = subscription.getInitialReading().compareTo(request.initialReading()) != 0
                || !subscription.getStartDate().equals(request.startDate());
        if (baseChanged && readingRepository.existsBySubscriptionId(id)) {
            throw new ConflictException("SUBSCRIPTION_HAS_READINGS",
                    "Initial reading and start date cannot change once readings exist");
        }
        if (subscription.getEndDate() != null && subscription.getEndDate().isBefore(request.startDate())) {
            throw new ConflictException("INVALID_END_DATE", "The start date would be after the end date");
        }
        subscription.setMeterSerial(request.meterSerial().trim());
        subscription.setAmperage(request.amperage().shortValue());
        subscription.setInitialReading(request.initialReading());
        subscription.setStartDate(request.startDate());
        return mapper.toResponse(repository.save(subscription));
    }

    /**
     * Sets the end date. It cannot be before the start date or before the month of the last saved reading.
     *
     * @param id      id of the subscription to end
     * @param request the end date
     * @return the subscription with its end date
     * @throws ResourceNotFoundException 404 NOT_FOUND if no subscription has this id
     * @throws ConflictException         409 INVALID_END_DATE if the end date is before the start date or
     *                                   before the month of the last reading
     */
    @Transactional
    public SubscriptionResponse end(Integer id, SubscriptionEndRequest request) {
        Subscription subscription = findEntity(id);
        if (request.endDate().isBefore(subscription.getStartDate())) {
            throw new ConflictException("INVALID_END_DATE", "The end date is before the start date");
        }
        Optional<MeterReading> lastReading = readingRepository.findTopBySubscriptionIdOrderByBillingMonthDesc(id);
        if (lastReading.isPresent() && request.endDate().isBefore(lastReading.get().getBillingMonth())) {
            throw new ConflictException("INVALID_END_DATE",
                    "The end date is before the last reading (" + lastReading.get().getBillingMonth() + ")");
        }
        subscription.setEndDate(request.endDate());
        return mapper.toResponse(repository.save(subscription));
    }

    /**
     * Helpers
     */
    /**
     * Loads the entity or throws 404 NOT_FOUND.
     *
     * @param id id of the subscription
     * @return the subscription entity
     * @throws ResourceNotFoundException 404 NOT_FOUND if no subscription has this id
     */
    public Subscription findEntity(Integer id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Subscription not found: " + id));
    }

    /**
     * Checks the rule Bean Validation cannot express: amperage comes in steps of 5 A.
     *
     * @param amperage the requested amperage
     * @throws BadRequestException 400 VALIDATION_ERROR if the amperage is not a multiple of 5
     */
    private void checkAmperage(Integer amperage) {
        if (amperage % 5 != 0) {
            throw new BadRequestException("amperage", "must be a multiple of 5");
        }
    }
}
