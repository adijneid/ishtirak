package org.example.ishtirak.server.repository;

import org.example.ishtirak.server.model.Payment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/** Spring Data repository for Payment. Totals are summed in the database, never stored. */
public interface PaymentRepository extends JpaRepository<Payment, Integer> {
    boolean existsByInvoiceId(Integer invoiceId);

    /** Total paid on one invoice, 0 when there is no payment. */
    @Query("select coalesce(sum(p.amount), 0) from Payment p where p.invoice.id = :invoiceId")
    BigDecimal sumByInvoiceId(@Param("invoiceId") Integer invoiceId);

    /** Rows: [invoice_id, total_paid]. */
    @Query("select p.invoice.id, sum(p.amount) from Payment p where p.invoice.id in :ids group by p.invoice.id")
    List<Object[]> sumsByInvoiceIds(@Param("ids") Collection<Integer> ids);

    /** Payments of an invoice, oldest first, with the receiving user loaded. */
    @Query("select p from Payment p join fetch p.receivedBy where p.invoice.id = :invoiceId order by p.paidAt, p.id")
    List<Payment> findByInvoiceIdWithUser(@Param("invoiceId") Integer invoiceId);

    /**
     * Daily cash-up: payments received between start (inclusive) and end (exclusive), per user.
     * Rows: [user_id, full_name, cash, transfer, count, first_receipt, last_receipt], ordered by name.
     * Receipt numbers sort correctly as text within a month (RCyyyyMM-nnnnnn), and a day is inside one month.
     */
    @Query(value = """
            SELECT u.user_id, u.full_name,
                   COALESCE(SUM(CASE WHEN p.method = 'CASH' THEN p.amount END), 0),
                   COALESCE(SUM(CASE WHEN p.method = 'TRANSFER' THEN p.amount END), 0),
                   COUNT(*), MIN(p.receipt_no), MAX(p.receipt_no)
            FROM payment p
            JOIN app_user u ON u.user_id = p.received_by
            WHERE p.paid_at >= :start AND p.paid_at < :end
            GROUP BY u.user_id, u.full_name
            ORDER BY u.full_name
            """, nativeQuery = true)
    List<Object[]> cashupByCollector(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    /** Next value of the receipt_no_seq sequence, used to build the receipt number. */
    @Query(value = "SELECT nextval('receipt_no_seq')", nativeQuery = true)
    long nextReceiptNumber();
}
