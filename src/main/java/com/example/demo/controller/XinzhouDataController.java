package com.example.demo.controller;

import com.example.demo.model.ActivityResponse;
import com.example.demo.model.HealthResponse;
import com.example.demo.model.WeatherResponse;
import com.example.demo.service.ActivityCrawlerService;
import com.example.demo.service.WeatherService;
import java.io.IOException;
import java.time.OffsetDateTime;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class XinzhouDataController {

    private final WeatherService weatherService;
    private final ActivityCrawlerService activityCrawlerService;

    public XinzhouDataController(WeatherService weatherService, ActivityCrawlerService activityCrawlerService) {
        this.weatherService = weatherService;
        this.activityCrawlerService = activityCrawlerService;
    }

    @GetMapping("/api/health")
    public HealthResponse health() {
        return new HealthResponse("UP", OffsetDateTime.now(), "xinzhou-local-dashboard");
    }

    @GetMapping("/api/weather/xinzhou")
    public WeatherResponse xinzhouWeather() throws IOException, InterruptedException {
        return weatherService.fetchXinzhouWeather();
    }

    @GetMapping("/api/activities/xinzhou-ancient-city")
    public ActivityResponse xinzhouAncientCityActivities(
            @RequestParam(defaultValue = "false") boolean refresh
    ) {
        return activityCrawlerService.fetchActivities(refresh);
    }
}
