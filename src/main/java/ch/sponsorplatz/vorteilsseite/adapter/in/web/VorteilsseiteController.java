package ch.sponsorplatz.vorteilsseite.adapter.in.web;

import ch.sponsorplatz.shared.config.ModelAttributeNames;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteReichweiteService;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class VorteilsseiteController {

    private final VorteilsseiteService anwendung;
    private final VorteilsseiteReichweiteService reichweite;

    public VorteilsseiteController(
            VorteilsseiteService anwendung, VorteilsseiteReichweiteService reichweite) {
        this.anwendung = anwendung;
        this.reichweite = reichweite;
    }

    @GetMapping({"/kunde", "/kunde/"})
    public String beispiel(
            HttpServletResponse response,
            HttpServletRequest request,
            Model model,
            @RequestParam(value = "fuer", required = false) String fuer,
            @RequestParam(value = "q", required = false) String qrZusatz) {
        response.setHeader("X-Robots-Tag", "noindex, nofollow");
        return anwendung.findeOeffentlicheBeispielseite()
                .map(seite -> {
                    if ("GET".equals(request.getMethod())) {
                        reichweite.erfasseAufruf(
                                seite.kurzlink(), qrZusatz, request.getHeader("User-Agent"));
                    }
                    model.addAttribute(ModelAttributeNames.VORTEILSSEITE_VIEW, seite);
                    model.addAttribute(ModelAttributeNames.AKTIVE_SEITE, "vorteilsseite");
                    model.addAttribute(ModelAttributeNames.FUER_VORSTAND, "vorstand".equals(fuer));
                    model.addAttribute(ModelAttributeNames.KONTAKTE_AKTIV, false);
                    return "vorteilsseite/seite";
                })
                .orElse("vorteilsseite/index");
    }
}
