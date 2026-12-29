package ch.sponsorplatz.benutzer;

import ch.sponsorplatz.shared.config.LoginBruteForceSchutz;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import jakarta.servlet.http.HttpServletResponse;

/**
 * Zweiter Login-Schritt: TOTP- oder Backup-Code-Eingabe nach erfolgreicher
 * Passwort-Authentifizierung ({@link TwoFaAuthenticationSuccessHandler}).
 *
 * <ul>
 *   <li>GET  {@code /login/2fa} — Formular (Redirect /login wenn kein Pending-Auth)</li>
 *   <li>POST {@code /login/2fa} — verify Code; bei Erfolg Auth installieren + Redirect /dashboard.
 *       Bei Fehler wird der Konto-Zähler aktualisiert; bei 5 Fehlversuchen Session invalidate +
 *       Redirect /login?error=2fa_locked.</li>
 * </ul>
 *
 * <p>Spec: {@code docs/bestand/specs/AUTH_2FA_TOTP.md} Slice B. Tests AUTH-2FA-10..11.
 */
@Controller
@RequestMapping("/login/2fa")
public class TwoFaLoginController {

    private static final Logger log = LoggerFactory.getLogger(TwoFaLoginController.class);
    private static final int MAX_FAILURES = 5;

    private final TwoFaService twoFaService;
    private final TwoFaLoginSession loginSession;
    private final LoginBruteForceSchutz bruteForceSchutz;

    public TwoFaLoginController(TwoFaService twoFaService,
                                TwoFaLoginSession loginSession,
                                LoginBruteForceSchutz bruteForceSchutz) {
        this.twoFaService = twoFaService;
        this.loginSession = loginSession;
        this.bruteForceSchutz = bruteForceSchutz;
    }

    @GetMapping
    public String formular(HttpSession session, Model model) {
        Authentication pending = (Authentication) session.getAttribute(
                TwoFaAuthenticationSuccessHandler.SESSION_PENDING_AUTH);
        if (pending == null) {
            return "redirect:/login";
        }
        if (!twoFaService.kontoIstAktiv(pending.getName())) {
            session.invalidate();
            return "redirect:/login?error";
        }
        model.addAttribute("verbleibend",
                bruteForceSchutz.verbleibendeZweiterFaktorVersuche(pending.getName()));
        return "benutzer/2fa-login";
    }

    @PostMapping
    public String verifizieren(@RequestParam String code,
                               HttpServletRequest request,
                               HttpServletResponse response,
                               HttpSession session) {
        Authentication pending = (Authentication) session.getAttribute(
                TwoFaAuthenticationSuccessHandler.SESSION_PENDING_AUTH);
        if (pending == null) {
            return "redirect:/login";
        }
        String email = pending.getName();
        if (!twoFaService.kontoIstAktiv(email)) {
            session.invalidate();
            return "redirect:/login?error";
        }
        var reservierterVersuch = bruteForceSchutz.zweitenFaktorVersuchReservieren(email);
        if (reservierterVersuch.isEmpty()) {
            return sperreAnmeldung(session);
        }
        LoginBruteForceSchutz.ZweiterFaktorVersuch versuch = reservierterVersuch.orElseThrow();

        try {
            TwoFaService.LoginVerifyResult ergebnis =
                    twoFaService.verifyForLogin(email, code, versuch.versuchNummer());

            if (ergebnis.kontoGesperrt()) {
                session.invalidate();
                return "redirect:/login?error";
            }
            if (!ergebnis.matched()) {
                int kontoVersuch = bruteForceSchutz.zweitenFaktorFehlversuchAbschliessen(versuch);
                if (bruteForceSchutz.istZweiterFaktorGesperrt(email) > 0) {
                    if (kontoVersuch == MAX_FAILURES) {
                        twoFaService.protokolliereLockout(email);
                    }
                    return sperreAnmeldung(session);
                }
                return "redirect:/login/2fa?error";
            }

            if (!bruteForceSchutz.zweitenFaktorErfolgAbschliessen(versuch)) {
                return sperreAnmeldung(session);
            }
            // 2FA bestanden — Authentication in den SecurityContext + die Session
            // installieren (Folge-Requests sind dann authentisch).
            loginSession.installAuthentication(pending, request, response);
            if (!twoFaService.kontoIstAktiv(email)) {
                loginSession.beendeSitzung(request);
                return "redirect:/login?error";
            }

            session.removeAttribute(TwoFaAuthenticationSuccessHandler.SESSION_PENDING_AUTH);
            session.removeAttribute(TwoFaAuthenticationSuccessHandler.SESSION_FAIL_COUNTER);
            log.debug("2FA-Login OK (backup={})", ergebnis.backupCodeGenutzt());
            return "redirect:/dashboard";
        } finally {
            bruteForceSchutz.zweitenFaktorVersuchAbbrechen(versuch);
        }
    }

    private String sperreAnmeldung(HttpSession session) {
        log.warn("2FA-Lockout nach {} Fehlversuchen — Session-Invalidate", MAX_FAILURES);
        session.invalidate();
        return "redirect:/login?error=2fa_locked";
    }
}
