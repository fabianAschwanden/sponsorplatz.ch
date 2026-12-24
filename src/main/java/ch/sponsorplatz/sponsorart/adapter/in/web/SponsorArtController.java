package ch.sponsorplatz.sponsorart.adapter.in.web;

import ch.sponsorplatz.benutzer.AppUserService;
import ch.sponsorplatz.shared.config.ModelAttributeNames;
import ch.sponsorplatz.sponsorart.application.SponsorArtAnwendung;
import ch.sponsorplatz.sponsorart.application.SponsorArtZugriffVerweigertException;
import ch.sponsorplatz.sponsorart.domain.SponsorArt;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;
import java.util.Set;
import java.util.UUID;

@Controller
public class SponsorArtController {

    private final SponsorArtAnwendung anwendung;
    private final AppUserService benutzer;

    public SponsorArtController(SponsorArtAnwendung anwendung, AppUserService benutzer) {
        this.anwendung = anwendung;
        this.benutzer = benutzer;
    }

    @GetMapping("/organisationen/{slug}/sponsorprofil")
    @PreAuthorize("isAuthenticated()")
    public String profil(@PathVariable String slug, Authentication authentication, Model model) {
        model.addAttribute(ModelAttributeNames.SPONSOR_ART_ANSICHT,
                anwendung.profil(slug, benutzerId(authentication)));
        model.addAttribute(ModelAttributeNames.SPONSOR_ARTEN, SponsorArt.values());
        model.addAttribute(ModelAttributeNames.AKTIVE_SEITE, "organisationen");
        return "sponsorart/profil";
    }

    @PostMapping("/organisationen/{slug}/sponsorprofil")
    @PreAuthorize("isAuthenticated()")
    public String speichereProfil(
            @PathVariable String slug,
            @RequestParam(required = false) SponsorArt art,
            @RequestParam(required = false) UUID markeId,
            @RequestParam(required = false) List<UUID> marktgebiete,
            Authentication authentication,
            RedirectAttributes redirect) {
        try {
            anwendung.speichereProfil(slug, art, markeId,
                    marktgebiete == null ? Set.of() : Set.copyOf(marktgebiete), benutzerId(authentication));
            redirect.addFlashAttribute(ModelAttributeNames.ERFOLGS_MELDUNG, "sponsorart.erfolg");
        } catch (IllegalArgumentException ex) {
            redirect.addFlashAttribute(ModelAttributeNames.FEHLERMELDUNG, ex.getMessage());
        }
        return "redirect:/organisationen/" + slug + "/sponsorprofil";
    }

    @PostMapping("/organisationen/{slug}/programme")
    @PreAuthorize("isAuthenticated()")
    public String speichereTeilnahmen(
            @PathVariable String slug,
            @RequestParam(required = false) List<UUID> programmIds,
            Authentication authentication,
            RedirectAttributes redirect) {
        try {
            anwendung.speichereTeilnahmen(slug,
                    programmIds == null ? Set.of() : Set.copyOf(programmIds), benutzerId(authentication));
            redirect.addFlashAttribute(ModelAttributeNames.ERFOLGS_MELDUNG, "sponsorart.programme.erfolg");
        } catch (IllegalArgumentException ex) {
            redirect.addFlashAttribute(ModelAttributeNames.FEHLERMELDUNG, ex.getMessage());
        }
        return "redirect:/organisationen/" + slug + "/sponsorprofil";
    }

    @GetMapping("/marken/{slug}/programme")
    @PreAuthorize("isAuthenticated()")
    public String programme(
            @PathVariable String slug, Authentication authentication, Model model) {
        model.addAttribute(ModelAttributeNames.MARKEN_SLUG, slug);
        model.addAttribute(ModelAttributeNames.SPONSOR_PROGRAMME,
                anwendung.programme(slug, benutzerId(authentication)));
        model.addAttribute(ModelAttributeNames.AKTIVE_SEITE, "organisationen");
        return "sponsorart/programme";
    }

    @PostMapping("/marken/{slug}/programme")
    @PreAuthorize("isAuthenticated()")
    public String legeProgrammAn(
            @PathVariable String slug,
            @RequestParam String name,
            @RequestParam(required = false) String beschreibung,
            Authentication authentication,
            RedirectAttributes redirect) {
        try {
            anwendung.legeProgrammAn(slug, name, beschreibung, benutzerId(authentication));
            redirect.addFlashAttribute(ModelAttributeNames.ERFOLGS_MELDUNG, "sponsorart.programm.erfolg");
        } catch (IllegalArgumentException ex) {
            redirect.addFlashAttribute(ModelAttributeNames.FEHLERMELDUNG, ex.getMessage());
        }
        return "redirect:/marken/" + slug + "/programme";
    }

    @PostMapping("/marken/{slug}/programme/{programmId}/status")
    @PreAuthorize("isAuthenticated()")
    public String setzeProgrammAktiv(
            @PathVariable String slug,
            @PathVariable UUID programmId,
            @RequestParam boolean aktiv,
            Authentication authentication,
            RedirectAttributes redirect) {
        try {
            anwendung.setzeProgrammAktiv(slug, programmId, aktiv, benutzerId(authentication));
            redirect.addFlashAttribute(ModelAttributeNames.ERFOLGS_MELDUNG, "sponsorart.programm.erfolg");
        } catch (IllegalArgumentException ex) {
            redirect.addFlashAttribute(ModelAttributeNames.FEHLERMELDUNG, ex.getMessage());
        }
        return "redirect:/marken/" + slug + "/programme";
    }

    @GetMapping("/admin/marken")
    @PreAuthorize("hasRole('PLATFORM_ADMIN')")
    public String marken(Authentication authentication, Model model) {
        model.addAttribute(ModelAttributeNames.SPONSOR_MARKEN,
                anwendung.markenFuerVerwaltung(benutzerId(authentication)));
        model.addAttribute(ModelAttributeNames.AKTIVE_SEITE, "admin-marken");
        return "sponsorart/marken";
    }

    @PostMapping("/admin/marken/{markeId}/pilot-zugang")
    @PreAuthorize("hasRole('PLATFORM_ADMIN')")
    public String setzePilotZugang(
            @PathVariable UUID markeId,
            @RequestParam boolean freigeschaltet,
            Authentication authentication,
            RedirectAttributes redirect) {
        try {
            anwendung.setzePilotZugang(markeId, freigeschaltet, benutzerId(authentication));
            redirect.addFlashAttribute(ModelAttributeNames.ERFOLGS_MELDUNG, "sponsorart.erfolg");
        } catch (IllegalArgumentException ex) {
            redirect.addFlashAttribute(ModelAttributeNames.FEHLERMELDUNG, ex.getMessage());
        }
        return "redirect:/admin/marken";
    }

    @ExceptionHandler({AccessDeniedException.class, SponsorArtZugriffVerweigertException.class})
    public ResponseEntity<Void> keinZugriff() {
        return ResponseEntity.status(403).build();
    }

    private UUID benutzerId(Authentication authentication) {
        return benutzer.findeOptionalIdNachEmail(authentication.getName())
                .orElseThrow(() -> new AccessDeniedException("Das angemeldete Konto wurde nicht gefunden."));
    }
}
