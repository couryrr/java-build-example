package xyz.nextbubble.blog.domains.system;

import java.nio.file.Path;
import java.util.List;

public class FileSanitization {

    public static final List<String> ALLOWED_EXTENSIONS = List.of("md");
    public static final String ALLOWED_CHAR_PATTERN = "^[a-z0-9-]+$";

    public static Path sanitize(Path uploadPath, String fileName) throws SecurityException, IllegalArgumentException {
        fileNameRequired(fileName);

        Path base = uploadPath.toAbsolutePath().normalize();
        Path candidate = base.resolve(fileName).normalize();

        if (!candidate.startsWith(base)) {
            throw new SecurityException("Malicious path traversal detected");
        }

        var parts = fileName.split("\\.", -1);
        if (parts.length != 2) {
            throw new IllegalArgumentException("Filename cannot be split");
        }

        if (parts[0].isBlank() || parts[1].isBlank()) {
            throw new IllegalArgumentException("Filename or extension is blank");
        }

        if (!ALLOWED_EXTENSIONS.contains(parts[1])) {
            throw new IllegalArgumentException(String.format("Invalid file extension %s", parts[1]));
        }

        if (!parts[0].matches(ALLOWED_CHAR_PATTERN)) {
            throw new IllegalArgumentException("Invalid charater used in filename");
        }

        return candidate;
    }

    public static Path sanitize(String fileName, Path uploadPath) throws SecurityException, IllegalArgumentException {
        return sanitize(uploadPath, fileName);
    }

    public static void fileNameRequired(String fileName) throws IllegalArgumentException {
        if (fileName == null || fileName.isBlank()) {
            throw new IllegalArgumentException("Filename is required");
        }
    }
}
