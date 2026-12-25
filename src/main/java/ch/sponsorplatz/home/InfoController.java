package ch.sponsorplatz.home;

import ch.sponsorplatz.shared.config.ModelAttributeNames;
import ch.sponsorplatz.shared.config.OeffentlichProperties;
import org.springframework.ui.Model;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Statische Public-Pages: Impressum, Datenschutzerklärung und AGB.
 *
 * <p>Pflicht in der Schweiz (DSG) sobald die Plattform öffentlich erreichbar ist
 * und personenbezogene Daten verarbeitet werden (Login = Daten).
 */
@Controller
public class InfoController {

    private final OeffentlichProperties oeffentlichProperties;

    public InfoController(OeffentlichProperties oeffentlichProperties) {
        this.oeffentlichProperties = oeffentlichProperties;
    }

    @GetMapping("/impressum")
    public String impressum(Model model) {
        fuegeBetreiberHinzu(model);
        return "home/impressum";
    }

    @GetMapping("/datenschutz")
    public String datenschutz(Model model) {
        fuegeBetreiberHinzu(model);
        return "home/datenschutz";
    }

    @GetMapping("/agb")
    public String agb() {
        return "home/agb";
    }

    private void fuegeBetreiberHinzu(Model model) {
        model.addAttribute(ModelAttributeNames.BETREIBER,
                BetreiberView.aus(oeffentlichProperties.getBetreiber()));
    }
}
