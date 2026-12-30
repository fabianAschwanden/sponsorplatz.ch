package ch.sponsorplatz.benutzer;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class VerifikationsController {

    private final VerifikationsService verifikationsService;

    public VerifikationsController(VerifikationsService verifikationsService) {
        this.verifikationsService = verifikationsService;
    }

    @GetMapping("/verifizieren")
    public String verifiziere(@RequestParam(required = false) String token, Model model) {
        if (token == null || token.isBlank()) {
            return "benutzer/verifizierung";
        }
        if (token.indexOf('\0') >= 0) {
            model.addAttribute("erfolg", false);
            model.addAttribute("fehlermeldungKey", "verifizierung.fehlerUngueltig");
            return "benutzer/verifizierung";
        }

        try {
            verifikationsService.verifiziere(token);
            model.addAttribute("erfolg", true);
        } catch (IllegalArgumentException ex) {
            model.addAttribute("erfolg", false);
            model.addAttribute("fehlermeldungKey", "verifizierung.fehlerUngueltig");
        } catch (IllegalStateException ex) {
            model.addAttribute("erfolg", false);
            model.addAttribute("fehlermeldungKey", "verifizierung.fehlerAbgelaufen");
        }
        return "benutzer/verifizierung";
    }

    @PostMapping("/verifizieren")
    public String fordereVerifikationslinkErneutAn(
            @RequestParam(required = false) String email,
            Model model) {
        if (email == null || email.indexOf('\0') < 0) {
            verifikationsService.fordereVerifikationslinkErneutAn(email);
        }
        model.addAttribute("anfrageGesendet", true);
        return "benutzer/verifizierung";
    }
}

