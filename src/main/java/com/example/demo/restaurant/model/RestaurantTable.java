package com.example.demo.restaurant.model;

import java.time.LocalDateTime;
import java.util.List;

public record RestaurantTable(
        long id,
        String name,
        int seats,
        String status,
        String area,
        int guestCount,
        LocalDateTime openedAt,
        Long diningMinutes,
        List<OrderLine> currentItems
) {
}
