package com.example.demo.restaurant.model;

import java.util.List;

public record RestaurantDashboard(
        List<RestaurantTable> tables,
        List<MenuItem> menu,
        DiningOrder currentOrder
) {
}
