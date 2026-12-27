package ch.sponsorplatz.pilotanfrage.adapter.in.web;

import ch.sponsorplatz.benutzer.AppUserService;
import ch.sponsorplatz.pilotanfrage.application.PilotAnfrageImportDatei;
import ch.sponsorplatz.pilotanfrage.application.PilotAnfrageImportErgebnis;
import ch.sponsorplatz.pilotanfrage.application.PilotAnfrageImportFehler;
import ch.sponsorplatz.pilotanfrage.application.PilotAnfrageImportFehlerzeilenException;
import ch.sponsorplatz.pilotanfrage.application.PilotAnfrageImportService;
import ch.sponsorplatz.pilotanfrage.application.PilotAnfrageImportVorschau;
import ch.sponsorplatz.pilotanfrage.application.PilotAnfrageZugriffVerweigertException;
import ch.sponsorplatz.shared.config.ModelAttributeNames;
import jakarta.servlet.http.HttpSession;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Controller
@RequestMapping("/admin/pilot-anfragen/import")
@PreAuthorize("hasRole('PLATFORM_ADMIN')")
public class AdminPilotAnfrageImportController {

    private static final String VORLAGE = "pilotanfrage/admin-import";
    private static final String SITZUNGSSCHLUESSEL = AdminPilotAnfrageImportController.class.getName() + ".vorschau";
    private static final long MAX_DATEIGROESSE = 1024L * 1024;
    private final AppUserService benutzer;
    private final PilotAnfrageImportParser parser;
    private final PilotAnfrageImportService importService;
    private final MessageSource messageSource;

    public AdminPilotAnfrageImportController(
            AppUserService benutzer,
            PilotAnfrageImportParser parser,
            PilotAnfrageImportService importService,
            MessageSource messageSource) {
        this.benutzer = benutzer;
        this.parser = parser;
        this.importService = importService;
        this.messageSource = messageSource;
    }

    @GetMapping
    public String seite(Authentication authentication, HttpSession session, Model model) {
        fuegeGrundmodellHinzu(model);
        ImportSitzung sitzung = sitzung(session);
        if (sitzung != null && sitzung.benutzerId().equals(benutzerId(authentication))) {
            model.addAttribute("vorschau", ansicht(sitzung.vorschau()));
        }
        return VORLAGE;
    }

    @PostMapping("/pruefen")
    public String pruefe(
            @RequestParam("datei") MultipartFile datei,
            Authentication authentication,
            HttpSession session,
            Model model) {
        fuegeGrundmodellHinzu(model);
        if (datei == null || datei.isEmpty()) {
            return mitFehler(model, "admin.pilotanfragen.import.fehler.datei");
        }
        if (datei.getSize() > MAX_DATEIGROESSE) {
            return mitFehler(model, "admin.pilotanfragen.import.fehler.groesse");
        }
        String dateiname = datei.getOriginalFilename();
        if (dateiname == null || !dateiname.toLowerCase(Locale.ROOT).endsWith(".json")) {
            return mitFehler(model, "admin.pilotanfragen.import.fehler.typ");
        }

        PilotAnfrageImportDatei inhalt;
        try {
            inhalt = parser.parse(datei.getBytes());
        } catch (IOException ex) {
            return mitFehler(model, "admin.pilotanfragen.import.fehler.lesen");
        } catch (PilotAnfrageImportDateiException ex) {
            return mitFehler(model, ex.meldungsschluessel());
        }

        PilotAnfrageImportVorschau vorschau =
                importService.pruefe(benutzerId(authentication), inhalt);
        ImportSitzung sitzung = new ImportSitzung(benutzerId(authentication), inhalt, vorschau);
        session.setAttribute(SITZUNGSSCHLUESSEL, sitzung);
        model.addAttribute("vorschau", ansicht(vorschau));
        return VORLAGE;
    }

    @PostMapping("/uebernehmen")
    public String uebernehme(
            @RequestParam String vorschauId,
            @RequestParam(defaultValue = "false") boolean fehlerzeilenAuslassen,
            Authentication authentication,
            HttpSession session,
            RedirectAttributes redirect) {
        UUID verwaltungsBenutzerId = benutzerId(authentication);
        ImportSitzung sitzung = sitzung(session);
        if (!istGueltigeSitzung(sitzung, vorschauId, verwaltungsBenutzerId)) {
            session.removeAttribute(SITZUNGSSCHLUESSEL);
            redirect.addFlashAttribute(
                    ModelAttributeNames.FEHLERMELDUNG,
                    meldung("admin.pilotanfragen.import.fehler.vorschau"));
            return "redirect:/admin/pilot-anfragen/import";
        }

        try {
            PilotAnfrageImportErgebnis ergebnis =
                    importService.uebernehme(verwaltungsBenutzerId, sitzung.datei(), fehlerzeilenAuslassen);
            session.removeAttribute(SITZUNGSSCHLUESSEL);
            redirect.addFlashAttribute(
                    "erfolgsMeldung",
                    meldung("admin.pilotanfragen.import.erfolg",
                            ergebnis.uebernommen(),
                            ergebnis.bereitsVorhanden(),
                            ergebnis.fehlerAusgelassen(),
                            ergebnis.quellstatusGeaendert()));
            return "redirect:/admin/pilot-anfragen";
        } catch (PilotAnfrageImportFehlerzeilenException ex) {
            redirect.addFlashAttribute(
                    ModelAttributeNames.FEHLERMELDUNG,
                    meldung("admin.pilotanfragen.import.fehler.fehlerzeilen"));
            return "redirect:/admin/pilot-anfragen/import";
        }
    }

    private boolean istGueltigeSitzung(ImportSitzung sitzung, String token, UUID benutzerId) {
        return sitzung != null
                && sitzung.benutzerId().equals(benutzerId)
                && sitzung.vorschau().id().toString().equals(token);
    }

    private ImportSitzung sitzung(HttpSession session) {
        Object wert = session.getAttribute(SITZUNGSSCHLUESSEL);
        return wert instanceof ImportSitzung importSitzung ? importSitzung : null;
    }

    private PilotAnfrageImportVorschauAnsicht ansicht(PilotAnfrageImportVorschau vorschau) {
        List<PilotAnfrageImportFehlerAnsicht> fehlerzeilen = vorschau.fehlerzeilen().stream()
                .map(this::ansicht)
                .toList();
        return new PilotAnfrageImportVorschauAnsicht(
                vorschau.id().toString(),
                vorschau.neu(),
                vorschau.bereitsVorhanden(),
                vorschau.quellstatusAbweichend(),
                vorschau.fehler(),
                fehlerzeilen);
    }

    private PilotAnfrageImportFehlerAnsicht ansicht(PilotAnfrageImportFehler fehler) {
        return new PilotAnfrageImportFehlerAnsicht(
                fehler.quellId(),
                fehler.organisationsName(),
                meldung(fehler.meldungsschluessel()));
    }

    private String mitFehler(Model model, String schluessel) {
        model.addAttribute(ModelAttributeNames.FEHLERMELDUNG, meldung(schluessel));
        return VORLAGE;
    }

    private void fuegeGrundmodellHinzu(Model model) {
        model.addAttribute(ModelAttributeNames.AKTIVE_SEITE, "admin");
    }

    private UUID benutzerId(Authentication authentication) {
        return benutzer.findeOptionalIdNachEmail(authentication.getName())
                .orElseThrow(() -> new IllegalStateException("Angemeldete Person nicht gefunden."));
    }

    private String meldung(String schluessel, Object... argumente) {
        return messageSource.getMessage(schluessel, argumente, LocaleContextHolder.getLocale());
    }

    @ExceptionHandler(PilotAnfrageZugriffVerweigertException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public void verweigereZugriff() {
        // Der Anwendungsfall prüft die gespeicherte Plattformrolle zusätzlich zur Web-Sicherung.
    }

    private record ImportSitzung(
            UUID benutzerId,
            PilotAnfrageImportDatei datei,
            PilotAnfrageImportVorschau vorschau) {
    }
}
