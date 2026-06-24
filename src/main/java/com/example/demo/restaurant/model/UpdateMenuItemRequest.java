package com.example.demo.restaurant.model;

import java.math.BigDecimal;

public record UpdateMenuItemRequest(
        String name,
        String cuisine,
        String category,
        BigDecimal price
) {
}
