package ch.sponsorplatz.pilotanfrage.application;

import ch.sponsorplatz.pilotanfrage.domain.PilotEinladung;
import ch.sponsorplatz.pilotanfrage.domain.PilotEinladungStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class PilotEinladungService {

    private static final long GUELTIG_TAGE = 30;
    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    private final PilotEinladungAblage ablage;
    private final PilotEinladungSponsorPort sponsorPort;
    private final PilotEinladungTokenPort tokenPort;
    private final PilotEinladungEreignisPort ereignisPort;
    private final PilotAnfrageEinladungPort anfrageEinladungPort;
    private final Clock clock;
    private final PilotEinladungEinstellungen einstellungen;

    public PilotEinladungService(
            PilotEinladungAblage ablage,
            PilotEinladungSponsorPort sponsorPort,
            PilotEinladungTokenPort tokenPort,
            PilotEinladungEreignisPort ereignisPort,
            PilotAnfrageEinladungPort anfrageEinladungPort,
            Clock clock,
            PilotEinladungEinstellungen einstellungen) {
        this.ablage = ablage;
        this.sponsorPort = sponsorPort;
        this.tokenPort = tokenPort;
        this.ereignisPort = ereignisPort;
        this.anfrageEinladungPort = anfrageEinladungPort;
        this.clock = clock;
        this.einstellungen = einstellungen;
    }

    @Transactional
    public void erstelle(UUID sponsorOrganisationId, String benutzerEmail, PilotEinladungEingabe eingabe) {
        PilotEinladungSponsor sponsor =
                sponsorPort.ladeGeprueftenMitEditrecht(sponsorOrganisationId, benutzerEmail);
        String email = normalisiereEmail(eingabe.email());
        String vereinsName = erforderlicherText(eingabe.vereinsName(), 150, "Bitte gebt den Vereinsnamen an.");
        String nachricht = optionalerText(eingabe.nachricht(), 300);
        Instant jetzt = clock.instant();

        ablage.bereinigeAbgelaufene(jetzt);
        Instant tagesanfang = jetzt.atZone(ZoneOffset.UTC).toLocalDate()
                .atStartOfDay(ZoneOffset.UTC).toInstant();
        long anzahlHeute = ablage.sperreSponsorUndZaehleSeit(sponsorOrganisationId, tagesanfang);
        if (PilotEinladung.tageslimitErreicht(anzahlHeute, einstellungen.tageslimit())) {
            throw new PilotEinladungTageslimitException();
        }
        if (ablage.hatOffeneEinladung(sponsorOrganisationId, email)) {
            throw new PilotEinladungDoppeltException();
        }

        PilotEinladungToken token = tokenPort.erzeuge();
        UUID einladungId = UUID.randomUUID();
        PilotEinladung einladung = new PilotEinladung(
                einladungId, sponsorOrganisationId, vereinsName, email, nachricht,
                token.hash(), jetzt, jetzt.plus(GUELTIG_TAGE, ChronoUnit.DAYS),
                PilotEinladungStatus.OFFEN, null);
        ablage.speichere(einladung);
        ereignisPort.publiziere(new PilotEinladungMailEvent(
                einladungId, email, vereinsName, sponsor.name(), token.klartext()));
    }

    @Transactional
    public List<PilotEinladungView> findeAlle(UUID sponsorOrganisationId, String benutzerEmail) {
        pruefeSponsor(sponsorOrganisationId, benutzerEmail);
        ablage.bereinigeAbgelaufene(clock.instant());
        Instant jetzt = clock.instant();
        return ablage.findeAlleFuerSponsor(sponsorOrganisationId).stream()
                .map(einladung -> new PilotEinladungView(
                        einladung.id(), einladung.vereinsName(), einladung.nachricht(),
                        einladung.erstelltAm(), einladung.gueltigBis(),
                        einladung.status() == PilotEinladungStatus.OFFEN && !jetzt.isBefore(einladung.gueltigBis())
                                ? PilotEinladungStatus.ABGELAUFEN : einladung.status()))
                .toList();
    }

    @Transactional
    public boolean zieheZurueck(UUID sponsorOrganisationId, String benutzerEmail, UUID einladungId) {
        pruefeSponsor(sponsorOrganisationId, benutzerEmail);
        ablage.bereinigeAbgelaufene(clock.instant());
        PilotEinladung einladung = ablage.findeNachIdFuerUpdate(einladungId)
                .filter(e -> e.sponsorOrganisationId().equals(sponsorOrganisationId))
                .orElseThrow(() -> new PilotEinladungZugriffVerweigertException());
        if (!einladung.istOffen(clock.instant())) {
            return false;
        }
        ablage.speichere(einladung.zieheZurueck());
        return true;
    }

    @Transactional
    public void bereinigeAbgelaufene() {
        ablage.bereinigeAbgelaufene(clock.instant());
    }

    @Transactional
    public PilotEinladungFormView ladeFormular(String token) {
        if (token == null || token.isBlank()) {
            return PilotEinladungFormView.ungueltig();
        }
        Instant jetzt = clock.instant();
        var bezug = anfrageEinladungPort.findeFuerToken(token, jetzt);
        if (bezug.isEmpty()) {
            return PilotEinladungFormView.ungueltig();
        }
        return ablage.findeNachIdFuerUpdate(bezug.get().einladungId())
                .filter(e -> e.istOffen(jetzt))
                .map(e -> new PilotEinladungFormView(
                        true, token, e.vereinsName(), e.email(), bezug.get().sponsorName(), e.nachricht()))
                .orElseGet(PilotEinladungFormView::ungueltig);
    }

    private void pruefeSponsor(UUID sponsorOrganisationId, String benutzerEmail) {
        sponsorPort.ladeGeprueftenMitEditrecht(sponsorOrganisationId, benutzerEmail);
    }

    private String normalisiereEmail(String email) {
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("Bitte gebt eine E-Mail-Adresse an.");
        }
        String normalisiert = email.trim().toLowerCase(Locale.ROOT);
        if (!EMAIL_PATTERN.matcher(normalisiert).matches()) {
            throw new IllegalArgumentException("Bitte gebt eine gültige E-Mail-Adresse an.");
        }
        return normalisiert;
    }

    private String erforderlicherText(String wert, int maxLaenge, String meldung) {
        if (wert == null || wert.isBlank()) {
            throw new IllegalArgumentException(meldung);
        }
        String bereinigt = wert.trim();
        if (bereinigt.length() > maxLaenge) {
            throw new IllegalArgumentException("Die Eingabe ist zu lang.");
        }
        return bereinigt;
    }

    private String optionalerText(String wert, int maxLaenge) {
        if (wert == null || wert.isBlank()) {
            return null;
        }
        String bereinigt = wert.trim();
        if (bereinigt.length() > maxLaenge) {
            throw new IllegalArgumentException("Die Eingabe ist zu lang.");
        }
        return bereinigt;
    }
}
