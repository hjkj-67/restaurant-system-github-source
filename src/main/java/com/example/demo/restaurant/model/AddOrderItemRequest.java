package com.example.demo.restaurant.model;

public record AddOrderItemRequest(
        long tableId,
        long menuItemId,
        int quantity
) {
}
