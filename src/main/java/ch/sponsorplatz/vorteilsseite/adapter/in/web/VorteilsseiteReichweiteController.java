package ch.sponsorplatz.vorteilsseite.adapter.in.web;

import ch.sponsorplatz.shared.config.ModelAttributeNames;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteNichtGefundenException;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteReichweiteService;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteZugriffVerweigertException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.ResponseStatus;

@Controller
public class VorteilsseiteReichweiteController {

    private final VorteilsseiteReichweiteService anwendung;

    public VorteilsseiteReichweiteController(VorteilsseiteReichweiteService anwendung) {
        this.anwendung = anwendung;
    }

    @GetMapping("/organisationen/{slug}/vorteilsseite/{kurzlink}/reichweite")
    public String uebersicht(
            @PathVariable String slug,
            @PathVariable String kurzlink,
            Model model) {
        model.addAttribute(
                ModelAttributeNames.VORTEILSSEITE_REICHWEITE,
                anwendung.findeUebersicht(slug, kurzlink));
        model.addAttribute(ModelAttributeNames.ORGANISATIONS_SLUG, slug);
        return "vorteilsseite/reichweite";
    }

    @ExceptionHandler(VorteilsseiteNichtGefundenException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public void nichtGefunden() {
    }

    @ExceptionHandler(VorteilsseiteZugriffVerweigertException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public void zugriffVerweigert() {
    }
}
