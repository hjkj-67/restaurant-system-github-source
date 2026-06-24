package com.example.demo.restaurant;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class DishImageController {

    @Value("${restaurant.dish-images-dir:./data/dishes}")
    private String dishImagesDir;

    @GetMapping("/api/restaurant/dish-image/{itemId}")
    public ResponseEntity<Resource> dishImageById(@PathVariable String itemId) throws IOException {
        if ("default".equalsIgnoreCase(itemId)) {
            return classpathImage("static/dishes/default.jpg", MediaType.IMAGE_JPEG);
        }
        if (!itemId.matches("\\d+")) {
            return ResponseEntity.notFound().build();
        }

        Path dir = Paths.get(dishImagesDir).toAbsolutePath().normalize();
        Path uploaded = findDishImageFile(dir, itemId);
        if (uploaded != null) {
            return fileResponse(uploaded);
        }

        Resource classpath = new ClassPathResource("static/dishes/" + itemId + ".jpg");
        if (classpath.exists()) {
            return ResponseEntity.ok()
                    .header(HttpHeaders.CACHE_CONTROL, "no-cache")
                    .contentType(MediaType.IMAGE_JPEG)
                    .body(classpath);
        }

        return classpathImage("static/dishes/default.jpg", MediaType.IMAGE_JPEG);
    }

    @GetMapping("/uploads/dishes/{filename}")
    public ResponseEntity<Resource> serveLegacyDishImage(@PathVariable String filename) throws IOException {
        if (!filename.matches("\\d+\\.(jpg|jpeg|png|webp|gif)")) {
            return ResponseEntity.notFound().build();
        }
        String idPart = filename.substring(0, filename.indexOf('.'));
        return dishImageById(idPart);
    }

    private ResponseEntity<Resource> classpathImage(String path, MediaType mediaType) throws IOException {
        Resource resource = new ClassPathResource(path);
        if (!resource.exists()) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CACHE_CONTROL, "no-cache")
                .contentType(mediaType)
                .body(resource);
    }

    private ResponseEntity<Resource> fileResponse(Path file) {
        String name = file.getFileName().toString();
        String ext = name.substring(name.lastIndexOf('.') + 1).toLowerCase();
        MediaType mediaType = switch (ext) {
            case "png" -> MediaType.IMAGE_PNG;
            case "gif" -> MediaType.IMAGE_GIF;
            case "webp" -> MediaType.parseMediaType("image/webp");
            default -> MediaType.IMAGE_JPEG;
        };
        return ResponseEntity.ok()
                .header(HttpHeaders.CACHE_CONTROL, "no-cache")
                .contentType(mediaType)
                .body(new FileSystemResource(file));
    }

    private Path findDishImageFile(Path dir, String idPart) throws IOException {
        if (!Files.isDirectory(dir)) {
            return null;
        }
        for (String ext : new String[] {"jpg", "jpeg", "png", "webp", "gif"}) {
            Path candidate = dir.resolve(idPart + "." + ext);
            if (Files.isRegularFile(candidate)) {
                return candidate;
            }
        }
        return null;
    }
}
