package org.example.ishtirak.server.invoice;

import org.example.ishtirak.server.event.DomainEventType;
import org.example.ishtirak.server.event.DomainEvents;
import org.example.ishtirak.common.invoice.InvoiceResponse;
import org.example.ishtirak.common.invoice.VoidInvoiceRequest;
import org.example.ishtirak.common.invoice.InvoiceStatus;
import org.example.ishtirak.server.exception.BadRequestException;
import org.example.ishtirak.server.exception.ConflictException;
import org.example.ishtirak.server.exception.ResourceNotFoundException;
import org.example.ishtirak.server.payment.PaymentRepository;
import org.example.ishtirak.server.subscriber.SubscriberRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Lists and voids invoices (called by InvoiceController). Paid amount, balance and status are
 * computed from payments, never stored.
 */
@Service
public class InvoiceService {
    private final InvoiceRepository repository;
    private final PaymentRepository paymentRepository;
    private final SubscriberRepository subscriberRepository;
    private final InvoiceMapper mapper;
    private final DomainEvents events;

    /**
     * Creates the service with its collaborators.
     *
     * @param repository           repository of the invoices
     * @param paymentRepository    repository of the payments, used for the paid totals
     * @param subscriberRepository repository of the subscribers, used to check the subscriber filter
     * @param mapper               converts invoices into response DTOs
     * @param events               announces a voided invoice as a domain event
     */
    public InvoiceService(InvoiceRepository repository, PaymentRepository paymentRepository,
                          SubscriberRepository subscriberRepository, InvoiceMapper mapper,
                          DomainEvents events) {
        this.repository = repository;
        this.paymentRepository = paymentRepository;
        this.subscriberRepository = subscriberRepository;
        this.mapper = mapper;
        this.events = events;
    }

    /**
     * Invoices filtered by month, subscriber and status (UNPAID, PARTIAL, PAID, VOID); all filters optional.
     *
     * @param month        only the invoices of this month; null for every month
     * @param subscriberId only the invoices of this subscriber; null for every subscriber
     * @param status       only the invoices with this status, in any letter case; null or blank for every status
     * @return the matching invoices with their paid amount, balance and status
     * @throws BadRequestException 400 VALIDATION_ERROR if the status is not UNPAID, PARTIAL, PAID or VOID
     * @throws ResourceNotFoundException 404 NOT_FOUND if the subscriber does not exist
     */
    @Transactional(readOnly = true)
    public List<InvoiceResponse> findAll(YearMonth month, Integer subscriberId, String status) {
        InvoiceStatus statusFilter = parseStatus(status);
        List<Invoice> invoices;
        if (subscriberId != null) {
            if (!subscriberRepository.existsById(subscriberId)) {
                throw new ResourceNotFoundException("Subscriber not found: " + subscriberId);
            }
            invoices = repository.findDetailedBySubscriber(subscriberId);
        } else if (month != null) {
            invoices = repository.findDetailedByMonth(month.atDay(1));
        } else {
            invoices = repository.findAllDetailed();
        }
        Map<Integer, BigDecimal> paid = paidByInvoice(invoices);
        return invoices.stream()
                .filter(i -> month == null || YearMonth.from(i.getReading().getBillingMonth()).equals(month))
                .map(i -> mapper.toResponse(i, paid.getOrDefault(i.getId(), BigDecimal.ZERO)))
                .filter(r -> statusFilter == null || r.status() == statusFilter)
                .toList();
    }

    /**
     * Voids an invoice with a reason; it stays in the database but no longer counts. Only an invoice
     * without payments can be voided; its reading can then be corrected and billed again.
     *
     * @param id      id of the invoice to void
     * @param request the reason of the voiding
     * @return the invoice, now VOID
     * @throws ResourceNotFoundException 404 NOT_FOUND if the invoice does not exist
     * @throws ConflictException 409 INVOICE_VOID if the invoice is already void, 409 INVOICE_HAS_PAYMENTS
     *         if a payment was recorded on it
     */
    @Transactional
    public InvoiceResponse voidInvoice(Integer id, VoidInvoiceRequest request) {
        Invoice invoice = repository.findForUpdateById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found: " + id));
        if (invoice.isVoided()) {
            throw new ConflictException("INVOICE_VOID", "The invoice is already void");
        }
        if (paymentRepository.existsByInvoiceId(id)) {
            throw new ConflictException("INVOICE_HAS_PAYMENTS", "The invoice has payments and cannot be voided");
        }
        invoice.setVoided(true);
        invoice.setVoidReason(request.reason().trim());
        repository.saveAndFlush(invoice);

        // published to Kafka only after this transaction has committed
        events.publish(DomainEventType.INVOICE_VOIDED, Map.of(
                "invoiceId", id,
                "amountDue", invoice.getAmountDue(),
                "reason", invoice.getVoidReason()));
        return toResponse(id);
    }

    /**
     * Helpers
     */
    /**
     * One invoice as a response DTO with its paid total.
     *
     * @param id id of the invoice
     * @return the invoice with its paid amount, balance and status
     * @throws ResourceNotFoundException 404 NOT_FOUND if the invoice does not exist
     */
    public InvoiceResponse toResponse(Integer id) {
        Invoice invoice = repository.findDetailedById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found: " + id));
        return mapper.toResponse(invoice, paymentRepository.sumByInvoiceId(id));
    }

    /**
     * Total paid on each of the given invoices, read with one query.
     *
     * @param invoices the invoices to look up, may be empty
     * @return map from invoice id to total paid in LBP; an invoice without payments has no entry
     */
    private Map<Integer, BigDecimal> paidByInvoice(List<Invoice> invoices) {
        Map<Integer, BigDecimal> paid = new HashMap<>();
        if (invoices.isEmpty()) {
            return paid;
        }
        for (Object[] row : paymentRepository.sumsByInvoiceIds(invoices.stream().map(Invoice::getId).toList())) {
            paid.put((Integer) row[0], (BigDecimal) row[1]);
        }
        return paid;
    }

    /**
     * Parses the status filter of the invoice list.
     *
     * @param status the status as text, in any letter case; may be null or blank
     * @return the status, or null when no filter was given
     * @throws BadRequestException 400 VALIDATION_ERROR if the text is not UNPAID, PARTIAL, PAID or VOID
     */
    private InvoiceStatus parseStatus(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        try {
            return InvoiceStatus.valueOf(status.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("status", "must be UNPAID, PARTIAL, PAID or VOID");
        }
    }
}
