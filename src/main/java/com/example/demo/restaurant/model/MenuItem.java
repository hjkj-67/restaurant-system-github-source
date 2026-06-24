package com.example.demo.restaurant.model;

import java.math.BigDecimal;

public record MenuItem(
        long id,
        String name,
        String cuisine,
        String category,
        BigDecimal price,
        String imageUrl,
        boolean available
) {
}
