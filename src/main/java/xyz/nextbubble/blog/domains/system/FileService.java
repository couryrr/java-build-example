package xyz.nextbubble.blog.domains.system;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.stream.Stream;

public interface FileService {
    /** Stores a file, preserving its original name in the returned metadata. */
    public FileMetadata store(String fileName, InputStream in) throws FileNotFoundException, IOException ;

    /** Reads a file by the storage filename returned in {@code metadata.path().getFileName()}. */
    public InputStream read(String fileName) throws IOException;
    
    public Stream<Path> list() throws IOException;
}
