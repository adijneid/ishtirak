package org.example.ishtirak.server.subscriber;

import jakarta.persistence.criteria.Predicate;
import org.example.ishtirak.common.dto.PageResponse;
import org.example.ishtirak.common.subscriber.SubscriberDetailResponse;
import org.example.ishtirak.common.subscriber.SubscriberRequest;
import org.example.ishtirak.common.subscriber.SubscriberResponse;
import org.example.ishtirak.common.subscriber.SubscriberStatus;
import org.example.ishtirak.server.exception.BadRequestException;
import org.example.ishtirak.server.exception.ConflictException;
import org.example.ishtirak.server.exception.ResourceNotFoundException;
import org.example.ishtirak.server.subscription.SubscriptionMapper;
import org.example.ishtirak.server.zone.Zone;
import org.example.ishtirak.server.invoice.InvoiceRepository;
import org.example.ishtirak.server.subscription.SubscriptionRepository;
import org.example.ishtirak.server.zone.ZoneRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Business rules for subscribers: unique phone, filtered paging, and closing.
 * Called by SubscriberController. A subscriber's balance is computed from invoices and payments, never stored.
 */
@Service
public class SubscriberService {
    private final SubscriberRepository repository;
    private final ZoneRepository zoneRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final InvoiceRepository invoiceRepository;
    private final SubscriberMapper mapper;
    private final SubscriptionMapper subscriptionMapper;

    /**
     * Creates the service.
     *
     * @param repository             access to the subscriber table
     * @param zoneRepository         used to load and check zones
     * @param subscriptionRepository used to list and check the subscriptions of a subscriber
     * @param invoiceRepository      used to compute balances
     * @param mapper                 converts between Subscriber entities and DTOs
     * @param subscriptionMapper     converts Subscription entities to DTOs
     */
    public SubscriberService(SubscriberRepository repository, ZoneRepository zoneRepository,
                             SubscriptionRepository subscriptionRepository, InvoiceRepository invoiceRepository,
                             SubscriberMapper mapper, SubscriptionMapper subscriptionMapper) {
        this.repository = repository;
        this.zoneRepository = zoneRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.invoiceRepository = invoiceRepository;
        this.mapper = mapper;
        this.subscriptionMapper = subscriptionMapper;
    }

    /**
     * One page of subscribers filtered by zone, status (ACTIVE/CLOSED) and a name or phone search,
     * sorted by name, each with its balance.
     *
     * @param zoneId only subscribers of this zone; null for all zones
     * @param status ACTIVE or CLOSED (case-insensitive); null or blank for both
     * @param search text looked for in the name or the phone; null or blank for no search
     * @param page   zero-based page number
     * @param size   number of subscribers per page, 1 to 500
     * @return the requested page with the total number of subscribers and pages
     * @throws BadRequestException       400 VALIDATION_ERROR if status is not ACTIVE or CLOSED, page is
     *                                   negative or size is not between 1 and 500
     * @throws ResourceNotFoundException 404 NOT_FOUND if zoneId is given and no zone has this id
     */
    @Transactional(readOnly = true)
    public PageResponse<SubscriberResponse> findAll(Integer zoneId, String status, String search, int page, int size) {
        SubscriberStatus statusFilter = parseStatus(status);
        if (zoneId != null && !zoneRepository.existsById(zoneId)) {
            throw new ResourceNotFoundException("Zone not found: " + zoneId);
        }
        if (page < 0) {
            throw new BadRequestException("page", "must be 0 or more");
        }
        if (size < 1 || size > 500) {
            throw new BadRequestException("size", "must be between 1 and 500");
        }

        Specification<Subscriber> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (zoneId != null) {
                predicates.add(cb.equal(root.get("zone").get("id"), zoneId));
            }
            if (statusFilter != null) {
                predicates.add(cb.equal(root.get("status"), statusFilter));
            }
            if (search != null && !search.isBlank()) {
                String like = "%" + search.trim().toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("fullName")), like),
                        cb.like(root.get("phone"), like)));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Page<Subscriber> result = repository.findAll(spec, PageRequest.of(page, size, Sort.by("fullName", "id")));
        Map<Integer, BigDecimal> balances = balancesOf(result.getContent().stream().map(Subscriber::getId).toList());
        List<SubscriberResponse> content = result.getContent().stream()
                .map(s -> mapper.toResponse(s, balances.getOrDefault(s.getId(), BigDecimal.ZERO)))
                .toList();
        return new PageResponse<>(content, result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages());
    }

    /**
     * A subscriber with its balance and all its subscriptions, oldest first.
     *
     * @param id id of the subscriber
     * @return the subscriber, its balance and its subscriptions
     * @throws ResourceNotFoundException 404 NOT_FOUND if no subscriber has this id
     */
    @Transactional(readOnly = true)
    public SubscriberDetailResponse findById(Integer id) {
        Subscriber subscriber = findEntity(id);
        return new SubscriberDetailResponse(
                mapper.toResponse(subscriber, balanceOf(id)),
                subscriptionRepository.findBySubscriberIdOrderByStartDateAsc(id).stream()
                        .map(subscriptionMapper::toResponse)
                        .toList());
    }

    /**
     * Creates an ACTIVE subscriber; the phone must not be used by another subscriber.
     *
     * @param request name, phone, address and zone of the new subscriber
     * @return the created subscriber, with a balance of 0
     * @throws ResourceNotFoundException 404 NOT_FOUND if no zone has the requested id
     * @throws ConflictException         409 DUPLICATE_PHONE if another subscriber uses this phone
     */
    @Transactional
    public SubscriberResponse create(SubscriberRequest request) {
        Zone zone = findZone(request.zoneId());
        if (repository.existsByPhone(request.phone().trim())) {
            throw new ConflictException("DUPLICATE_PHONE", "Another subscriber already uses phone " + request.phone().trim());
        }
        Subscriber subscriber = repository.save(mapper.toEntity(request, zone));
        return mapper.toResponse(subscriber, BigDecimal.ZERO);
    }

    /**
     * Updates name, phone, address and zone.
     *
     * @param id      id of the subscriber to update
     * @param request new name, phone, address and zone
     * @return the updated subscriber with its balance
     * @throws ResourceNotFoundException 404 NOT_FOUND if no subscriber has this id or no zone has the
     *                                   requested id
     * @throws ConflictException         409 DUPLICATE_PHONE if another subscriber uses this phone
     */
    @Transactional
    public SubscriberResponse update(Integer id, SubscriberRequest request) {
        Subscriber subscriber = findEntity(id);
        Zone zone = findZone(request.zoneId());
        if (repository.existsByPhoneAndIdNot(request.phone().trim(), id)) {
            throw new ConflictException("DUPLICATE_PHONE", "Another subscriber already uses phone " + request.phone().trim());
        }
        mapper.updateEntity(subscriber, request, zone);
        return mapper.toResponse(repository.save(subscriber), balanceOf(id));
    }

    /**
     * Closes a subscriber. It is never deleted, so its history stays. Allowed only when no subscription
     * is still active and nothing is owed.
     *
     * @param id id of the subscriber to close
     * @return the subscriber, now CLOSED, with its balance
     * @throws ResourceNotFoundException 404 NOT_FOUND if no subscriber has this id
     * @throws ConflictException         409 HAS_OPEN_ITEMS if a subscription is still active or the
     *                                   subscriber still owes money
     */
    @Transactional
    public SubscriberResponse close(Integer id) {
        Subscriber subscriber = findEntity(id);
        if (subscriptionRepository.existsActiveForSubscriber(id, LocalDate.now())) {
            throw new ConflictException("HAS_OPEN_ITEMS", "End the subscriber's active subscription first");
        }
        BigDecimal balance = balanceOf(id);
        if (balance.signum() > 0) {
            throw new ConflictException("HAS_OPEN_ITEMS", "The subscriber still owes LBP " + balance.toPlainString());
        }
        subscriber.setStatus(SubscriberStatus.CLOSED);
        return mapper.toResponse(repository.save(subscriber), balance);
    }

    /**
     * Helpers
     */
    /**
     * Loads the entity or throws 404 NOT_FOUND.
     *
     * @param id id of the subscriber
     * @return the subscriber entity
     * @throws ResourceNotFoundException 404 NOT_FOUND if no subscriber has this id
     */
    public Subscriber findEntity(Integer id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Subscriber not found: " + id));
    }

    /**
     * What the subscriber still owes in LBP: sum of (amount_due - paid) over non-voided invoices.
     *
     * @param subscriberId id of the subscriber
     * @return the balance; 0 if the subscriber has no invoice or does not exist
     */
    public BigDecimal balanceOf(Integer subscriberId) {
        return balancesOf(List.of(subscriberId)).getOrDefault(subscriberId, BigDecimal.ZERO);
    }

    /**
     * Computes the balances of several subscribers with one query.
     *
     * @param ids ids of the subscribers; may be empty
     * @return balance in LBP by subscriber id; a subscriber without invoices has no entry
     */
    private Map<Integer, BigDecimal> balancesOf(List<Integer> ids) {
        Map<Integer, BigDecimal> balances = new HashMap<>();
        if (ids.isEmpty()) {
            return balances;
        }
        for (Object[] row : invoiceRepository.balancesForSubscribers(ids)) {
            balances.put(((Number) row[0]).intValue(), (BigDecimal) row[1]);
        }
        return balances;
    }

    /**
     * Loads a zone or throws 404 NOT_FOUND.
     *
     * @param zoneId id of the zone
     * @return the zone entity
     * @throws ResourceNotFoundException 404 NOT_FOUND if no zone has this id
     */
    private Zone findZone(Integer zoneId) {
        return zoneRepository.findById(zoneId)
                .orElseThrow(() -> new ResourceNotFoundException("Zone not found: " + zoneId));
    }

    /**
     * Reads the optional status filter, ignoring case and surrounding spaces.
     *
     * @param status ACTIVE or CLOSED; may be null or blank
     * @return the status, or null if no filter was given
     * @throws BadRequestException 400 VALIDATION_ERROR if the text is neither ACTIVE nor CLOSED
     */
    private SubscriberStatus parseStatus(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        try {
            return SubscriberStatus.valueOf(status.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("status", "must be ACTIVE or CLOSED");
        }
    }
}
