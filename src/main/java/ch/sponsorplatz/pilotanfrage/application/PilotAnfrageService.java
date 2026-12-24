package ch.sponsorplatz.pilotanfrage.application;

import ch.sponsorplatz.pilotanfrage.domain.Einwilligung;
import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrage;
import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrageStatus;
import ch.sponsorplatz.pilotanfrage.domain.PilotEinwilligungstext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Locale;

@Service
public class PilotAnfrageService {

    private static final String ZWECK = "PILOT_ANFRAGE";
    private final PilotAnfrageAblage ablage;
    private final DrosselungPort drosselung;
    private final PilotAnfrageEreignisPort ereignisPort;
    private final PilotMarkeZugangPort markeZugang;
    private final PilotAnfrageEinladungPort einladungPort;
    private final Clock clock;

    public PilotAnfrageService(PilotAnfrageAblage ablage, DrosselungPort drosselung,
            PilotAnfrageEreignisPort ereignisPort, PilotMarkeZugangPort markeZugang,
            PilotAnfrageEinladungPort einladungPort, Clock clock) {
        this.ablage = ablage;
        this.drosselung = drosselung;
        this.ereignisPort = ereignisPort;
        this.markeZugang = markeZugang;
        this.einladungPort = einladungPort;
        this.clock = clock;
    }

    @Transactional
    public boolean speichere(PilotAnfrageEingabe eingabe, String clientAdresse) {
        return speichereMitRueckmeldung(eingabe, clientAdresse).gespeichert();
    }

    @Transactional
    public PilotAnfrageSpeicherErgebnis speichereMitRueckmeldung(
            PilotAnfrageEingabe eingabe, String clientAdresse) {
        return speichereMitRueckmeldung(eingabe, clientAdresse, null);
    }

    @Transactional
    public PilotAnfrageSpeicherErgebnis speichereMitRueckmeldung(
            PilotAnfrageEingabe eingabe, String clientAdresse, String einladungToken) {
        if (!drossleEingabe(clientAdresse)) {
            return new PilotAnfrageSpeicherErgebnis(false, false);
        }

        Instant jetzt = clock.instant();
        var einladung = einladungToken == null || einladungToken.isBlank()
                ? java.util.Optional.<PilotAnfrageEinladungBezug>empty()
                : einladungPort.findeFuerToken(einladungToken, jetzt);
        boolean einladungUngueltig = einladungToken != null && !einladungToken.isBlank()
                && einladung.isEmpty();
        PilotAnfrage anfrage = new PilotAnfrage(
                eingabe.rolle(),
                sauber(eingabe.organisationsName()),
                eingabe.bereich(),
                eingabe.sponsorArt(),
                sauber(eingabe.plz()),
                sauber(eingabe.ort()),
                sauber(eingabe.vorname()),
                sauber(eingabe.nachname()),
                sauber(eingabe.email()).toLowerCase(Locale.ROOT),
                sauber(eingabe.paketname()),
                sauber(eingabe.gegenleistungen()),
                sauber(eingabe.mitgliederzahl()),
                sauber(eingabe.naechsterAnlass()),
                sauber(eingabe.interessen()),
                sauber(eingabe.zielgruppe()),
                sauber(eingabe.marktgebiet()),
                sauber(eingabe.programme()),
                sauber(eingabe.uid()),
                sauber(eingabe.funktion()),
                sauber(eingabe.telefon()),
                eingabe.updates(),
                jetzt,
                jetzt);
        Einwilligung einwilligung = new Einwilligung(
                ZWECK, PilotEinwilligungstext.vollstaendig(eingabe.rolle()), jetzt);

        boolean markeVorgemerkt = anfrage.rolle() == ch.sponsorplatz.pilotanfrage.domain.PilotAnfrageRolle.SPONSOR
                && anfrage.sponsorArt() == ch.sponsorplatz.pilotanfrage.domain.PilotSponsorArt.MARKE
                && !markeZugang.hatZugang(anfrage);
        PilotAnfrageStatus startStatus = markeVorgemerkt
                ? PilotAnfrageStatus.VORGEMERKT : PilotAnfrageStatus.NEU;
        var id = ablage.speichereOderAktualisiere(
                anfrage, einwilligung, jetzt, startStatus,
                einladung.map(PilotAnfrageEinladungBezug::sponsorOrganisationId).orElse(null));
        einladung.ifPresent(bezug -> einladungPort.akzeptiere(bezug.einladungId(), id, jetzt));
        ereignisPort.publiziere(new PilotAnfrageBenachrichtigungEvent(
                id, anfrage.rolle(), anfrage.bereich(), anfrage.sponsorArt(), anfrage.plz().substring(0, 2)));
        return new PilotAnfrageSpeicherErgebnis(true, markeVorgemerkt, einladungUngueltig);
    }

    public boolean drossleEingabe(String clientAdresse) {
        return drosselung.erfasseEingabe(clientAdresse);
    }

    private String sauber(String wert) {
        return wert == null ? "" : wert.trim();
    }
}
