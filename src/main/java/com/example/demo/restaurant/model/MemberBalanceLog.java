package com.example.demo.restaurant.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record MemberBalanceLog(
        long id,
        long memberId,
        String type,
        BigDecimal amount,
        BigDecimal balanceAfter,
        String note,
        LocalDateTime createdAt
) {
}
