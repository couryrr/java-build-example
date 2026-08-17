package github.couryrr.build_example.domains.admin;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class AdminService {
    @Autowired
    JdbcTemplate template;

    public List<AdminSearchResult> getNewest() {
        var rows = template.queryForList("select * from blogs order by uploaded_date desc limit 10 ");
        var bs = new ArrayList<AdminSearchResult>();
        for (var row : rows) {
            var uploadInstant = (Integer) row.get("uploaded_date");
            var b = new AdminSearchResult((Integer) row.get("id"), (String) row.get("title"), (String) row.get("slug"),
                    (String) row.get("path"), Instant.ofEpochSecond(uploadInstant));
            bs.add(b);
        }
        return bs;
    }
}
