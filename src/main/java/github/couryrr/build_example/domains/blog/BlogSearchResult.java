package github.couryrr.build_example.domains.blog;

import java.time.Instant;

public record BlogSearchResult(int id, String title, String slug, String path, Instant uploadDate) {

}
