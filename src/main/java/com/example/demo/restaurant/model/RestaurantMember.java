package com.example.demo.restaurant.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record RestaurantMember(
        long id,
        String name,
        String phone,
        String level,
        BigDecimal balance,
        int points,
        LocalDateTime createdAt
) {
}
