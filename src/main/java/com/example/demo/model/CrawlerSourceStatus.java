package com.example.demo.model;

public record CrawlerSourceStatus(
        String source,
        boolean success,
        int candidates,
        int matched,
        String message
) {
}
