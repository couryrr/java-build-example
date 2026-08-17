package github.couryrr.build_example.domains.blog;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/blog")
public class BlogController {
    
    @Autowired
    BlogService service;

    @GetMapping
    public String getBlog(Model model) {
        model.addAttribute("results", service.getNewest());
        return "blog/page";
    }
 
    @GetMapping("/search")
    public String getSearch(Model model) {
        return "blog/search-result";
    }

    @GetMapping("/{slug}")
    public String getBlog(@PathVariable String slug, Model model) {
        model.addAttribute("slug", slug);
        return "blog/viewer";
    }
}
