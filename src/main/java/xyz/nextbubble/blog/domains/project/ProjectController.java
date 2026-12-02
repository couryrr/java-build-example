package xyz.nextbubble.blog.domains.project;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/project")
public class ProjectController {

    @GetMapping
    public String getProject(Model model) {
        model.addAttribute("results");
        return "project/page";
    }
}
