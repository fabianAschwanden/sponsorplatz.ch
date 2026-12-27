package ch.sponsorplatz.pilotanfrage.adapter.in.web;

import ch.sponsorplatz.benutzer.AppUserService;
import ch.sponsorplatz.pilotanfrage.application.PilotAnfrageVerwaltungService;
import ch.sponsorplatz.pilotanfrage.application.PilotAnfrageZugriffVerweigertException;
import ch.sponsorplatz.pilotanfrage.application.PilotAnfrageZusageErgebnis;
import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrageStatus;
import ch.sponsorplatz.shared.config.ModelAttributeNames;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Locale;
import java.util.UUID;

@Controller
@RequestMapping("/admin/pilot-anfragen")
@PreAuthorize("hasRole('PLATFORM_ADMIN')")
public class AdminPilotAnfrageController {

    private final PilotAnfrageVerwaltungService verwaltung;
    private final AppUserService benutzer;
    private final MessageSource messageSource;

    public AdminPilotAnfrageController(
            PilotAnfrageVerwaltungService verwaltung,
            AppUserService benutzer,
            MessageSource messageSource) {
        this.verwaltung = verwaltung;
        this.benutzer = benutzer;
        this.messageSource = messageSource;
    }

    @GetMapping
    public String liste(
            @RequestParam(required = false) String status,
            Authentication authentication,
            Model model) {
        PilotAnfrageStatus filter = parseStatus(status);
        UUID benutzerId = benutzer.findeOptionalIdNachEmail(authentication.getName())
                .orElseThrow(() -> new IllegalStateException("Angemeldete Person nicht gefunden."));
        model.addAttribute(ModelAttributeNames.AKTIVE_SEITE, "admin");
        model.addAttribute("anfragen", verwaltung.findeAlle(benutzerId, filter));
        model.addAttribute("statusFilter", status == null ? "" : status);
        model.addAttribute("statuswerte", PilotAnfrageStatus.values());
        return "pilotanfrage/admin-liste";
    }

    @PostMapping("/{id}/zusage")
    public String sageZu(
            @PathVariable UUID id,
            @RequestParam(defaultValue = "false") boolean bestehendeMarkeBestaetigen,
            @RequestParam(defaultValue = "false") boolean gleicheOrganisationBestaetigen,
            Authentication authentication,
            RedirectAttributes redirect) {
        UUID benutzerId = benutzerId(authentication);
        PilotAnfrageZusageErgebnis ergebnis =
                verwaltung.sageZu(id, benutzerId, bestehendeMarkeBestaetigen, gleicheOrganisationBestaetigen);
        switch (ergebnis) {
            case ZUGESAGT -> redirect.addFlashAttribute(
                    "erfolgsMeldung", meldung("admin.pilotanfragen.erfolg.zugesagt"));
            case VORGEMERKT -> redirect.addFlashAttribute(
                    "erfolgsMeldung", meldung("admin.pilotanfragen.erfolg.vorgemerkt"));
            case MARKENZUORDNUNG_BESTAETIGEN -> redirect.addFlashAttribute(
                    ModelAttributeNames.FEHLERMELDUNG, meldung("admin.pilotanfragen.fehler.markenzuordnung"));
            case GLEICHE_ORGANISATION_BESTAETIGEN -> redirect.addFlashAttribute(
                    ModelAttributeNames.FEHLERMELDUNG,
                    meldung("admin.pilotanfragen.fehler.organisationsDuplikat"));
            case MARKE_HAT_MITGLIEDER -> redirect.addFlashAttribute(
                    ModelAttributeNames.FEHLERMELDUNG, meldung("admin.pilotanfragen.fehler.marke.mitglieder"));
            case MARKE_HAT_OFFENE_EINLADUNGEN -> redirect.addFlashAttribute(
                    ModelAttributeNames.FEHLERMELDUNG, meldung("admin.pilotanfragen.fehler.marke.einladung"));
        }
        return "redirect:/admin/pilot-anfragen";
    }

    @PostMapping("/{id}/absage")
    public String lehneAb(
            @PathVariable UUID id,
            @RequestParam(required = false) String grund,
            Authentication authentication,
            RedirectAttributes redirect) {
        if (grund == null || grund.isBlank()) {
            redirect.addFlashAttribute(ModelAttributeNames.FEHLERMELDUNG,
                    meldung("admin.pilotanfragen.fehler.grund"));
            return "redirect:/admin/pilot-anfragen";
        }
        try {
            verwaltung.lehneAb(id, grund, benutzerId(authentication));
            redirect.addFlashAttribute("erfolgsMeldung", meldung("admin.pilotanfragen.erfolg.abgelehnt"));
        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirect.addFlashAttribute(ModelAttributeNames.FEHLERMELDUNG,
                    meldung("admin.pilotanfragen.fehler.entscheid"));
        }
        return "redirect:/admin/pilot-anfragen";
    }

    @PostMapping("/{id}/einladung-erneuern")
    public String erneuereEinladung(
            @PathVariable UUID id, Authentication authentication, RedirectAttributes redirect) {
        try {
            verwaltung.erneuereEinladung(id, benutzerId(authentication));
            redirect.addFlashAttribute("erfolgsMeldung",
                    meldung("admin.pilotanfragen.erfolg.einladung"));
        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirect.addFlashAttribute(ModelAttributeNames.FEHLERMELDUNG,
                    meldung("admin.pilotanfragen.fehler.einladung"));
        }
        return "redirect:/admin/pilot-anfragen";
    }

    private UUID benutzerId(Authentication authentication) {
        return benutzer.findeOptionalIdNachEmail(authentication.getName())
                .orElseThrow(() -> new IllegalStateException("Angemeldete Person nicht gefunden."));
    }

    private PilotAnfrageStatus parseStatus(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        try {
            return PilotAnfrageStatus.valueOf(status);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Ungültiger Pilot-Anfrage-Status.");
        }
    }

    private String meldung(String schluessel) {
        Locale locale = LocaleContextHolder.getLocale();
        return messageSource.getMessage(schluessel, null, locale);
    }

    @ExceptionHandler(PilotAnfrageZugriffVerweigertException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public void verweigereZugriff() {
        // Der Anwendungsfall prüft die gespeicherte Plattformrolle zusätzlich zur Web-Sicherung.
    }
}
