package com.example.demo.restaurant.model;

import java.math.BigDecimal;

public record CreatePaymentRequest(
        long tableId,
        BigDecimal amount,
        String method,
        String memberPhone,
        Boolean usePoints
) {
}
