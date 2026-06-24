package com.example.demo.model;

import java.time.OffsetDateTime;

public record WeatherResponse(
        String location,
        OffsetDateTime fetchedAt,
        String observedAt,
        double temperature,
        double apparentTemperature,
        int humidity,
        double precipitation,
        int weatherCode,
        String weatherText,
        double windSpeed,
        int windDirection,
        String source
) {
}
