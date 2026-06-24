package com.example.demo.restaurant.model;

import java.math.BigDecimal;

public record RevenuePoint(
        String label,
        BigDecimal revenue,
        int orderCount
) {
}
