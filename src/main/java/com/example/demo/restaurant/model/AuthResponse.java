package com.example.demo.restaurant.model;

public record AuthResponse(
        long id,
        String username,
        String displayName,
        String role,
        String message
) {
}
