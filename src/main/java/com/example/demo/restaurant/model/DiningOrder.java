package com.example.demo.restaurant.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record DiningOrder(
        Long id,
        long tableId,
        String status,
        LocalDateTime openedAt,
        List<OrderLine> items,
        BigDecimal totalAmount
) {
}
