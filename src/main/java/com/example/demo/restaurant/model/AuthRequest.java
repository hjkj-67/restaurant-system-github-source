package com.example.demo.restaurant.model;

public record AuthRequest(
        String username,
        String password,
        String displayName,
        String role
) {
}
