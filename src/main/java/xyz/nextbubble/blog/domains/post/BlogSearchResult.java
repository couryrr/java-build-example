package xyz.nextbubble.blog.domains.post;

import java.time.Instant;

public record BlogSearchResult(int id, String title, String slug, String path, Instant uploadDate) {

}
