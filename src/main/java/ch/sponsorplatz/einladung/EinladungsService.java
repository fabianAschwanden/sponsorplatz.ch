package ch.sponsorplatz.einladung;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import java.util.regex.Pattern;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ch.sponsorplatz.benutzer.AppUser;
import ch.sponsorplatz.benutzer.AppUserRepository;
import ch.sponsorplatz.organisation.MitgliedschaftService;
import ch.sponsorplatz.organisation.Organisation;
import ch.sponsorplatz.organisation.OrganisationRepository;
import ch.sponsorplatz.organisation.Rolle;
import ch.sponsorplatz.shared.exception.BenutzerNichtRegistriertException;
import ch.sponsorplatz.shared.util.TokenGenerator;

/**
 * Service für den Mitglieder-Einladungs-Flow.
 *
 * <p>
 * Der Mail-Versand selbst läuft NICHT mehr in dieser Service-Methode, sondern
 * im {@link EinladungsMailListener} via
 * {@code @TransactionalEventListener(AFTER_COMMIT)}.
 * Damit kann eine Mail-Failure nicht den DB-State korrumpieren (H4-Fix):
 * der Service publiziert {@link EinladungErstelltEvent}, Spring stellt das
 * Event
 * erst nach erfolgreichem Tx-Commit zu.
 * </p>
 */
@Service
@Transactional
public class EinladungsService implements ch.sponsorplatz.organisation.MitgliedEinladung {

    private static final long TOKEN_GUELTIG_TAGE = 7;

    /**
     * Vereinfachter RFC-5322-Check. Akzeptiert die meisten gültigen E-Mails und
     * blockt
     * offensichtlichen Müll (kein „@", fehlende TLD, Leerzeichen, doppelte „@"
     * usw.).
     * Bewusst nicht der Hibernate-{@code @Email}-Validator, weil EinladungsService
     * keinen
     * Form-DTO-Wrapper hat — Defense in depth direkt am Service-Eingang.
     */
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    private final EinladungRepository einladungRepository;
    private final AppUserRepository appUserRepository;
    private final OrganisationRepository organisationRepository;
    private final MitgliedschaftService mitgliedschaftService;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    public EinladungsService(EinladungRepository einladungRepository,
            AppUserRepository appUserRepository,
            OrganisationRepository organisationRepository,
            MitgliedschaftService mitgliedschaftService,
            ApplicationEventPublisher eventPublisher,
            Clock clock) {
        this.einladungRepository = einladungRepository;
        this.appUserRepository = appUserRepository;
        this.organisationRepository = organisationRepository;
        this.mitgliedschaftService = mitgliedschaftService;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
    }

    /**
     * Erstellt eine Einladung und publiziert ein {@link EinladungErstelltEvent}.
     * Die Mail wird vom Listener nach AFTER_COMMIT versendet.
     *
     * @throws IllegalArgumentException bei ungültiger E-Mail oder wenn bereits
     *                                  eingeladen
     */
    @Override
    public void erstelleEinladung(UUID orgId, String email, Rolle rolle, UUID eingeladenVonId) {
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("E-Mail darf nicht leer sein");
        }
        String normalisiert = email.trim().toLowerCase();
        if (!EMAIL_PATTERN.matcher(normalisiert).matches()) {
            throw new IllegalArgumentException("E-Mail-Format ist ungültig: " + email);
        }

        Organisation org = organisationRepository.findById(orgId)
                .orElseThrow(() -> new IllegalArgumentException("Organisation nicht gefunden"));
        AppUser eingeladenVon = appUserRepository.findById(eingeladenVonId)
                .orElseThrow(() -> new IllegalArgumentException("Einladender User nicht gefunden"));

        // M2: existierende Einladung berücksichtigen — abgelaufene löschen + neu
        // erlauben,
        // gültige weiterhin blocken (sonst könnte ein Editor unbegrenzt Mails
        // triggern).
        Instant jetzt = clock.instant();
        einladungRepository.findByOrgIdAndEmail(orgId, normalisiert).ifPresent(existing -> {
            if (!jetzt.isBefore(existing.getGueltigBis())) {
                einladungRepository.delete(existing);
            } else {
                throw new IllegalArgumentException("Es existiert bereits eine gültige Einladung für diese E-Mail");
            }
        });

        String token = TokenGenerator.generiere();

        Einladung einladung = new Einladung();
        einladung.setOrg(org);
        einladung.setEmail(normalisiert);
        einladung.setRolle(rolle);
        einladung.setToken(token);
        einladung.setEingeladenVon(eingeladenVon);
        einladung.setGueltigBis(jetzt.plus(TOKEN_GUELTIG_TAGE, ChronoUnit.DAYS));

        Einladung gespeichert = einladungRepository.save(einladung);

        eventPublisher.publishEvent(new EinladungErstelltEvent(
                gespeichert.getId(), token, normalisiert, org.getName(), eingeladenVon.getAnzeigename(), rolle));
    }

    public void sendeErneut(UUID orgId, String email, UUID eingeladenVonId) {
        String normalisiert = normalisiereUndPruefeEmail(email);
        Organisation org = organisationRepository.findById(orgId)
                .orElseThrow(() -> new IllegalArgumentException("Organisation nicht gefunden"));
        AppUser eingeladenVon = appUserRepository.findById(eingeladenVonId)
                .orElseThrow(() -> new IllegalArgumentException("Einladender User nicht gefunden"));
        Einladung einladung = einladungRepository.findByOrgIdAndEmail(orgId, normalisiert)
                .orElseThrow(() -> new IllegalArgumentException("Einladung wurde nicht gefunden."));
        if (einladung.getAngenommenAm() != null) {
            throw new IllegalStateException("Die Einladung wurde bereits angenommen.");
        }

        String token = TokenGenerator.generiere();
        einladung.setToken(token);
        einladung.setGueltigBis(clock.instant().plus(TOKEN_GUELTIG_TAGE, ChronoUnit.DAYS));
        einladung.setEingeladenVon(eingeladenVon);
        Einladung gespeichert = einladungRepository.save(einladung);
        eventPublisher.publishEvent(new EinladungErstelltEvent(
                gespeichert.getId(), token, normalisiert, org.getName(), eingeladenVon.getAnzeigename(),
                einladung.getRolle()));
    }

    /**
     * Lädt eine Vorschau der Einladung — nur lesend, keine State-Änderung.
     * Wird auf dem GET-Endpunkt verwendet, um Outlook-/Slack-Crawler nicht
     * versehentlich die Einladung konsumieren zu lassen (K3-Fix).
     *
     * @throws IllegalArgumentException bei unbekanntem Token
     * @throws IllegalStateException    bei abgelaufenem Token
     */
    @Transactional(readOnly = true)
    public EinladungVorschauView ladeVorschau(String token) {
        Einladung einladung = pruefeUndLade(token);
        return EinladungVorschauView.von(einladung);
    }

    /**
     * Offene, noch gültige Einladungen für eine E-Mail. Wird vom Dashboard
     * verwendet, damit frisch registrierte User ihre Einladung(en) ohne
     * Rückgriff auf die Mail mit einem Klick annehmen können.
     */
    @Transactional(readOnly = true)
    public java.util.List<EinladungVorschauView> findeOffeneFuerEmail(String email) {
        if (email == null || email.isBlank()) {
            return java.util.List.of();
        }
        String normalisiert = email.trim().toLowerCase();
        Instant jetzt = clock.instant();
        return einladungRepository
                .findByEmailAndAngenommenAmIsNullOrderByCreatedAtDesc(normalisiert)
                .stream()
                .filter(e -> e.getGueltigBis().isAfter(jetzt))
                .map(EinladungVorschauView::von)
                .toList();
    }

    /**
     * Nimmt eine Einladung an. Erstellt die Mitgliedschaft und markiert die
     * Einladung
     * als angenommen (M4-Fix: idempotent — wiederholte Klicks auf denselben Token
     * geben kein 400, sondern werden stillschweigend akzeptiert, solange der Token
     * noch nicht durch den Cleanup-Job entfernt wurde).
     *
     * @throws IllegalArgumentException bei unbekanntem Token
     * @throws IllegalStateException    bei abgelaufenem Token oder wenn der User
     *                                  noch nicht registriert ist
     */
    public void nimmAn(String token) {
        Einladung einladung = pruefeUndLade(token);

        // M4: bereits angenommen → idempotent OK, keine doppelte Mitgliedschaft
        if (einladung.getAngenommenAm() != null) {
            return;
        }

        // User muss bereits registriert sein mit dieser E-Mail
        AppUser user = appUserRepository.findByEmail(einladung.getEmail())
                .orElseThrow(() -> new BenutzerNichtRegistriertException(einladung.getEmail()));

        mitgliedschaftService.fuegeHinzu(
                einladung.getOrg().getId(),
                user.getId(),
                einladung.getRolle(),
                einladung.getEingeladenVon().getId());

        einladung.setAngenommenAm(clock.instant());
        einladungRepository.save(einladung);
    }

    /**
     * Lädt die Einladung und validiert Existenz + Ablauf. Wird sowohl von
     * {@link #ladeVorschau} (read-only) als auch von {@link #nimmAn} verwendet,
     * damit beide Pfade konsistent prüfen.
     */
    private Einladung pruefeUndLade(String token) {
        Einladung einladung = einladungRepository.findByToken(token)
                .orElseThrow(() -> new IllegalArgumentException("Einladungs-Token ist ungültig"));
        if (!clock.instant().isBefore(einladung.getGueltigBis())) {
            throw new IllegalStateException("Einladungs-Token ist abgelaufen");
        }
        return einladung;
    }

    private String normalisiereUndPruefeEmail(String email) {
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("E-Mail darf nicht leer sein");
        }
        String normalisiert = email.trim().toLowerCase();
        if (!EMAIL_PATTERN.matcher(normalisiert).matches()) {
            throw new IllegalArgumentException("E-Mail-Format ist ungültig: " + email);
        }
        return normalisiert;
    }

}
