package com.example.agent.payments.domain;

import java.math.BigDecimal;
import java.time.Instant;

public record RefundResult(
        String refundId,
        String orderId,
        BigDecimal amount,
        String status,
        Instant createdAt
) {
}
