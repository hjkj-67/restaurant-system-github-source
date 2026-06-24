package com.example.demo.restaurant.model;

import java.math.BigDecimal;

public record CreateMemberRechargeRequest(
        long memberId,
        BigDecimal amount,
        String note
) {
}
