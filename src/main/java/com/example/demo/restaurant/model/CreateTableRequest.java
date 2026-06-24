package com.example.demo.restaurant.model;

public record CreateTableRequest(
        String name,
        int seats
) {
}
