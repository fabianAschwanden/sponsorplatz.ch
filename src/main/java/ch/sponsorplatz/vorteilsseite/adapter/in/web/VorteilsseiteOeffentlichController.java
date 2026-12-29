package ch.sponsorplatz.vorteilsseite.adapter.in.web;

import ch.sponsorplatz.shared.config.ModelAttributeNames;
import ch.sponsorplatz.shared.config.FunktionSchalter;
import ch.sponsorplatz.shared.config.Funktion;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteBeratungService;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteBeratungsAnzeige;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteBasisAdressePort;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteBeitragService;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseitePartnerbetriebService;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteReichweiteService;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteService;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteView;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteZugriffVerweigertException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.HttpStatus;
import org.springframework.ui.Model;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.BindingResult;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.net.URI;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

@Controller
public class VorteilsseiteOeffentlichController {

    private static final String VORLAGE = "vorteilsseite/seite";

    private final VorteilsseiteService anwendung;
    private final VorteilsseiteBeratungService beratungsanwendung;
    private final VorteilsseiteBeitragService beitragsanwendung;
    private final VorteilsseitePartnerbetriebService partnerbetriebAnwendung;
    private final VorteilsseiteReichweiteService reichweite;
    private final VorteilsseiteBasisAdressePort basisAdresse;
    private final boolean kontakteAktiv;

    public VorteilsseiteOeffentlichController(
            VorteilsseiteService anwendung,
            VorteilsseiteBeratungService beratungsanwendung,
            VorteilsseiteBeitragService beitragsanwendung,
            VorteilsseitePartnerbetriebService partnerbetriebAnwendung,
            VorteilsseiteReichweiteService reichweite,
            VorteilsseiteBasisAdressePort basisAdresse,
            @Value("${sponsorplatz.funktion.kontakte:false}") boolean kontakteAktiv) {
        this.anwendung = anwendung;
        this.beratungsanwendung = beratungsanwendung;
        this.beitragsanwendung = beitragsanwendung;
        this.partnerbetriebAnwendung = partnerbetriebAnwendung;
        this.reichweite = reichweite;
        this.basisAdresse = basisAdresse;
        this.kontakteAktiv = kontakteAktiv;
    }

    @GetMapping("/v/{kurzlink}")
    public ModelAndView oeffentlicheSeite(
            @PathVariable String kurzlink,
            @RequestParam(value = "fuer", required = false) String fuer,
            @RequestParam(value = "q", required = false) String qrZusatz,
            HttpServletRequest request,
            HttpServletResponse response) {
        erzwingeDeutsch();
        VorteilsseiteView seite = anwendung.findeOeffentlicheSeite(kurzlink)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if ("GET".equals(request.getMethod())) {
            reichweite.erfasseAufruf(kurzlink, qrZusatz, request.getHeader("User-Agent"));
        }
        return seiteAnzeigen(seite, response, fuer);
    }

    @PostMapping("/v/{kurzlink}/beratung")
    @Funktion(FunktionSchalter.Bereich.KONTAKTE)
    public ModelAndView absenden(
            @PathVariable String kurzlink,
            @Valid @ModelAttribute(ModelAttributeNames.VORTEILSSEITE_BERATUNGSFORM)
                    VorteilsseiteBeratungFormDto form,
            BindingResult binding,
            Model model,
            HttpServletRequest request,
            HttpServletResponse response,
            RedirectAttributes redirectAttributes) {
        erzwingeDeutsch();
        VorteilsseiteView seite = anwendung.findeOeffentlicheSeite(kurzlink)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        Locale sprache = LocaleContextHolder.getLocale();
        var angezeigteEinwilligung = beratungsanwendung.findeEinwilligungsAnzeige(kurzlink, sprache)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (!beratungsanwendung.pruefeDrosselung(kurzlink, request.getRemoteAddr())) {
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            return new ModelAndView("shared/formular-drosselung");
        }
        if (form.getHomepage() != null && !form.getHomepage().isBlank()) {
            redirectAttributes.addFlashAttribute(ModelAttributeNames.VORTEILSSEITE_BERATUNG_ERFOLG, true);
            return new ModelAndView("redirect:/v/" + kurzlink);
        }
        if (!Objects.equals(form.getEinwilligungsKennung(), angezeigteEinwilligung.kennung())) {
            form.setEinwilligung(false);
            binding.rejectValue(
                    "einwilligungsKennung", "vorteilsseite.beratung.validierung.einwilligungGeaendert");
        }
        if (binding.hasErrors()) {
            return seiteAnzeigen(seite, response, null, model, Optional.of(angezeigteEinwilligung));
        }

        var ergebnis = beratungsanwendung.absenden(
                kurzlink,
                form.getVorname(),
                form.getNachname(),
                form.getTelefon(),
                form.getEmail(),
                form.isEinwilligung(),
                form.getEinwilligungsKennung(),
                sprache);
        if (ergebnis.isEmpty()) {
            form.setEinwilligung(false);
            binding.rejectValue(
                    "einwilligungsKennung", "vorteilsseite.beratung.validierung.einwilligungGeaendert");
            return seiteAnzeigen(seite, response, null, model);
        }
        reichweite.erfasseBeratungsanfrage(kurzlink, request.getHeader("User-Agent"));

        redirectAttributes.addFlashAttribute(ModelAttributeNames.VORTEILSSEITE_BERATUNG_ERFOLG, true);
        redirectAttributes.addFlashAttribute(
                ModelAttributeNames.WIDERRUFS_LINK,
                URI.create(basisAdresse.basisAdresse())
                        .resolve("/widerruf/" + ergebnis.orElseThrow().widerrufsToken())
                        .toASCIIString());
        return new ModelAndView("redirect:/v/" + kurzlink);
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
        return seiteAnzeigen(seite, response, fuer, null);
    }

    private ModelAndView seiteAnzeigen(
            VorteilsseiteView seite, HttpServletResponse response, String fuer, Model model) {
        return seiteAnzeigen(
                seite,
                response,
                fuer,
                model,
                beratungsanwendung.findeEinwilligungsAnzeige(seite.kurzlink(), LocaleContextHolder.getLocale()));
    }

    private ModelAndView seiteAnzeigen(
            VorteilsseiteView seite,
            HttpServletResponse response,
            String fuer,
            Model model,
            Optional<VorteilsseiteBeratungsAnzeige> einwilligungsAnzeige) {
        ModelAndView ansicht = new ModelAndView(VORLAGE);
        ansicht.addObject(ModelAttributeNames.VORTEILSSEITE_VIEW, seite);
        ansicht.addObject(ModelAttributeNames.VORTEILSSEITE_BEITRAEGE, seite.vorschau()
                ? java.util.List.of()
                : beitragsanwendung.oeffentlicheBeitraege(seite.kurzlink()));
        ansicht.addObject(ModelAttributeNames.VORTEILSSEITE_PARTNERBETRIEBE, seite.vorschau()
                ? java.util.List.of()
                : partnerbetriebAnwendung.oeffentlichePartnerbetriebe(seite.kurzlink()));
        ansicht.addObject(ModelAttributeNames.AKTIVE_SEITE, "vorteilsseite");
        ansicht.addObject(ModelAttributeNames.FUER_VORSTAND, "vorstand".equals(fuer));
        if (model != null) {
            ansicht.addAllObjects(model.asMap());
        }
        boolean formularVerfuegbar = kontakteAktiv && !seite.vorschau() && einwilligungsAnzeige.isPresent();
        ansicht.addObject(ModelAttributeNames.KONTAKTE_AKTIV, formularVerfuegbar);
        Object beratungForm = ansicht.getModel().computeIfAbsent(
                ModelAttributeNames.VORTEILSSEITE_BERATUNGSFORM, ignoriert -> new VorteilsseiteBeratungFormDto());
        if (formularVerfuegbar) {
            VorteilsseiteBeratungFormDto form = (VorteilsseiteBeratungFormDto) beratungForm;
            var anzeige = einwilligungsAnzeige.orElseThrow();
            form.setEinwilligungsKennung(anzeige.kennung());
            ansicht.addObject(ModelAttributeNames.VORTEILSSEITE_BERATUNG_WORTLAUT, anzeige.wortlaut());
        }
        ansicht.getModel().putIfAbsent(
                BindingResult.MODEL_KEY_PREFIX + ModelAttributeNames.VORTEILSSEITE_BERATUNGSFORM,
                new BeanPropertyBindingResult(beratungForm, ModelAttributeNames.VORTEILSSEITE_BERATUNGSFORM));
        response.setHeader("X-Robots-Tag", "noindex, nofollow");
        return ansicht;
    }

    private void erzwingeDeutsch() {
        LocaleContextHolder.setLocale(Locale.forLanguageTag("de-CH"));
    }
}
