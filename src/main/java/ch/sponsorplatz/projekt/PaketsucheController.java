package ch.sponsorplatz.projekt;

import ch.sponsorplatz.organisation.VereinsSportart;
import ch.sponsorplatz.shared.config.ModelAttributeNames;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

@Controller
public class PaketsucheController {

    private final PaketsucheService paketsuche;

    public PaketsucheController(PaketsucheService paketsuche) {
        this.paketsuche = paketsuche;
    }

    @GetMapping("/paketsuche")
    public String suche(
            Authentication authentication,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String region,
            @RequestParam(required = false) VereinsSportart sportart,
            @RequestParam(required = false, name = "aktivierbar") List<String> aktivierbar,
            @RequestParam(defaultValue = "0") int seite,
            Model model) {
        boolean nurAktivierbare = aktivierbar == null || aktivierbar.contains("true");
        model.addAttribute(ModelAttributeNames.PAKETSUCHE_SEITE,
                paketsuche.suche(authentication.getName(), q, region, sportart, nurAktivierbare, seite));
        model.addAttribute(ModelAttributeNames.AKTIVE_SEITE, "marktplatz");
        return "projekt/paketsuche";
    }
}
