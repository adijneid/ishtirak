package org.example.ishtirak.server.payment;

import org.example.ishtirak.common.payment.PaymentHistoryItem;
import org.example.ishtirak.common.payment.PaymentResponse;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * Converts the Payment entity into the payment DTOs of the common module. Used by PaymentService.
 */
@Component
public class PaymentMapper {
    /**
     * Builds the answer to a recorded payment.
     *
     * @param payment    the saved payment
     * @param newBalance balance of the invoice after this payment, in LBP
     * @return the id and receipt number of the payment and the new balance
     */
    public PaymentResponse toResponse(Payment payment, BigDecimal newBalance) {
        return new PaymentResponse(payment.getId(), payment.getReceiptNo(), newBalance);
    }

    /**
     * Builds one line of the payment history of an invoice.
     *
     * @param payment the payment, with the user who received it already loaded
     * @return the payment with its receipt number, amount, method, date and the name of the receiving user
     */
    public PaymentHistoryItem toHistoryItem(Payment payment) {
        return new PaymentHistoryItem(payment.getId(), payment.getInvoice().getId(), payment.getReceiptNo(),
                payment.getAmount(), payment.getMethod(), payment.getPaidAt(),
                payment.getReceivedBy().getFullName());
    }
}
