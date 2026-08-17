package github.couryrr.build_example.domains.blog;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class BlogService {
    @Autowired
    JdbcTemplate template;

    public List<BlogSearchResult> getNewest() {
        var rows = template.queryForList("select * from blogs order by uploaded_date desc limit 10 ");
        var bs = new ArrayList<BlogSearchResult>();
        for (var row : rows) {
            var uploadInstant = (Integer) row.get("uploaded_date");
            var b = new BlogSearchResult((Integer) row.get("id"), (String) row.get("title"), (String) row.get("slug"),
                    (String) row.get("path"), Instant.ofEpochSecond(uploadInstant));
            bs.add(b);
        }
        return bs;
    }
}
