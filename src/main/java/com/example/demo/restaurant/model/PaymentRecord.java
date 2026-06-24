package com.example.demo.restaurant.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PaymentRecord(
        long id,
        long orderId,
        long tableId,
        String tableName,
        BigDecimal amount,
        String method,
        LocalDateTime paidAt
) {
}
