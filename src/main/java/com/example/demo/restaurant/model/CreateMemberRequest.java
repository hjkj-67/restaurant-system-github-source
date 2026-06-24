package com.example.demo.restaurant.model;

import java.math.BigDecimal;

public record CreateMemberRequest(
        String name,
        String phone,
        String level,
        BigDecimal balance
) {
}
