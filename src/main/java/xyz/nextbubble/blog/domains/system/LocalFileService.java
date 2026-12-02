package xyz.nextbubble.blog.domains.system;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;
import java.util.stream.Stream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class LocalFileService implements FileService {

    Logger logger = LoggerFactory.getLogger(LocalFileService.class);

    private Path uploadPath;

    public LocalFileService(@Value("${app.storage.upload-dir}") String uploadDir) throws IOException {
        if (!Files.exists(Path.of(uploadDir))) {
            Files.createDirectories(Path.of(uploadDir));
        }
        this.uploadPath = Path.of(uploadDir).toAbsolutePath().normalize();
    }

    @Override
    public FileMetadata store(String fileName, InputStream in) throws FileNotFoundException, IllegalArgumentException, SecurityException, IOException {
        var safe = FileSanitization.sanitize(this.uploadPath, fileName);
        var originalName = safe.getFileName().toString();
        var extension = originalName.substring(originalName.lastIndexOf('.'));
        var destination = this.uploadPath.resolve(UUID.randomUUID() + extension);

        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("MD5");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("MD5 is unavailable", e);
        }
        Files.copy(new DigestInputStream(in, digest), destination);
        return new FileMetadata(originalName, destination, Files.size(destination),
                HexFormat.of().formatHex(digest.digest()));
    }

    @Override
    public InputStream read(String fileName) throws IOException {
        var normalized = FileSanitization.sanitize(this.uploadPath, fileName);
        // The upload directory and its parents must be trusted; do not follow a final-component symlink.
        return Files.newInputStream(normalized, StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS);
    }

    @Override
    public Stream<Path> list() throws IOException {
        return Files.list(this.uploadPath);
    }

}
