package org.example.ishtirak.server.payment;

import org.example.ishtirak.server.event.DomainEventType;
import org.example.ishtirak.server.event.DomainEvents;
import org.example.ishtirak.common.payment.PaymentHistoryItem;
import org.example.ishtirak.common.payment.PaymentRequest;
import org.example.ishtirak.common.payment.PaymentResponse;
import org.example.ishtirak.common.payment.PaymentMethod;
import org.example.ishtirak.server.exception.ConflictException;
import org.example.ishtirak.server.exception.ResourceNotFoundException;
import org.example.ishtirak.server.invoice.Invoice;
import org.example.ishtirak.server.user.AppUserRepository;
import org.example.ishtirak.server.invoice.InvoiceRepository;
import org.example.ishtirak.server.security.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/**
 * Records payments on invoices and lists the payments of an invoice (called by PaymentController and
 * PaymentGrpcService). Payments are never edited or deleted; the balance of an invoice is always
 * amount_due minus the sum of its payments.
 */
@Service
public class PaymentService {
    private static final DateTimeFormatter RECEIPT_MONTH = DateTimeFormatter.ofPattern("yyyyMM");

    private final PaymentRepository repository;
    private final InvoiceRepository invoiceRepository;
    private final AppUserRepository userRepository;
    private final PaymentMapper mapper;
    private final DomainEvents events;

    /**
     * Creates the service with its collaborators.
     *
     * @param repository        repository of the payments
     * @param invoiceRepository repository of the invoices, used to lock the invoice that is paid
     * @param userRepository    repository of the users, used to reference the receiving user
     * @param mapper            converts payments into response DTOs
     * @param events            announces the recorded payment as a domain event
     */
    public PaymentService(PaymentRepository repository, InvoiceRepository invoiceRepository,
                          AppUserRepository userRepository, PaymentMapper mapper, DomainEvents events) {
        this.repository = repository;
        this.invoiceRepository = invoiceRepository;
        this.userRepository = userRepository;
        this.mapper = mapper;
        this.events = events;
    }

    /**
     * Records a full or partial payment received by the current user and returns the receipt number and
     * the new balance. The invoice row is locked first, so two payments at the same time cannot together
     * exceed the balance. The receipt number RCyyyyMM-nnnnnn comes from a database sequence.
     *
     * @param invoiceId id of the invoice that is paid
     * @param request   the amount in whole LBP and the method (CASH or TRANSFER), already validated
     * @return the id and receipt number of the payment and the new balance of the invoice
     * @throws ResourceNotFoundException 404 NOT_FOUND if the invoice does not exist
     * @throws ConflictException 409 INVOICE_VOID if the invoice is void, 409 OVERPAYMENT if the amount is
     *         above the balance
     * @throws org.example.ishtirak.server.exception.UnauthorizedException 401 UNAUTHORIZED if the call is
     *         not authenticated
     * @throws IllegalArgumentException if the method is not CASH or TRANSFER (not expected: the request
     *         is validated by the controller)
     */
    @Transactional
    public PaymentResponse recordPayment(Integer invoiceId, PaymentRequest request) {
        // SELECT ... FOR UPDATE: a second payment on the same invoice waits, then sees the new balance
        Invoice invoice = invoiceRepository.findForUpdateById(invoiceId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found: " + invoiceId));
        if (invoice.isVoided()) {
            throw new ConflictException("INVOICE_VOID", "The invoice is void");
        }
        BigDecimal balance = invoice.getAmountDue().subtract(repository.sumByInvoiceId(invoiceId));
        if (request.amount().compareTo(balance) > 0) {
            throw new ConflictException("OVERPAYMENT",
                    "The amount is more than the balance (LBP " + balance.toPlainString() + ")");
        }

        LocalDateTime now = LocalDateTime.now();
        Payment payment = new Payment();
        payment.setInvoice(invoice);
        payment.setAmount(request.amount());
        payment.setMethod(PaymentMethod.valueOf(request.method()));
        payment.setPaidAt(now);
        payment.setReceivedBy(userRepository.getReferenceById(CurrentUser.get().id()));
        payment.setReceiptNo(String.format("RC%s-%06d", now.format(RECEIPT_MONTH), repository.nextReceiptNumber()));
        Payment saved = repository.save(payment);
        BigDecimal newBalance = balance.subtract(request.amount());

        // published to Kafka only after this transaction has committed
        events.publish(DomainEventType.PAYMENT_RECORDED, Map.of(
                "paymentId", saved.getId(),
                "invoiceId", invoiceId,
                "receiptNo", saved.getReceiptNo(),
                "amount", saved.getAmount(),
                "method", saved.getMethod().name(),
                "newBalance", newBalance));
        return mapper.toResponse(saved, newBalance);
    }

    /**
     * Payment history of one invoice, oldest first, with the name of the user who received each payment.
     *
     * @param invoiceId id of the invoice
     * @return the payments of the invoice; empty if nothing was paid yet
     * @throws ResourceNotFoundException 404 NOT_FOUND if the invoice does not exist
     */
    @Transactional(readOnly = true)
    public List<PaymentHistoryItem> findPayments(Integer invoiceId) {
        if (!invoiceRepository.existsById(invoiceId)) {
            throw new ResourceNotFoundException("Invoice not found: " + invoiceId);
        }
        return repository.findByInvoiceIdWithUser(invoiceId).stream()
                .map(mapper::toHistoryItem)
                .toList();
    }
}
