package ch.sponsorplatz.pilotanfrage.adapter.in.web;

import ch.sponsorplatz.organisation.OrganisationService;
import ch.sponsorplatz.pilotanfrage.application.PilotEinladungDoppeltException;
import ch.sponsorplatz.pilotanfrage.application.PilotEinladungService;
import ch.sponsorplatz.pilotanfrage.application.PilotEinladungTageslimitException;
import ch.sponsorplatz.pilotanfrage.application.PilotEinladungZugriffVerweigertException;
import ch.sponsorplatz.shared.config.ModelAttributeNames;
import jakarta.validation.Valid;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.UUID;

@Controller
@RequestMapping("/crm/{sponsorSlug}/einladungen")
public class PilotEinladungController {

    private final PilotEinladungService einladungen;
    private final OrganisationService organisationen;
    private final MessageSource messageSource;

    public PilotEinladungController(
            PilotEinladungService einladungen,
            OrganisationService organisationen,
            MessageSource messageSource) {
        this.einladungen = einladungen;
        this.organisationen = organisationen;
        this.messageSource = messageSource;
    }

    @GetMapping
    public String liste(
            @PathVariable String sponsorSlug,
            Authentication authentication,
            Model model) {
        UUID sponsorId = organisationen.findeIdNachSlug(sponsorSlug);
        model.addAttribute("einladungen", einladungen.findeAlle(sponsorId, authentication.getName()));
        model.addAttribute("sponsorSlug", sponsorSlug);
        model.addAttribute("sponsorName", organisationen.findeKopfNachSlug(sponsorSlug).name());
        model.addAttribute("einladungForm", new PilotEinladungFormDto());
        model.addAttribute(ModelAttributeNames.AKTIVE_SEITE, "crm");
        return "crm/einladungen";
    }

    @PostMapping
    public String erstelle(
            @PathVariable String sponsorSlug,
            @Valid @ModelAttribute("einladungForm") PilotEinladungFormDto form,
            BindingResult binding,
            Authentication authentication,
            Model model,
            RedirectAttributes redirect) {
        UUID sponsorId = organisationen.findeIdNachSlug(sponsorSlug);
        if (binding.hasErrors()) {
            fuegeListeHinzu(sponsorSlug, authentication, model);
            return "crm/einladungen";
        }
        try {
            einladungen.erstelle(sponsorId, authentication.getName(), form.zuEingabe());
            redirect.addFlashAttribute("erfolgsMeldung", meldung("crm.einladungen.erfolg"));
        } catch (PilotEinladungDoppeltException ex) {
            redirect.addFlashAttribute(ModelAttributeNames.FEHLERMELDUNG, meldung("crm.einladungen.doppelt"));
        } catch (PilotEinladungTageslimitException ex) {
            redirect.addFlashAttribute(ModelAttributeNames.FEHLERMELDUNG, meldung("crm.einladungen.tageslimit"));
        }
        return "redirect:/crm/" + sponsorSlug + "/einladungen";
    }

    @PostMapping("/{id}/zurueckziehen")
    public String zieheZurueck(
            @PathVariable String sponsorSlug,
            @PathVariable UUID id,
            Authentication authentication,
            RedirectAttributes redirect) {
        UUID sponsorId = organisationen.findeIdNachSlug(sponsorSlug);
        boolean zurueckgezogen = einladungen.zieheZurueck(sponsorId, authentication.getName(), id);
        redirect.addFlashAttribute(
                zurueckgezogen ? "erfolgsMeldung" : ModelAttributeNames.FEHLERMELDUNG,
                meldung(zurueckgezogen
                        ? "crm.einladungen.zurueckgezogen"
                        : "crm.einladungen.nichtOffen"));
        return "redirect:/crm/" + sponsorSlug + "/einladungen";
    }

    private void fuegeListeHinzu(String sponsorSlug, Authentication authentication, Model model) {
        UUID sponsorId = organisationen.findeIdNachSlug(sponsorSlug);
        model.addAttribute("einladungen", einladungen.findeAlle(sponsorId, authentication.getName()));
        model.addAttribute("sponsorSlug", sponsorSlug);
        model.addAttribute("sponsorName", organisationen.findeKopfNachSlug(sponsorSlug).name());
        model.addAttribute(ModelAttributeNames.AKTIVE_SEITE, "crm");
    }

    private String meldung(String schluessel) {
        return messageSource.getMessage(schluessel, null, LocaleContextHolder.getLocale());
    }

    @ExceptionHandler(PilotEinladungZugriffVerweigertException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public void verweigereZugriff() {
        // Die Anwendungslogik prüft Mitgliedschaft, Bearbeitungsrecht und Prüfstatus.
    }
}
