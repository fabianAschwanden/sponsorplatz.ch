package ch.sponsorplatz.projekt;

import ch.sponsorplatz.organisation.AccessControl;
import ch.sponsorplatz.organisation.OrganisationService;
import ch.sponsorplatz.shared.config.ModelAttributeNames;
import ch.sponsorplatz.shared.exception.NotFoundException;
import jakarta.validation.Valid;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.UUID;

@Controller
@RequestMapping("/organisationen/{slug}/events")
public class EventController {

    private final EventService eventService;
    private final OrganisationService organisationService;
    private final AccessControl accessControl;
    private final MedienAssetService medienAssetService;

    public EventController(EventService eventService,
                           OrganisationService organisationService,
                           AccessControl accessControl,
                           MedienAssetService medienAssetService) {
        this.eventService = eventService;
        this.organisationService = organisationService;
        this.accessControl = accessControl;
        this.medienAssetService = medienAssetService;
    }

    @GetMapping
    public String liste(@PathVariable String slug, Authentication auth, Model model) {
        if (!accessControl.kannOrgSehenNachSlug(slug, auth)) {
            throw new NotFoundException("Organisation nicht gefunden.");
        }
        model.addAttribute("kannBearbeiten", accessControl.kannOrgEditieren(
                organisationService.findeIdNachSlug(slug), auth));
        model.addAttribute("eventForm", new EventFormDto());
        return ladeListenDaten(slug, auth, model);
    }

    @GetMapping("/{eventId}/bearbeiten")
    public String bearbeiten(@PathVariable String slug, @PathVariable UUID eventId,
                             Authentication auth, Model model) {
        UUID orgId = pruefeEditRecht(slug, auth);
        EventView event = eventService.findeViewNachOrgUndId(orgId, eventId);
        model.addAttribute("bearbeitenEventId", eventId);
        model.addAttribute("eventForm", EventFormDto.von(event));
        ladeEventBildUrl(eventId, model);
        ladeListenDaten(slug, auth, model);
        return "projekt/event-liste";
    }

    @PostMapping("/{eventId}/bild")
    public String bildAendern(@PathVariable String slug,
                              @PathVariable UUID eventId,
                              @RequestParam(value = "datei", required = false) MultipartFile datei,
                              @RequestParam(value = "entfernen", defaultValue = "false") boolean entfernen,
                              Authentication auth,
                              RedirectAttributes redirectAttributes) {
        UUID orgId = pruefeEditRecht(slug, auth);
        eventService.findeViewNachOrgUndId(orgId, eventId);
        String bearbeiten = "redirect:/organisationen/" + slug + "/events/" + eventId + "/bearbeiten";
        if (entfernen) {
            eventService.loescheBild(orgId, eventId);
            redirectAttributes.addFlashAttribute(
                    ModelAttributeNames.ERFOLGS_MELDUNG, "eventBild.erfolg.entfernt");
            return bearbeiten;
        }
        try {
            eventService.speichereBild(orgId, eventId, datei);
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute(ModelAttributeNames.FEHLERMELDUNG, "eventBild.fehler");
            return bearbeiten;
        }
        redirectAttributes.addFlashAttribute(
                ModelAttributeNames.ERFOLGS_MELDUNG, "eventBild.erfolg.gespeichert");
        return bearbeiten;
    }

    @PostMapping("/speichern")
    public String erstellen(@PathVariable String slug,
                            @Valid @ModelAttribute("eventForm") EventFormDto formular,
                            BindingResult bindingResult,
                            Authentication auth,
                            Model model) {
        UUID orgId = pruefeEditRecht(slug, auth);
        if (bindingResult.hasErrors()) {
            ladeListenDaten(slug, auth, model);
            return "projekt/event-liste";
        }
        eventService.erstelle(orgId, formular.getName(), null, formular.getOrt(),
                formular.getDatum(), null, null);
        return "redirect:/organisationen/" + slug + "/events";
    }

    @PostMapping("/{eventId}/speichern")
    public String aktualisieren(@PathVariable String slug,
                                @PathVariable UUID eventId,
                                @Valid @ModelAttribute("eventForm") EventFormDto formular,
                                BindingResult bindingResult,
                                Authentication auth,
                                Model model) {
        UUID orgId = pruefeEditRecht(slug, auth);
        if (bindingResult.hasErrors()) {
            model.addAttribute("bearbeitenEventId", eventId);
            ladeEventBildUrl(eventId, model);
            ladeListenDaten(slug, auth, model);
            return "projekt/event-liste";
        }
        eventService.aktualisiere(orgId, eventId, formular.getName(), null, formular.getOrt(),
                formular.getDatum(), null, null);
        return "redirect:/organisationen/" + slug + "/events";
    }

    @GetMapping("/{eventId}/loeschen")
    public String bestaetigeLoeschen(@PathVariable String slug, @PathVariable UUID eventId,
                                     Authentication auth, Model model) {
        UUID orgId = pruefeEditRecht(slug, auth);
        model.addAttribute("orgSlug", slug);
        model.addAttribute("orgName", organisationService.findeKopfNachSlug(slug).name());
        model.addAttribute("event", eventService.findeViewNachOrgUndId(orgId, eventId));
        return "projekt/event-loeschen";
    }

    @PostMapping("/{eventId}/loeschen")
    public String loeschen(@PathVariable String slug,
                           @PathVariable UUID eventId,
                           Authentication auth) {
        UUID orgId = pruefeEditRecht(slug, auth);
        eventService.loesche(orgId, eventId);
        return "redirect:/organisationen/" + slug + "/events";
    }

    private String ladeListenDaten(String slug, Authentication auth, Model model) {
        OrganisationService.OrgKopf kopf = organisationService.findeKopfNachSlug(slug);
        model.addAttribute(ModelAttributeNames.AKTIVE_SEITE, "events");
        model.addAttribute("orgSlug", slug);
        model.addAttribute("orgName", kopf.name());
        model.addAttribute("events", eventService.findeViewsNachOrg(kopf.id()));
        model.addAttribute("kannBearbeiten", accessControl.kannOrgEditieren(kopf.id(), auth));
        return "projekt/event-liste";
    }

    private void ladeEventBildUrl(UUID eventId, Model model) {
        model.addAttribute(ModelAttributeNames.EVENT_BILD_URL,
                medienAssetService.findeCoverUrl(EntityTyp.EVENT, eventId).orElse(null));
    }

    private UUID pruefeEditRecht(String slug, Authentication auth) {
        UUID orgId = organisationService.findeIdNachSlug(slug);
        if (!accessControl.kannOrgEditieren(orgId, auth)) {
            throw new AccessDeniedException("Keine Bearbeitungsberechtigung für diese Organisation.");
        }
        return orgId;
    }
}
