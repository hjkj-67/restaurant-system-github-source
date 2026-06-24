package com.example.demo.config;

import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

@Configuration
public class DishImageWebConfig {

    @Value("${restaurant.dish-images-dir:./data/dishes}")
    private String dishImagesDir;

    @PostConstruct
    void ensureDishImagesDir() throws IOException {
        Files.createDirectories(Paths.get(dishImagesDir));
    }
}
