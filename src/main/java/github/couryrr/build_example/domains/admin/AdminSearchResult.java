package github.couryrr.build_example.domains.admin;

import java.time.Instant;

public record AdminSearchResult(int id, String title, String slug, String path, Instant uploadDate) {

}
