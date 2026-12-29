package ch.sponsorplatz.anlass.adapter.in.web;

import ch.sponsorplatz.anlass.application.AnlassCsrfUngueltigException;
import ch.sponsorplatz.anlass.application.AnlassDrosselungUeberschrittenException;
import ch.sponsorplatz.anlass.application.AnlassNichtGefundenException;
import ch.sponsorplatz.anlass.application.AnlassSeiteView;
import ch.sponsorplatz.anlass.application.AnlassService;
import ch.sponsorplatz.anlass.application.AnlassBasisAdressePort;
import ch.sponsorplatz.shared.config.Funktion;
import ch.sponsorplatz.shared.config.FunktionSchalter;
import ch.sponsorplatz.shared.config.ModelAttributeNames;
import org.springframework.context.i18n.LocaleContextHolder;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;

import java.net.URI;
import java.util.Objects;

@Controller
public class AnlassSeiteController {

    private final AnlassService anlaesse;
    private final AnlassBasisAdressePort basisAdresse;

    public AnlassSeiteController(AnlassService anlaesse, AnlassBasisAdressePort basisAdresse) {
        this.anlaesse = anlaesse;
        this.basisAdresse = basisAdresse;
    }

    @GetMapping("/a/{kurzlink}")
    public ModelAndView anzeigen(
            @PathVariable String kurzlink,
            HttpServletResponse response) {
        return seite(anlaesse.findeOeffentlicheSeite(kurzlink, LocaleContextHolder.getLocale()),
                response, null, null, null);
    }

    @PostMapping("/a/{kurzlink}/teilnahme")
    public ModelAndView teilnehmen(
            @PathVariable String kurzlink,
            @RequestParam("anlassCsrf") String csrfToken,
            HttpServletRequest request,
            HttpServletResponse response) {
        var losnummer = anlaesse.nehmeTeil(kurzlink, request.getRemoteAddr(), csrfToken);
        return seite(anlaesse.findeOeffentlicheSeite(kurzlink, LocaleContextHolder.getLocale()),
                response, losnummer.wert(), null, null);
    }

    @PostMapping("/a/{kurzlink}/kontakt")
    @Funktion(FunktionSchalter.Bereich.KONTAKTE)
    public ModelAndView kontakt(
            @PathVariable String kurzlink,
            @Valid @ModelAttribute(ModelAttributeNames.ANLASS_KONTAKTFORM) AnlassKontaktForm form,
            BindingResult binding,
            @RequestParam("anlassCsrf") String csrfToken,
            HttpServletRequest request,
            HttpServletResponse response) {
        if (binding.hasErrors()) {
            AnlassSeiteView aktuelleSeite = anlaesse.findeOeffentlicheSeite(
                    kurzlink, LocaleContextHolder.getLocale());
            if (!aktuelleSeite.kontaktMoeglich()) {
                throw new AnlassNichtGefundenException();
            }
            if (!Objects.equals(form.getEinwilligungsKennung(), aktuelleSeite.einwilligungsKennung())) {
                form.setEinwilligung(false);
                binding.rejectValue(
                        "einwilligungsKennung", "vorteilsseite.beratung.validierung.einwilligungGeaendert");
            }
            return seite(aktuelleSeite, response, null, form, binding);
        }
        var ergebnis = anlaesse.hinterlasseKontakt(
                kurzlink,
                request.getRemoteAddr(),
                form.getVorname(),
                form.getNachname(),
                form.getTelefon(),
                form.getEmail(),
                form.isEinwilligung(),
                form.getEinwilligungsKennung(),
                csrfToken,
                LocaleContextHolder.getLocale());
        if (ergebnis.isEmpty()) {
            form.setEinwilligung(false);
            binding.rejectValue(
                    "einwilligungsKennung", "vorteilsseite.beratung.validierung.einwilligungGeaendert");
            return seite(anlaesse.findeOeffentlicheSeite(kurzlink, LocaleContextHolder.getLocale()),
                    response, null, form, binding);
        }
        return seite(anlaesse.findeOeffentlicheSeite(kurzlink, LocaleContextHolder.getLocale()),
                response, null, null, null)
                .addObject(ModelAttributeNames.ANLASS_KONTAKT_ERFOLG, true)
                .addObject(ModelAttributeNames.ANLASS_WIDERRUFS_LINK,
                        URI.create(basisAdresse.basisAdresse())
                                .resolve("/widerruf/" + ergebnis.orElseThrow().widerrufsToken())
                                .toASCIIString());
    }

    @ExceptionHandler(AnlassNichtGefundenException.class)
    public ModelAndView nichtGefunden() {
        return fehler(HttpStatus.NOT_FOUND, "anlass.fehler.nichtGefunden");
    }

    @ExceptionHandler(AnlassCsrfUngueltigException.class)
    public ModelAndView csrfUngueltig() {
        return fehler(HttpStatus.FORBIDDEN, "anlass.fehler.csrf");
    }

    @ExceptionHandler(AnlassDrosselungUeberschrittenException.class)
    public ModelAndView zuVieleEingaben() {
        ModelAndView ansicht = new ModelAndView("shared/formular-drosselung");
        ansicht.setStatus(HttpStatus.TOO_MANY_REQUESTS);
        return ansicht;
    }

    private ModelAndView seite(
            AnlassSeiteView anlass,
            HttpServletResponse response,
            String losnummer,
            AnlassKontaktForm kontaktForm,
            BindingResult binding) {
        ModelAndView ansicht = new ModelAndView("anlass/seite");
        ansicht.addObject(ModelAttributeNames.ANLASS_SEITE_VIEW, anlass);
        ansicht.addObject(ModelAttributeNames.AKTIVE_SEITE, "anlass");
        if (losnummer != null) {
            ansicht.addObject(ModelAttributeNames.ANLASS_LOSNUMMER, losnummer);
        }
        Object form = kontaktForm == null ? new AnlassKontaktForm() : kontaktForm;
        ansicht.addObject(ModelAttributeNames.ANLASS_KONTAKTFORM, form);
        BindingResult formularFehler = binding == null
                ? new BeanPropertyBindingResult(form, ModelAttributeNames.ANLASS_KONTAKTFORM)
                : binding;
        ansicht.addObject(BindingResult.MODEL_KEY_PREFIX + ModelAttributeNames.ANLASS_KONTAKTFORM, formularFehler);
        response.setHeader("X-Robots-Tag", "noindex, nofollow");
        return ansicht;
    }

    private ModelAndView fehler(HttpStatus status, String nachricht) {
        ModelAndView ansicht = new ModelAndView("anlass/fehler");
        ansicht.addObject("anlassFehler", nachricht);
        ansicht.setStatus(status);
        return ansicht;
    }
}
