package ch.sponsorplatz.engagement.adapter.in.web;

import ch.sponsorplatz.engagement.application.EngagementSchaufensterDienst;
import ch.sponsorplatz.shared.exception.NotFoundException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/regionen/{code}/schaufenster")
public class RegionSchaufensterController {

    private final EngagementSchaufensterDienst schaufenster;

    public RegionSchaufensterController(EngagementSchaufensterDienst schaufenster) {
        this.schaufenster = schaufenster;
    }

    @GetMapping
    public String anzeigen(@PathVariable String code, Model model) {
        model.addAttribute("schaufenster", schaufenster.findeRegion(code)
                .orElseThrow(() -> new NotFoundException("Region nicht gefunden.")));
        return "engagement/region-schaufenster";
    }
}
