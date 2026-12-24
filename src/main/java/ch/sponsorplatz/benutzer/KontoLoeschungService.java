package ch.sponsorplatz.benutzer;

import ch.sponsorplatz.benutzer.application.KontoLoeschungBeitrag;
import ch.sponsorplatz.benutzer.application.KontoLoeschungBestaetigungException;
import ch.sponsorplatz.benutzer.oidc.SponsorplatzOidcUserService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class KontoLoeschungService {

    private final AppUserRepository benutzer;
    private final FederierteIdentitaetRepository identitaeten;
    private final PasswordEncoder passwortEncoder;
    private final SessionRegistry sessionRegistry;
    private final JdbcTemplate jdbcTemplate;
    private final List<KontoLoeschungBeitrag> beitraege;

    public KontoLoeschungService(
            AppUserRepository benutzer,
            FederierteIdentitaetRepository identitaeten,
            PasswordEncoder passwortEncoder,
            SessionRegistry sessionRegistry,
            JdbcTemplate jdbcTemplate,
            List<KontoLoeschungBeitrag> beitraege) {
        this.benutzer = benutzer;
        this.identitaeten = identitaeten;
        this.passwortEncoder = passwortEncoder;
        this.sessionRegistry = sessionRegistry;
        this.jdbcTemplate = jdbcTemplate;
        this.beitraege = beitraege;
    }

    public void loescheKonto(UUID userId, String passwort) {
        loescheKonto(userId, passwort, null);
    }

    public void loescheKonto(UUID userId, String passwort, String emailBestaetigung) {
        AppUser user = benutzer.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Konto nicht gefunden."));
        if (istOidcKonto(user)) {
            if (emailBestaetigung == null || !emailBestaetigung.trim().equalsIgnoreCase(user.getEmail())) {
                throw new KontoLoeschungBestaetigungException();
            }
        } else if (passwort == null || !passwortEncoder.matches(passwort, user.getPasswortHash())) {
            throw new KontoLoeschungBestaetigungException();
        }

        for (KontoLoeschungBeitrag beitrag : beitraege) {
            beitrag.pruefe(userId);
        }
        String email = user.getEmail();
        String anzeigename = user.getAnzeigename();
        beendeSitzungen(email);
        for (KontoLoeschungBeitrag beitrag : beitraege) {
            beitrag.pseudonymisiere(userId, email, anzeigename);
        }

        identitaeten.deleteAll(identitaeten.findByUserId(userId));
        jdbcTemplate.update("DELETE FROM benachrichtigung WHERE empfaenger_id = ?", userId);

        user.setEmail("geloescht+" + userId + "@invalid.invalid");
        user.setAnzeigename(KontoLoeschungRegel.PLATZHALTER);
        user.setPasswortHash(passwortEncoder.encode(UUID.randomUUID().toString()));
        user.setAktiv(false);
        user.setEmailVerifiziert(false);
        user.setOnboardingGesehen(false);
        user.setVerifikationsToken(null);
        user.setTokenGueltigBis(null);
        user.setResetToken(null);
        user.setResetTokenGueltigBis(null);
        user.setTotpSecret(null);
        user.setTotpAktiviertAm(null);
        user.setTotpBackupCodesHashed(null);
        user.setProfilbildId(null);
        user.setSprache(null);
        user.setTelefon(null);
        user.setBio(null);
        user.setOrt(null);
        user.setWebsiteUrl(null);
        user.setPositionTitel(null);
        user.setPlatformRolle(null);
        benutzer.save(user);
    }

    public boolean istOidcKonto(UUID userId) {
        AppUser user = benutzer.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Konto nicht gefunden."));
        return istOidcKonto(user);
    }

    private boolean istOidcKonto(AppUser user) {
        return SponsorplatzOidcUserService.OIDC_ONLY_PASSWORT_MARKER.equals(user.getPasswortHash());
    }

    private void beendeSitzungen(String email) {
        for (Object principal : sessionRegistry.getAllPrincipals()) {
            String sitzungsEmail = switch (principal) {
                case UserDetails details -> details.getUsername();
                case OAuth2User oauth2User -> oauth2User.getAttribute("email");
                default -> null;
            };
            if (sitzungsEmail != null && sitzungsEmail.equalsIgnoreCase(email)) {
                for (SessionInformation sitzung : sessionRegistry.getAllSessions(principal, false)) {
                    sitzung.expireNow();
                }
            }
        }
    }

}
