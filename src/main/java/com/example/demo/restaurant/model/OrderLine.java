package com.example.demo.restaurant.model;

import java.math.BigDecimal;

public record OrderLine(
        long id,
        long menuItemId,
        String itemName,
        BigDecimal price,
        int quantity,
        BigDecimal subtotal
) {
}
