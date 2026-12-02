package xyz.nextbubble.blog.domains.admin;

import java.io.IOException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;

import xyz.nextbubble.blog.domains.system.LocalFileService;

@Controller
@RequestMapping("/admin")
public class AdminController {
    Logger logger = LoggerFactory.getLogger(AdminController.class);

    @Autowired
    AdminService service;

    @Autowired
    LocalFileService mount;

    @GetMapping
    public String getAdmin(Model model) {
        return "admin/page";
    }

    @PostMapping("/upload")
    public String blogUpload(@RequestParam("title") String title, @RequestParam("slug") String slug,
            @RequestParam("file") MultipartFile file, Model model) {

        if (file.isEmpty()) {
            var error_message = "Empty file upload failed";
            logger.error(error_message);
            model.addAttribute("error_message", error_message);
            return "admin/upload-error";
        }

        try {
            mount.store(file.getOriginalFilename(), file.getInputStream());
        } catch (IllegalArgumentException | SecurityException |IOException e ) {
            logger.error("There was an issue with the upload volume");
            model.addAttribute("error_message", e.getMessage());
            return "admin/upload-error";
        }
        model.addAttribute("name", file.getOriginalFilename());
        model.addAttribute("size", file.getSize());
        model.addAttribute("path", file.getSize());
        return "admin/upload-success";

    }

}
