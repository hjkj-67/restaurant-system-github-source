package com.example.demo.service;

import com.example.demo.model.WeatherResponse;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.OffsetDateTime;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Service
public class WeatherService {

    private static final String WEATHER_URL = "https://api.open-meteo.com/v1/forecast"
            + "?latitude=38.4167&longitude=112.7333"
            + "&current=temperature_2m,relative_humidity_2m,apparent_temperature,precipitation,weather_code,wind_speed_10m,wind_direction_10m"
            + "&timezone=Asia%2FShanghai";

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(8))
            .build();
    private final ObjectMapper objectMapper;

    public WeatherService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public WeatherResponse fetchXinzhouWeather() throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(WEATHER_URL))
                .timeout(Duration.ofSeconds(12))
                .header("Accept", "application/json")
                .header("User-Agent", "XinzhouLocalDashboard/1.0")
                .GET()
                .build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() >= 400) {
            throw new IOException("Weather provider returned HTTP " + response.statusCode());
        }

        JsonNode current = objectMapper.readTree(response.body()).path("current");
        int weatherCode = current.path("weather_code").asInt();
        return new WeatherResponse(
                "\u5C71\u897F\u7701\u5FFB\u5DDE\u5E02",
                OffsetDateTime.now(),
                current.path("time").asText(),
                current.path("temperature_2m").asDouble(),
                current.path("apparent_temperature").asDouble(),
                current.path("relative_humidity_2m").asInt(),
                current.path("precipitation").asDouble(),
                weatherCode,
                weatherText(weatherCode),
                current.path("wind_speed_10m").asDouble(),
                current.path("wind_direction_10m").asInt(),
                "Open-Meteo"
        );
    }

    private String weatherText(int code) {
        return switch (code) {
            case 0 -> "\u6674";
            case 1, 2 -> "\u5C11\u4E91";
            case 3 -> "\u9634";
            case 45, 48 -> "\u96FE";
            case 51, 53, 55 -> "\u6BDB\u6BDB\u96E8";
            case 56, 57 -> "\u51BB\u6BDB\u6BDB\u96E8";
            case 61, 63, 65 -> "\u96E8";
            case 66, 67 -> "\u51BB\u96E8";
            case 71, 73, 75 -> "\u96EA";
            case 77 -> "\u96EA\u7C92";
            case 80, 81, 82 -> "\u9635\u96E8";
            case 85, 86 -> "\u9635\u96EA";
            case 95 -> "\u96F7\u66B4";
            case 96, 99 -> "\u96F7\u66B4\u4F34\u51B0\u96F9";
            default -> "\u672A\u77E5";
        };
    }
}
