package xyz.nextbubble.blog.domains.system;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.InvalidPathException;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import xyz.nextbubble.blog.domains.system.FileSanitization;

public class FileSanitizationTest {

    @TempDir
    private Path uploadPath;

    @ParameterizedTest
    @ValueSource(strings = { "valid-file-name.md", "post-123.md", "123.md", "-.md" })
    public void when_valid_filename_then_returns_candidate_path(String fileName) {
        var result = FileSanitization.sanitize(uploadPath, fileName);
        assertThat(result).isEqualTo(uploadPath.resolve(fileName));
    }

    @ParameterizedTest
    @ValueSource(strings = { ".", "./uploads", "uploads/../uploads" })
    public void when_relative_upload_path_then_returns_absolute_normalized_path(String root) {
        var result = FileSanitization.sanitize(Path.of(root), "post.md");
        assertThat(result).isEqualTo(Path.of(root).toAbsolutePath().normalize().resolve("post.md"));
    }

    @Test
    public void when_absolute_upload_path_contains_dot_segments_then_normalizes_base() {
        var root = uploadPath.resolve("unused").resolve("..").resolve(".");
        assertThat(FileSanitization.sanitize(root, "post.md")).isEqualTo(uploadPath.resolve("post.md"));
    }

    @Test
    public void when_filename_first_overload_used_then_returns_same_path() {
        assertThat(FileSanitization.sanitize("post.md", uploadPath))
                .isEqualTo(FileSanitization.sanitize(uploadPath, "post.md"));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = { "   ", "\t", "\n", "\r\n" })
    public void when_blank_filename_then_throws_illegal_argument(String fileName) {
        assertThatExceptionOfType(IllegalArgumentException.class)
                .isThrownBy(() -> FileSanitization.sanitize(uploadPath, fileName))
                .withMessage("Filename is required");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "../secret.txt",
            "../post.md",
            "../bad_name.txt",
            "../../secret.txt",
            "../../../etc/passwd",
            "foo/../../secret.txt",
            "../",
            "../.."
    })
    public void when_path_escapes_upload_directory_then_security_check_runs_before_format_checks(String maliciousPath) {
        assertThatExceptionOfType(SecurityException.class)
                .isThrownBy(() -> FileSanitization.sanitize(uploadPath, maliciousPath))
                .withMessage("Malicious path traversal detected");
    }

    @Test
    public void when_absolute_path_has_same_directory_prefix_but_is_outside_then_rejects_it() {
        var outside = uploadPath.resolveSibling(uploadPath.getFileName() + "-other").resolve("post.md");
        assertThatExceptionOfType(SecurityException.class)
                .isThrownBy(() -> FileSanitization.sanitize(uploadPath, outside.toString()))
                .withMessage("Malicious path traversal detected");
    }

    @Test
    public void when_absolute_path_is_inside_upload_directory_then_rejects_path_as_filename() {
        assertThatExceptionOfType(IllegalArgumentException.class)
                .isThrownBy(() -> FileSanitization.sanitize(uploadPath, uploadPath.resolve("post.md").toString()));
    }

    @Test
    public void when_backslash_traversal_is_provided_then_rejects_it_on_any_platform() {
        // Backslash is a separator on Windows and an invalid filename character on Unix.
        assertThatThrownBy(() -> FileSanitization.sanitize(uploadPath, "..\\post.md"))
                .isInstanceOfAny(SecurityException.class, IllegalArgumentException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "hello_world.md",
            "hello@world.md",
            "Hello-World.md",
            "hello world.md",
            "hello\tworld.md",
            "hello\nworld.md",
            "café.md",
            "sub/post.md",
            "sub\\post.md"
    })
    public void when_invalid_characters_then_throws_illegal_argument(String fileName) {
        assertThatExceptionOfType(IllegalArgumentException.class)
                .isThrownBy(() -> FileSanitization.sanitize(uploadPath, fileName))
                .withMessage("Invalid charater used in filename");
    }

    @ParameterizedTest
    @ValueSource(strings = { "post", "a.b.md", "post.md.", "post.md...", "post..md", "sub/../post.md" })
    public void when_not_exactly_one_dot_then_rejects_format(String fileName) {
        assertThatExceptionOfType(IllegalArgumentException.class)
                .isThrownBy(() -> FileSanitization.sanitize(uploadPath, fileName))
                .withMessage("Filename cannot be split");
    }

    @ParameterizedTest
    @ValueSource(strings = { ".", ".md", " .md", "post.", "post. " })
    public void when_filename_or_extension_blank_then_rejects_before_extension_check(String fileName) {
        assertThatExceptionOfType(IllegalArgumentException.class)
                .isThrownBy(() -> FileSanitization.sanitize(uploadPath, fileName))
                .withMessage("Filename or extension is blank");
    }

    @ParameterizedTest
    @CsvSource({ "post.sh, sh", "post.txt, txt", "post.MD, MD", "bad_name.txt, txt", "post.md/, md/" })
    public void when_extension_not_allowed_then_rejects_before_character_check(String fileName, String extension) {
        assertThatExceptionOfType(IllegalArgumentException.class)
                .isThrownBy(() -> FileSanitization.sanitize(uploadPath, fileName))
                .withMessage("Invalid file extension " + extension);
    }

    @Test
    public void when_filename_contains_nul_then_rejects_invalid_path() {
        assertThatExceptionOfType(InvalidPathException.class)
                .isThrownBy(() -> FileSanitization.sanitize(uploadPath, "post\u0000.md"));
    }
}
