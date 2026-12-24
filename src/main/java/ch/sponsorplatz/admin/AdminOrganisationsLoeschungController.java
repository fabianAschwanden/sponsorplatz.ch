package ch.sponsorplatz.admin;

import ch.sponsorplatz.organisation.OrganisationsLoeschauftragBereitsBearbeitetException;
import ch.sponsorplatz.organisation.OrganisationsLoeschauftragService;
import ch.sponsorplatz.shared.config.ModelAttributeNames;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.UUID;

@Controller
@RequestMapping("/admin/organisations-loeschungen")
@PreAuthorize("hasRole('PLATFORM_ADMIN')")
public class AdminOrganisationsLoeschungController {

    private final OrganisationsLoeschauftragService loeschauftragService;

    public AdminOrganisationsLoeschungController(
            OrganisationsLoeschauftragService loeschauftragService) {
        this.loeschauftragService = loeschauftragService;
    }

    @GetMapping
    public String liste(Model model) {
        model.addAttribute(ModelAttributeNames.AKTIVE_SEITE, "admin");
        model.addAttribute("loeschauftraege", loeschauftragService.offeneAuftraege());
        return "admin/organisations-loeschungen";
    }

    @PostMapping("/{id}/ausfuehren")
    public String ausfuehren(@PathVariable UUID id, RedirectAttributes redirect) {
        try {
            loeschauftragService.fuehreAus(id);
        } catch (OrganisationsLoeschauftragBereitsBearbeitetException e) {
            redirect.addFlashAttribute("fehlermeldungKey", "admin.orgLoeschung.bereitsBearbeitet");
            return "redirect:/admin/organisations-loeschungen";
        }
        redirect.addFlashAttribute(ModelAttributeNames.ERFOLGS_MELDUNG,
                "Die Organisationsdaten wurden gelöscht und pseudonymisiert.");
        return "redirect:/admin/organisations-loeschungen";
    }
}
