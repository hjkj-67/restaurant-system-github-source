package com.example.demo.model;

import java.time.OffsetDateTime;
import java.util.List;

public record ActivityResponse(
        String scenicName,
        OffsetDateTime fetchedAt,
        List<String> sources,
        List<ActivityItem> items,
        List<CrawlerSourceStatus> sourceStatuses,
        String message
) {
}
