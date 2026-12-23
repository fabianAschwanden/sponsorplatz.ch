package ch.sponsorplatz.vorteilsseite.adapter.in.web;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class VorteilsseiteController {

    @GetMapping({"/kunde", "/kunde/"})
    public String beispiel(HttpServletResponse response) {
        response.setHeader("X-Robots-Tag", "noindex, nofollow");
        return "vorteilsseite/index";
    }
}
