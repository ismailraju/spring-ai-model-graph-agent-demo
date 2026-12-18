package com.example.agent.payments.domain;

import java.math.BigDecimal;

public record Order(
        String orderId,
        String customerId,
        BigDecimal amount,
        String currency,
        PaymentStatus paymentStatus
) {
}
