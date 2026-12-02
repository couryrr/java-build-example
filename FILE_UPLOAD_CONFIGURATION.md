# Spring Boot File Upload Configuration (Local vs. Docker)

This guide explains how to configure dynamic file upload storage paths in a Spring Boot application for both local development and Docker container environments.

---

## 1. Configuration in `application.yml`

Define a custom property with an environment variable fallback:

```yaml
# src/main/resources/application.yml
app:
  storage:
    upload-dir: ${APP_STORAGE_UPLOAD_DIR:./uploads}
```

* **Local default:** `./uploads` (resolved relative to the project working directory).
* **Docker override:** Supplied via the `APP_STORAGE_UPLOAD_DIR` environment variable.

---

## 2. Type-Safe Configuration Properties

Bind the configuration property using `@ConfigurationProperties`:

```java
package com.example.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import java.nio.file.Path;
import java.nio.file.Paths;

@ConfigurationProperties(prefix = "app.storage")
public class StorageProperties {

    /**
     * Directory path for storing uploaded files.
     */
    private Path uploadDir = Paths.get("./uploads");

    public Path getUploadDir() {
        return uploadDir;
    }

    public void setUploadDir(Path uploadDir) {
        this.uploadDir = uploadDir;
    }
}
```

Enable the properties class on your main application or a configuration class:

```java
package com.example;

import com.example.config.StorageProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(StorageProperties.class)
public class Application {
    public static void main(String[] args) {
        SpringApplication.run(Application.class, args);
    }
}
```

---

## 3. Storage Service Implementation

A file storage service that initializes the directory on startup and validates filenames against directory traversal vulnerabilities:

```java
package com.example.service;

import com.example.config.StorageProperties;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.*;

@Service
public class FileStorageService {

    private final Path rootLocation;

    public FileStorageService(StorageProperties properties) {
        this.rootLocation = properties.getUploadDir().toAbsolutePath().normalize();
    }

    @PostConstruct
    public void init() {
        try {
            Files.createDirectories(this.rootLocation);
        } catch (IOException e) {
            throw new RuntimeException("Could not initialize upload folder: " + rootLocation, e);
        }
    }

    public String store(MultipartFile file) {
        try {
            if (file.isEmpty()) {
                throw new IllegalArgumentException("Cannot store an empty file.");
            }

            // Extract base filename (sanitizing potential client-provided path)
            String filename = Path.of(file.getOriginalFilename()).getFileName().toString();
            Path destinationFile = this.rootLocation.resolve(filename).normalize();

            // Guard against Path Traversal (e.g. "../../../etc/passwd")
            if (!destinationFile.startsWith(this.rootLocation)) {
                throw new SecurityException("Cannot store file outside current storage directory.");
            }

            try (InputStream inputStream = file.getInputStream()) {
                Files.copy(inputStream, destinationFile, StandardCopyOption.REPLACE_EXISTING);
            }

            return filename;
        } catch (IOException e) {
            throw new RuntimeException("Failed to store file.", e);
        }
    }

    public Path getRootLocation() {
        return rootLocation;
    }
}
```

---

## 4. Docker & Docker Compose Setup

When running in Docker, map the environment variable to an absolute container path and mount a volume to persist data across container restarts.

### `docker-compose.yml`

```yaml
version: '3.8'

services:
  app:
    build: .
    ports:
      - "8080:8080"
    environment:
      # Maps to app.storage.upload-dir via Spring Boot relaxed binding
      - APP_STORAGE_UPLOAD_DIR=/var/app/uploads
    volumes:
      # Persist files via a named volume
      - file_uploads:/var/app/uploads

volumes:
  file_uploads:
```

### Alternatively: Host Directory Mount

If you want the Docker container to write to a specific folder on your host machine:

```yaml
services:
  app:
    # ...
    volumes:
      - ./docker-uploads:/var/app/uploads
```

---

## Summary Matrix

| Environment | Config Source | Typical Directory | Storage Lifecycle |
| :--- | :--- | :--- | :--- |
| **Local (IDE / CLI)** | `application.yml` default | `./uploads` (project root) | Persisted locally on host disk |
| **Docker Container** | `APP_STORAGE_UPLOAD_DIR` env var | `/var/app/uploads` | Persisted via Docker Volume |
