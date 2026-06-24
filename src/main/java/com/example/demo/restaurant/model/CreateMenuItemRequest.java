package com.example.demo.restaurant.model;

import java.math.BigDecimal;

public record CreateMenuItemRequest(
        String name,
        String cuisine,
        String category,
        BigDecimal price
) {
}
