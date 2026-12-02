package xyz.nextbubble.blog.domains.system;

import java.nio.file.Path;

public record FileMetadata(String name, Path path, long size, String sha) {
    
}
