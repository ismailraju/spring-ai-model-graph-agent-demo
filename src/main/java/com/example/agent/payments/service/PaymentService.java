package com.example.agent.payments.service;

import com.example.agent.payments.domain.Order;
import com.example.agent.payments.domain.PaymentStatus;
import com.example.agent.payments.domain.RefundResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.UUID;

@Service
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

    public boolean isRefundEligible(Order order) {
        return order.paymentStatus() == PaymentStatus.PAID;
    }

    public RefundResult executeRefund(Order order, String reason) {
        // Demo stub: in a real system this would call a payment gateway.
        RefundResult result = new RefundResult(
                "RFD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(),
                order.orderId(),
                order.amount(),
                "REFUND_ISSUED",
                Instant.now()
        );
        log.info("Refund executed refundId={} orderId={} amount={} reason={}", result.refundId(), order.orderId(), order.amount(), reason);
        return result;
    }
}
