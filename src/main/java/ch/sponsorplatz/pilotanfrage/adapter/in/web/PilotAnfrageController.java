package ch.sponsorplatz.pilotanfrage.adapter.in.web;

import ch.sponsorplatz.pilotanfrage.application.PilotAnfrageService;
import ch.sponsorplatz.pilotanfrage.application.PilotEinladungFormView;
import ch.sponsorplatz.pilotanfrage.application.PilotEinladungService;
import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrageBereich;
import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrageRolle;
import ch.sponsorplatz.pilotanfrage.domain.PilotEinwilligungstext;
import ch.sponsorplatz.pilotanfrage.domain.PilotSponsorArt;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Locale;

@Controller
@RequestMapping("/pilot")
public class PilotAnfrageController {

    private static final String FORMULAR = "pilotanfrage/formular";
    private final PilotAnfrageService pilotAnfrageService;
    private final PilotEinladungService pilotEinladungService;

    public PilotAnfrageController(
            PilotAnfrageService pilotAnfrageService, PilotEinladungService pilotEinladungService) {
        this.pilotAnfrageService = pilotAnfrageService;
        this.pilotEinladungService = pilotEinladungService;
    }

    @GetMapping
    public String formular(
            @RequestParam(required = false) String rolle,
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String einladung,
            Model model) {
        erzwingeDeutsch();
        if (!model.containsAttribute("pilotForm")) {
            PilotAnfrageFormDto form = new PilotAnfrageFormDto();
            if ("sponsor".equalsIgnoreCase(rolle)) {
                form.setRolle(PilotAnfrageRolle.SPONSOR);
            }
            form.setOrganisationsName(name == null ? null : name.substring(0, Math.min(name.length(), 150)));
            PilotEinladungFormView einladungsView = pilotEinladungService.ladeFormular(einladung);
            if (einladungsView.gueltig()) {
                form.setOrganisationsName(einladungsView.vereinsName());
                form.setEmail(einladungsView.email());
                form.setEinladungToken(einladungsView.token());
                model.addAttribute("einladungSponsorName", einladungsView.sponsorName());
                model.addAttribute("einladungNachricht", einladungsView.nachricht());
            } else if (einladung != null && !einladung.isBlank()) {
                model.addAttribute("einladungUngueltig", true);
            }
            model.addAttribute("pilotForm", form);
        }
        fuegeFormularModelHinzu((PilotAnfrageFormDto) model.getAttribute("pilotForm"), model);
        return FORMULAR;
    }

    @PostMapping
    public String absenden(
            @Valid @ModelAttribute("pilotForm") PilotAnfrageFormDto form,
            BindingResult binding,
            Model model,
            HttpServletRequest request,
            HttpServletResponse response) {
        erzwingeDeutsch();
        if (form.getHomepage() != null && !form.getHomepage().isBlank()) {
            if (!pilotAnfrageService.drossleEingabe(request.getRemoteAddr())) {
                response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
                return "shared/formular-drosselung";
            }
            return "redirect:/pilot/bestaetigung";
        }
        if (binding.hasErrors()) {
            return formularMitEinwilligungstexten(form, model);
        }
        var ergebnis = pilotAnfrageService.speichereMitRueckmeldung(
                form.zuEingabe(), request.getRemoteAddr(), form.getEinladungToken());
        if (!ergebnis.gespeichert()) {
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            return "shared/formular-drosselung";
        }
        if (ergebnis.einladungUngueltig()) {
            return "redirect:/pilot/bestaetigung?einladungUngueltig=true";
        }
        return ergebnis.markeVorgemerkt()
                ? "redirect:/pilot/bestaetigung?markeVorgemerkt=true"
                : "redirect:/pilot/bestaetigung";
    }

    private void fuegeFormularModelHinzu(PilotAnfrageFormDto form, Model model) {
        if (form.getRolle() == null) {
            form.setRolle(PilotAnfrageRolle.VEREIN);
        }
        model.addAttribute("einwilligungBestaetigung", PilotEinwilligungstext.bestaetigung(form.getRolle()));
        model.addAttribute("einwilligungHinweis", PilotEinwilligungstext.hinweis());
        model.addAttribute("bereiche", PilotAnfrageBereich.values());
        model.addAttribute("sponsorArten", PilotSponsorArt.values());
        String token = form.getEinladungToken();
        if (token != null && !token.isBlank()) {
            PilotEinladungFormView einladungsView = pilotEinladungService.ladeFormular(token);
            if (einladungsView.gueltig()) {
                model.addAttribute("einladungSponsorName", einladungsView.sponsorName());
                model.addAttribute("einladungNachricht", einladungsView.nachricht());
            } else {
                model.addAttribute("einladungUngueltig", true);
            }
        }
    }

    private String formularMitEinwilligungstexten(PilotAnfrageFormDto form, Model model) {
        fuegeFormularModelHinzu(form, model);
        return FORMULAR;
    }

    @GetMapping("/bestaetigung")
    public String bestaetigung(
            @RequestParam(defaultValue = "false") boolean markeVorgemerkt,
            @RequestParam(defaultValue = "false") boolean einladungUngueltig,
            Model model) {
        erzwingeDeutsch();
        model.addAttribute("markeVorgemerkt", markeVorgemerkt);
        model.addAttribute("einladungUngueltig", einladungUngueltig);
        return "pilotanfrage/bestaetigung";
    }

    private void erzwingeDeutsch() {
        LocaleContextHolder.setLocale(Locale.forLanguageTag("de-CH"));
    }
}
