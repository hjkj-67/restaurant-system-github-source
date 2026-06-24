package com.example.demo.restaurant.model;

import java.time.LocalDateTime;

public record MemberPointsLog(
        long id,
        long memberId,
        String type,
        int points,
        int pointsAfter,
        String note,
        LocalDateTime createdAt
) {
}
