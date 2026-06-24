package com.example.demo.model;

import java.util.List;

public record ActivityItem(
        String title,
        String summary,
        String url,
        String source,
        String publishedAt,
        List<String> matchedKeywords
) {
}
