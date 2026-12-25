package ch.sponsorplatz.anlass.adapter.in.web;

import ch.sponsorplatz.anlass.application.AnlassNichtGefundenException;
import ch.sponsorplatz.anlass.application.AnlassService;
import ch.sponsorplatz.anlass.application.AnlassVerwaltungView;
import ch.sponsorplatz.anlass.application.AnlassWettbewerbNichtMoeglichException;
import ch.sponsorplatz.organisation.AccessControl;
import ch.sponsorplatz.organisation.OrganisationService;
import ch.sponsorplatz.shared.config.ModelAttributeNames;
import jakarta.validation.Valid;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.UUID;

@Controller
public class AnlassVerwaltungController {

    private final AnlassService anlaesse;
    private final OrganisationService organisationen;
    private final AccessControl accessControl;

    public AnlassVerwaltungController(
            AnlassService anlaesse,
            OrganisationService organisationen,
            AccessControl accessControl) {
        this.anlaesse = anlaesse;
        this.organisationen = organisationen;
        this.accessControl = accessControl;
    }

    @GetMapping("/organisationen/{slug}/events/{eventId}/anlass-seite")
    @PreAuthorize("isAuthenticated()")
    public String verwalten(
            @PathVariable String slug,
            @PathVariable UUID eventId,
            Authentication auth,
            Model model) {
        var org = organisationen.findeKopfNachSlug(slug);
        AnlassVerwaltungView view = anlaesse.findeVerwaltung(org.id(), slug, eventId);
        pruefeBearbeitungsrecht(org.id(), auth);
        ladeVerwaltung(model, view, AnlassVerwaltungsForm.von(view));
        return "anlass/verwaltung";
    }

    @PostMapping("/organisationen/{slug}/events/{eventId}/anlass-seite")
    @PreAuthorize("isAuthenticated()")
    public String aktualisieren(
            @PathVariable String slug,
            @PathVariable UUID eventId,
            @Valid @ModelAttribute(ModelAttributeNames.ANLASS_VERWALTUNGSFORM) AnlassVerwaltungsForm form,
            BindingResult binding,
            Authentication auth,
            Model model) {
        var org = organisationen.findeKopfNachSlug(slug);
        AnlassVerwaltungView aktuell = anlaesse.findeVerwaltung(org.id(), slug, eventId);
        pruefeBearbeitungsrecht(org.id(), auth);
        if (binding.hasErrors()) {
            ladeVerwaltung(model, aktuell, form);
            return "anlass/verwaltung";
        }
        anlaesse.konfiguriere(
                org.id(), slug, eventId, form.isOeffentlich(), form.getAngeboteAmStand(),
                form.getEngagementId(), form.isWettbewerbAktiv());
        return "redirect:/organisationen/" + slug + "/events/" + eventId + "/anlass-seite";
    }

    @PostMapping("/organisationen/{slug}/events/{eventId}/anlass-seite/ziehung")
    @PreAuthorize("isAuthenticated()")
    public String ziehen(
            @PathVariable String slug,
            @PathVariable UUID eventId,
            Authentication auth,
            RedirectAttributes redirectAttributes) {
        var org = organisationen.findeKopfNachSlug(slug);
        anlaesse.findeVerwaltung(org.id(), slug, eventId);
        pruefeBearbeitungsrecht(org.id(), auth);
        anlaesse.zieheGewinnnummer(org.id(), eventId);
        redirectAttributes.addFlashAttribute("anlassZiehungErfolg", true);
        return "redirect:/organisationen/" + slug + "/events/" + eventId + "/anlass-seite";
    }

    @GetMapping("/organisationen/{slug}/events/{eventId}/anlass-seite/qr.png")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<byte[]> qrCode(
            @PathVariable String slug,
            @PathVariable UUID eventId,
            Authentication auth) {
        var org = organisationen.findeKopfNachSlug(slug);
        anlaesse.findeVerwaltung(org.id(), slug, eventId);
        pruefeBearbeitungsrecht(org.id(), auth);
        byte[] png = anlaesse.qrCode(org.id(), eventId);
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("anlass-qr.png").build().toString())
                .body(png);
    }

    @ExceptionHandler(AnlassNichtGefundenException.class)
    public ModelAndView nichtGefunden() {
        ModelAndView ansicht = new ModelAndView("anlass/fehler");
        ansicht.addObject("anlassFehler", "anlass.fehler.nichtGefunden");
        ansicht.setStatus(HttpStatus.NOT_FOUND);
        return ansicht;
    }

    @ExceptionHandler(AnlassWettbewerbNichtMoeglichException.class)
    public ModelAndView ziehungNichtMoeglich(AnlassWettbewerbNichtMoeglichException exception) {
        ModelAndView ansicht = new ModelAndView("anlass/fehler");
        ansicht.addObject("anlassFehlerText", exception.getMessage());
        ansicht.setStatus(HttpStatus.CONFLICT);
        return ansicht;
    }

    private void pruefeBearbeitungsrecht(UUID orgId, Authentication auth) {
        if (!accessControl.kannOrgEditieren(orgId, auth)) {
            throw new AccessDeniedException("Keine Bearbeitungsberechtigung für diese Organisation.");
        }
    }

    private void ladeVerwaltung(Model model, AnlassVerwaltungView view, AnlassVerwaltungsForm form) {
        model.addAttribute(ModelAttributeNames.ANLASS_VERWALTUNGS_VIEW, view);
        model.addAttribute(ModelAttributeNames.ANLASS_VERWALTUNGSFORM, form);
        model.addAttribute(ModelAttributeNames.AKTIVE_SEITE, "events");
    }
}
