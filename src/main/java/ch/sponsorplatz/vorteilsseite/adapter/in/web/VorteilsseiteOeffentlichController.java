package ch.sponsorplatz.vorteilsseite.adapter.in.web;

import ch.sponsorplatz.shared.config.ModelAttributeNames;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteService;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteView;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteZugriffVerweigertException;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.server.ResponseStatusException;

@Controller
public class VorteilsseiteOeffentlichController {

    private static final String VORLAGE = "vorteilsseite/seite";

    private final VorteilsseiteService anwendung;

    public VorteilsseiteOeffentlichController(VorteilsseiteService anwendung) {
        this.anwendung = anwendung;
    }

    @GetMapping("/v/{kurzlink}")
    public ModelAndView oeffentlicheSeite(
            @PathVariable String kurzlink,
            @RequestParam(value = "fuer", required = false) String fuer,
            HttpServletResponse response) {
        VorteilsseiteView seite = anwendung.findeOeffentlicheSeite(kurzlink)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return seiteAnzeigen(seite, response, fuer);
    }

    @GetMapping("/organisationen/{organisationsSlug}/vorteilsseite/{kurzlink}/vorschau")
    public ModelAndView vorschau(
            @PathVariable String organisationsSlug,
            @PathVariable String kurzlink,
            HttpServletResponse response) {
        VorteilsseiteView seite = anwendung.findeVorschau(organisationsSlug, kurzlink)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return seiteAnzeigen(seite, response, null);
    }

    @ExceptionHandler(VorteilsseiteZugriffVerweigertException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public void zugriffVerweigert() {
    }

    private ModelAndView seiteAnzeigen(VorteilsseiteView seite, HttpServletResponse response, String fuer) {
        ModelAndView ansicht = new ModelAndView(VORLAGE);
        ansicht.addObject(ModelAttributeNames.VORTEILSSEITE_VIEW, seite);
        ansicht.addObject(ModelAttributeNames.AKTIVE_SEITE, "vorteilsseite");
        ansicht.addObject(ModelAttributeNames.FUER_VORSTAND, "vorstand".equals(fuer));
        response.setHeader("X-Robots-Tag", "noindex, nofollow");
        return ansicht;
    }
}
