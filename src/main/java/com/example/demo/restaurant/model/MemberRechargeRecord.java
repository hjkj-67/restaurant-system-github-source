package com.example.demo.restaurant.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record MemberRechargeRecord(
        long id,
        long memberId,
        BigDecimal amount,
        String note,
        LocalDateTime createdAt
) {
}
