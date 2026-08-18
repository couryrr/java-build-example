package github.couryrr.build_example.domains;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class DefaultController {

    @GetMapping
    public String getBlog(Model model) {
        return "home";
    }
}
