package com.example.agent.payments.service;

import com.example.agent.payments.domain.Order;
import com.example.agent.payments.domain.PaymentStatus;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;

@Service
public class OrderService {

    private final Map<String, Order> orders = Map.of(
            "ORD-1001", new Order("ORD-1001", "C-42", new BigDecimal("49.99"), "USD", PaymentStatus.PAID),
            "ORD-1002", new Order("ORD-1002", "C-77", new BigDecimal("19.00"), "USD", PaymentStatus.REFUNDED),
            "ORD-1003", new Order("ORD-1003", "C-15", new BigDecimal("120.00"), "USD", PaymentStatus.PENDING)
    );

    public Optional<Order> findById(String orderId) {
        if (orderId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(orders.get(orderId.trim().toUpperCase()));
    }
}
