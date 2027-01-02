package ch.sponsorplatz.benutzer;
import ch.sponsorplatz.shared.config.LoginBruteForceSchutz;
import ch.sponsorplatz.shared.mail.MailNachricht;
import ch.sponsorplatz.shared.mail.MailVersand;
import ch.sponsorplatz.shared.util.TokenGenerator;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;

/**
 * Service für E-Mail-Verifizierung nach Registrierung.
 */
@Service
@Transactional
public class VerifikationsService {

    private static final long TOKEN_GUELTIG_STUNDEN = 24;

    private final AppUserRepository repository;
    private final MailVersand mailService;
    private final LoginBruteForceSchutz bruteForceSchutz;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;
    private final String basisUrl;

    public VerifikationsService(AppUserRepository repository,
                                MailVersand mailService,
                                LoginBruteForceSchutz bruteForceSchutz,
                                ApplicationEventPublisher eventPublisher,
                                Clock clock,
                                @Value("${sponsorplatz.basis-url:http://localhost:8080}") String basisUrl) {
        this.repository = repository;
        this.mailService = mailService;
        this.bruteForceSchutz = bruteForceSchutz;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
        this.basisUrl = basisUrl;
    }

    /**
     * Generiert einen Verifikations-Token, setzt ihn auf dem User und sendet die Mail.
     */
    public void sendeVerifikationsMail(AppUser user) {
        String token = TokenGenerator.generiere();
        user.setVerifikationsToken(token);
        user.setTokenGueltigBis(clock.instant().plus(TOKEN_GUELTIG_STUNDEN, ChronoUnit.HOURS));
        repository.save(user);

        String link = basisUrl + "/verifizieren?token=" + token;
        sendeMail(user.getEmail(), user.getAnzeigename(), link);
    }

    /**
     * Stellt für ein aktives, unbestätigtes Konto höchstens alle fünf Minuten
     * einen neuen Bestätigungslink aus.
     */
    public void fordereVerifikationslinkErneutAn(String email) {
        if (email == null || email.isBlank()) {
            return;
        }

        String normalisierteEmail = email.trim().toLowerCase();
        repository.findeNachEmailMitSperre(normalisierteEmail)
                .filter(user -> user.isAktiv() && !user.isEmailVerifiziert())
                .ifPresent(this::stelleVerifikationslinkAusWennMoeglich);
    }

    private void stelleVerifikationslinkAusWennMoeglich(AppUser user) {
        Instant jetzt = clock.instant();
        Instant fruehesterNeuerToken = jetzt.plus(TOKEN_GUELTIG_STUNDEN, ChronoUnit.HOURS)
                .minus(5, ChronoUnit.MINUTES);
        if (user.getVerifikationsToken() != null
                && user.getTokenGueltigBis() != null
                && user.getTokenGueltigBis().isAfter(fruehesterNeuerToken)) {
            return;
        }

        String token = TokenGenerator.generiere();
        user.setVerifikationsToken(token);
        user.setTokenGueltigBis(jetzt.plus(TOKEN_GUELTIG_STUNDEN, ChronoUnit.HOURS));
        AppUser gespeichert = repository.save(user);
        String link = basisUrl + "/verifizieren?token=" + token;
        MailNachricht nachricht = MailNachricht.deutsch(
                "mail.verifikation.betreff", "mail.verifikation.text", gespeichert.getAnzeigename())
                .mitAktion("mail.action.verifikation", link);
        eventPublisher.publishEvent(new VerifikationsMailEvent(
                gespeichert.getId(), gespeichert.getEmail(), nachricht));
    }

    /**
     * Verifiziert einen Token und aktiviert die E-Mail-Adresse. Anmeldeversuche vor der
     * Bestätigung sperren das Konto danach nicht mehr.
     *
     * @throws IllegalArgumentException wenn Token unbekannt/ungültig
     * @throws IllegalStateException wenn Token abgelaufen
     */
    public void verifiziere(String token) {
        AppUser user = repository.findByVerifikationsToken(token)
                .orElseThrow(() -> new IllegalArgumentException("Verifikations-Token ist ungültig"));

        if (user.getTokenGueltigBis() == null || clock.instant().isAfter(user.getTokenGueltigBis())) {
            throw new IllegalStateException("Verifikations-Token ist abgelaufen. Bitte erneut anfordern.");
        }

        user.setEmailVerifiziert(true);
        user.setVerifikationsToken(null);
        user.setTokenGueltigBis(null);
        repository.save(user);
        bruteForceSchutz.erfolgreichenLoginRegistrieren(user.getEmail());
    }

    private void sendeMail(String empfaenger, String name, String link) {
        MailNachricht nachricht = MailNachricht.deutsch(
                "mail.verifikation.betreff", "mail.verifikation.text", name)
                .mitAktion("mail.action.verifikation", link);
        mailService.sende(empfaenger, nachricht);
    }
}

