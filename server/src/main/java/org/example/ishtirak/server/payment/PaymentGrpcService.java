package org.example.ishtirak.server.payment;

import io.grpc.stub.StreamObserver;
import org.example.ishtirak.common.payment.PaymentHistoryItem;
import org.example.ishtirak.grpc.payment.ListPaymentsReply;
import org.example.ishtirak.grpc.payment.ListPaymentsRequest;
import org.example.ishtirak.grpc.payment.PaymentItem;
import org.example.ishtirak.grpc.payment.PaymentServiceGrpc;
import org.springframework.grpc.server.service.GrpcService;

/**
 * gRPC endpoint for the payment history of an invoice (payment.proto). It calls the same
 * PaymentService as GET /api/invoices/{id}/payments (PaymentController) and is open to every
 * logged-in user.
 */
@GrpcService
public class PaymentGrpcService extends PaymentServiceGrpc.PaymentServiceImplBase {
    private final PaymentService paymentService;

    /**
     * Creates the gRPC service with the service it delegates to.
     *
     * @param paymentService gives the payment history of an invoice
     */
    public PaymentGrpcService(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    /**
     * Unary ListPayments: the payments recorded on one invoice, oldest first.
     * The exception below is turned into a gRPC status by GrpcErrors.
     *
     * @param request          the id of the invoice
     * @param responseObserver receives the single reply with the payments
     * @throws org.example.ishtirak.server.exception.ResourceNotFoundException 404 NOT_FOUND (gRPC
     *         NOT_FOUND) if the invoice does not exist
     */
    @Override
    public void listPayments(ListPaymentsRequest request, StreamObserver<ListPaymentsReply> responseObserver) {
        ListPaymentsReply.Builder reply = ListPaymentsReply.newBuilder();
        for (PaymentHistoryItem payment : paymentService.findPayments(request.getInvoiceId())) {
            reply.addPayments(PaymentItem.newBuilder()
                    .setPaymentId(payment.paymentId())
                    .setInvoiceId(payment.invoiceId())
                    .setReceiptNo(payment.receiptNo())
                    .setAmount(payment.amount().toPlainString())
                    .setMethod(payment.method().name())
                    .setPaidAt(payment.paidAt().toString())
                    .setReceivedBy(payment.receivedBy()));
        }
        responseObserver.onNext(reply.build());
        responseObserver.onCompleted();
    }
}
