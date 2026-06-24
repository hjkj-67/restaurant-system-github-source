package com.example.demo.model;

import java.time.OffsetDateTime;

public record HealthResponse(
        String status,
        OffsetDateTime serverTime,
        String service
) {
}
