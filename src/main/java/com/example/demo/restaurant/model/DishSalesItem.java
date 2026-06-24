package com.example.demo.restaurant.model;

import java.math.BigDecimal;

public record DishSalesItem(
        long menuItemId,
        String itemName,
        int quantity,
        BigDecimal amount
) {
}
