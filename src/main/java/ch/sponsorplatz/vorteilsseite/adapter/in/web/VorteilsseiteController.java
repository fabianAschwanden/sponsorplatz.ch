package ch.sponsorplatz.vorteilsseite.adapter.in.web;

import ch.sponsorplatz.shared.config.ModelAttributeNames;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class VorteilsseiteController {

    private final VorteilsseiteService anwendung;

    public VorteilsseiteController(VorteilsseiteService anwendung) {
        this.anwendung = anwendung;
    }

    @GetMapping({"/kunde", "/kunde/"})
    public String beispiel(
            HttpServletResponse response,
            Model model,
            @RequestParam(value = "fuer", required = false) String fuer) {
        response.setHeader("X-Robots-Tag", "noindex, nofollow");
        return anwendung.findeOeffentlicheBeispielseite()
                .map(seite -> {
                    model.addAttribute(ModelAttributeNames.VORTEILSSEITE_VIEW, seite);
                    model.addAttribute(ModelAttributeNames.AKTIVE_SEITE, "vorteilsseite");
                    model.addAttribute(ModelAttributeNames.FUER_VORSTAND, "vorstand".equals(fuer));
                    model.addAttribute(ModelAttributeNames.KONTAKTE_AKTIV, false);
                    return "vorteilsseite/seite";
                })
                .orElse("vorteilsseite/index");
    }
}
