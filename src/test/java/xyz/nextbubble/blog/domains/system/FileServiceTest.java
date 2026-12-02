package xyz.nextbubble.blog.domains.system;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.util.DigestUtils;

import xyz.nextbubble.blog.domains.system.LocalFileService;

public class FileServiceTest {
    @TempDir
    private Path tempPath;

    private Path uploadPath;
    private Path sourcePath;
    private Path testFile;

    @BeforeEach
    public void setupTestFiles() throws IOException {
        this.uploadPath = this.tempPath.resolve("upload");
        this.sourcePath = this.tempPath.resolve("source");

        Files.createDirectory(uploadPath);
        Files.createDirectory(sourcePath);

        this.testFile = this.sourcePath.resolve("test-md-file.md");
        var template = """
                #Some Test File
                - A
                - B
                - C
                """;
        Files.writeString(this.testFile, template);
    }

    @Test
    public void when_no_files_in_upload_dir_nothing_listed() throws IOException {
        var fs = new LocalFileService(uploadPath.toString());

        try (var sut = fs.list()) {
            assertThat(sut.toList()).isEmpty();
        }
    }

    @Test
    public void when_files_stored_in_upload_dir_then_list_all() throws IOException {

        var fileOne = this.uploadPath.resolve("file_one.md");
        var fileTwo = this.uploadPath.resolve("file_two.md");
        Files.createFile(fileOne);
        Files.createFile(fileTwo);

        var fs = new LocalFileService(uploadPath.toString());

        try (var sut = fs.list()) {
            assertThat(sut.toList()).containsExactlyInAnyOrder(fileOne, fileTwo);
        }
    }

    @Test
    public void when_stream_provided_then_file_is_written() throws IOException {
        var fs = new LocalFileService(uploadPath.toString());

        try (var in = Files.newInputStream(this.testFile)) {
            var metadata = fs.store(this.testFile.getFileName().toString(), in);

            assertThat(metadata.name()).isEqualTo(this.testFile.getFileName().toString());
            assertThat(metadata.path().getParent()).isEqualTo(uploadPath);
            assertThat(Files.readAllBytes(metadata.path())).isEqualTo(Files.readAllBytes(this.testFile));
            assertThat(metadata.size()).isEqualTo(Files.size(this.testFile));
            assertThat(metadata.sha()).isEqualTo(DigestUtils.md5DigestAsHex(Files.readAllBytes(this.testFile)));
        }
    }

    @Test
    public void when_file_stored_then_can_read_by_returned_storage_name() throws IOException {
        var fs = new LocalFileService(uploadPath.toString());
        var contents = Files.readAllBytes(this.testFile);
        var metadata = fs.store("post.md", new ByteArrayInputStream(contents));

        var storageName = metadata.path().getFileName().toString();
        assertThat(storageName).endsWith(".md");
        try (var in = fs.read(storageName)) {
            assertThat(in.readAllBytes()).isEqualTo(contents);
        }
    }

    @Test
    public void when_same_original_name_stored_twice_then_files_remain_distinct() throws IOException {
        var fs = new LocalFileService(uploadPath.toString());
        var first = fs.store("post.md", new ByteArrayInputStream(new byte[] { 1 }));
        var second = fs.store("post.md", new ByteArrayInputStream(new byte[] { 2 }));

        assertThat(first.path()).isNotEqualTo(second.path());
        try (var in = fs.read(first.path().getFileName().toString())) {
            assertThat(in.readAllBytes()).containsExactly((byte) 1);
        }
        try (var in = fs.read(second.path().getFileName().toString())) {
            assertThat(in.readAllBytes()).containsExactly((byte) 2);
        }
    }

    @Test
    public void when_reading_symlink_to_file_outside_upload_directory_then_rejects_it() throws IOException {
        var fs = new LocalFileService(uploadPath.toString());
        var link = uploadPath.resolve("link.md");
        try {
            Files.createSymbolicLink(link, this.testFile);
        } catch (IOException | UnsupportedOperationException e) {
            assumeTrue(false, "Symbolic links are unavailable: " + e.getMessage());
        }

        assertThatExceptionOfType(IOException.class).isThrownBy(() -> {
            try (var in = fs.read("link.md")) {
                in.readAllBytes();
            }
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "../secret.txt",
            "../../secret.txt",
            "../../../secret.txt",
            "../../../../etc/passwd",

            "../",
            "../../",
            "../../../",

            "../..",
            "../../..",
            "../../../..",

            "foo/../../secret.txt",
            "foo/../../../secret.txt",
            "foo/bar/../../../secret.txt",
            "foo/bar/../../../../secret.txt",

            "./../secret.txt",
            "./../../secret.txt",
            "foo/./../../secret.txt",
            "foo/./bar/../../../secret.txt",

            "uploads/../../secret.txt",
            "uploads/../../../secret.txt",
            "uploads/../../../../etc/passwd",

            "a/../..",
            "a/b/../../..",
            "a/b/c/../../../..",

            "/etc/passwd",
            "/etc/shadow",
            "/tmp/secret.txt",
            "/var/www/secret.txt",

            "//etc/passwd",
            "///etc/passwd",

            "foo//../../secret.txt",
            "foo///../../../secret.txt",

            "foo/..//../secret.txt",
            "foo/bar/..//../../secret.txt",
    })
    public void when_filename_is_malicious_exception_raised(String path)
            throws IOException {
        var fs = new LocalFileService(uploadPath.toString());

        assertThatExceptionOfType(SecurityException.class).isThrownBy(() -> {
            fs.store(path, new ByteArrayInputStream(new byte[0]));
        }).withMessage("Malicious path traversal detected");
        assertThatExceptionOfType(SecurityException.class)
                .isThrownBy(() -> fs.read(path))
                .withMessage("Malicious path traversal detected");
        try (var files = fs.list()) {
            assertThat(files.toList()).isEmpty();
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "hello_world.md" // underscore
    })
    public void when_filname_invalid_throws_error(String fileName) throws IOException {
        var fs = new LocalFileService(uploadPath.toString());

        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> {
            fs.store(fileName, new ByteArrayInputStream(new byte[0]));
        }).withMessage("Invalid charater used in filename");
    }

    @ParameterizedTest
    @ValueSource(strings = { "", ".", " . ", ".md", " .md", "test", "test.sh", "post.md.", "post.md..." })
    public void when_unallowed_file_extension_then_throw_error(String fileName) throws IOException {
        var fs = new LocalFileService(uploadPath.toString());

        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> {
            fs.store(fileName, new ByteArrayInputStream(new byte[0]));
        });
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> fs.read(fileName));
    }
}
