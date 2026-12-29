package ch.sponsorplatz.anlass.application;

import ch.sponsorplatz.anlass.domain.Kurzlink;
import ch.sponsorplatz.anlass.domain.Losnummer;
import ch.sponsorplatz.anlass.domain.Wettbewerb;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Service
public class AnlassService {

    private static final int KURZLINK_VERSUCHE = 8;
    private static final int ANGEBOTE_MAX = 1200;

    private final AnlassAblage ablage;
    private final AnlassEngagementPort engagements;
    private final AnlassKontaktPort kontakte;
    private final AnlassDrosselungPort drosselung;
    private final AnlassFunktionPort funktion;
    private final AnlassWortlautPort wortlaut;
    private final AnlassBasisAdressePort basisAdresse;
    private final AnlassQrCodePort qrCode;
    private final AnlassCsrfPort csrf;
    private final AnlassZeitPort zeit;
    private final AnlassZufallPort zufall;
    private final AnlassEinwilligungsKennungPort kennungen;

    public AnlassService(
            AnlassAblage ablage,
            AnlassEngagementPort engagements,
            AnlassKontaktPort kontakte,
            AnlassDrosselungPort drosselung,
            AnlassFunktionPort funktion,
            AnlassWortlautPort wortlaut,
            AnlassBasisAdressePort basisAdresse,
            AnlassQrCodePort qrCode,
            AnlassCsrfPort csrf,
            AnlassZeitPort zeit,
            AnlassZufallPort zufall,
            AnlassEinwilligungsKennungPort kennungen) {
        this.ablage = ablage;
        this.engagements = engagements;
        this.kontakte = kontakte;
        this.drosselung = drosselung;
        this.funktion = funktion;
        this.wortlaut = wortlaut;
        this.basisAdresse = basisAdresse;
        this.qrCode = qrCode;
        this.csrf = csrf;
        this.zeit = zeit;
        this.zufall = zufall;
        this.kennungen = kennungen;
    }

    @Transactional(readOnly = true)
    public AnlassVerwaltungView findeVerwaltung(UUID vereinId, String vereinSlug, UUID eventId) {
        AnlassDaten anlass = ablage.findeVerwaltung(eventId, vereinId)
                .orElseThrow(AnlassNichtGefundenException::new);
        return verwaltungsView(anlass, vereinSlug);
    }

    @Transactional
    public AnlassVerwaltungView konfiguriere(
            UUID vereinId,
            String vereinSlug,
            UUID eventId,
            boolean oeffentlich,
            String angeboteAmStand,
            UUID engagementId,
            boolean wettbewerbAktiv) {
        AnlassDaten aktuell = ablage.findeVerwaltung(eventId, vereinId)
                .orElseThrow(AnlassNichtGefundenException::new);
        if (aktuell.gewinnnummer() != null && !wettbewerbAktiv) {
            throw new AnlassWettbewerbNichtMoeglichException(
                    "Der Wettbewerb mit gezogener Gewinnnummer kann nicht deaktiviert werden.");
        }
        String angebote = bereinigeAngebote(angeboteAmStand);
        UUID verknuepftesEngagement = pruefeEngagement(vereinId, engagementId);
        String kurzlink = aktuell.kurzlink();
        if (oeffentlich && kurzlink == null) {
            kurzlink = erzeugeFreienKurzlink().wert();
        }
        AnlassDaten aktualisiert = ablage.konfiguriere(
                eventId, vereinId, oeffentlich, kurzlink, angebote, verknuepftesEngagement, wettbewerbAktiv);
        return verwaltungsView(aktualisiert, vereinSlug);
    }

    @Transactional(readOnly = true)
    public byte[] qrCode(UUID vereinId, UUID eventId) {
        AnlassDaten anlass = ablage.findeVerwaltung(eventId, vereinId)
                .orElseThrow(AnlassNichtGefundenException::new);
        if (!anlass.oeffentlich() || anlass.kurzlink() == null) {
            throw new AnlassNichtGefundenException();
        }
        String adresse = basisAdresse.basisAdresse().replaceAll("/+$", "");
        return qrCode.erzeugePng(adresse + "/a/" + anlass.kurzlink() + "?q=1");
    }

    @Transactional(readOnly = true)
    public AnlassSeiteView findeOeffentlicheSeite(String kurzlink, Locale sprache) {
        AnlassDaten anlass = ablage.findeOeffentlicheSeite(kurzlink)
                .orElseThrow(AnlassNichtGefundenException::new);
        AnlassEngagement engagement = findeEngagement(anlass);
        boolean kontaktMoeglich = engagement != null && funktion.kontakteAktiv();
        AnlassEinwilligungsAnzeige einwilligung = kontaktMoeglich
                ? einwilligungsAnzeige(anlass, engagement, sprache)
                : null;
        return new AnlassSeiteView(
                kurzlink,
                anlass.id(),
                anlass.name(),
                anlass.datum(),
                anlass.ort(),
                anlass.angeboteAmStand(),
                engagement == null ? null : engagement.sponsorName(),
                anlass.wettbewerbAktiv(),
                anlass.gewinnnummer(),
                kontaktMoeglich,
                einwilligung == null ? null : einwilligung.wortlaut(),
                einwilligung == null ? null : einwilligung.kennung(),
                csrf.erzeugeToken(),
                kontaktMoeglich ? csrf.erzeugeToken() : null);
    }

    @Transactional
    public Losnummer nehmeTeil(String kurzlink, String clientAdresse, String csrfToken) {
        pruefeCsrf(csrfToken);
        AnlassDaten anlass = oeffentlicherWettbewerb(kurzlink);
        pruefeDrosselung(clientAdresse);
        for (int versuch = 0; versuch < KURZLINK_VERSUCHE; versuch++) {
            Losnummer losnummer = zufall.erzeugeLosnummer();
            if (!ablage.existiertLosnummer(anlass.id(), losnummer)) {
                ablage.speichereTeilnahme(anlass.id(), losnummer, zeit.jetzt());
                return losnummer;
            }
        }
        throw new IllegalStateException("Die Teilnahme konnte nicht angelegt werden. Bitte versuche es erneut.");
    }

    @Transactional
    public void zieheGewinnnummer(UUID vereinId, UUID eventId) {
        AnlassDaten anlass = ablage.findeUndSperre(eventId, vereinId)
                .orElseThrow(AnlassNichtGefundenException::new);
        if (!anlass.oeffentlich() || !anlass.wettbewerbAktiv()) {
            throw new AnlassNichtGefundenException();
        }
        if (anlass.gewinnnummer() != null) {
            throw new AnlassWettbewerbNichtMoeglichException(
                    "Die Gewinnnummer wurde bereits gezogen.");
        }
        var teilnahmen = ablage.findeTeilnahmen(eventId);
        if (teilnahmen.isEmpty()) {
            throw new AnlassWettbewerbNichtMoeglichException("Es gibt noch keine Teilnahmen.");
        }
        Losnummer gewinnnummer = new Wettbewerb(teilnahmen, nummer(anlass.gewinnnummer()))
                .zieheGewinnnummer(zufall::index);
        ablage.speichereZiehung(eventId, gewinnnummer, zeit.jetzt());
    }

    @Transactional
    public Optional<AnlassKontaktErgebnis> hinterlasseKontakt(
            String kurzlink,
            String clientAdresse,
            String vorname,
            String nachname,
            String telefon,
            String email,
            boolean einwilligung,
            String angezeigteKennung,
            String csrfToken,
            Locale sprache) {
        pruefeCsrf(csrfToken);
        if (!funktion.kontakteAktiv()) {
            throw new AnlassNichtGefundenException();
        }
        AnlassDaten anlass = ablage.findeOeffentlicheSeite(kurzlink)
                .orElseThrow(AnlassNichtGefundenException::new);
        AnlassEngagement engagement = findeEngagement(anlass);
        if (engagement == null) {
            throw new AnlassNichtGefundenException();
        }
        pruefeDrosselung(clientAdresse);
        if (!einwilligung) {
            throw new IllegalArgumentException("Eine ausdrückliche Einwilligung ist erforderlich.");
        }
        AnlassEinwilligungsAnzeige aktuelleEinwilligung = einwilligungsAnzeige(anlass, engagement, sprache);
        if (!Objects.equals(angezeigteKennung, aktuelleEinwilligung.kennung())) {
            return Optional.empty();
        }
        return Optional.of(kontakte.legeKontaktAn(
                engagement.sponsorId(),
                anlass.id(),
                vorname.strip(),
                nachname.strip(),
                leereAlsNull(telefon),
                leereAlsNull(email),
                aktuelleEinwilligung.wortlaut()));
    }

    private AnlassDaten oeffentlicherWettbewerb(String kurzlink) {
        AnlassDaten anlass = ablage.findeOeffentlicheSeite(kurzlink)
                .orElseThrow(AnlassNichtGefundenException::new);
        if (!anlass.wettbewerbAktiv() || anlass.gewinnnummer() != null) {
            throw new AnlassNichtGefundenException();
        }
        return anlass;
    }

    private void pruefeDrosselung(String clientAdresse) {
        if (!drosselung.erlaubeEingabe(clientAdresse)) {
            throw new AnlassDrosselungUeberschrittenException();
        }
    }

    private void pruefeCsrf(String token) {
        if (!csrf.verbraucheToken(token)) {
            throw new AnlassCsrfUngueltigException();
        }
    }

    private AnlassEngagement findeEngagement(AnlassDaten anlass) {
        if (anlass.engagementId() == null) {
            return null;
        }
        return engagements.findeNachIdFuerVerein(anlass.engagementId(), anlass.vereinId()).orElse(null);
    }

    private AnlassEinwilligungsAnzeige einwilligungsAnzeige(
            AnlassDaten anlass, AnlassEngagement engagement, Locale sprache) {
        String text = wortlaut.einwilligungsWortlaut(
                anlass.vereinName(), engagement.sponsorName(), sprache);
        String kennung = kennungen.berechne(
                "ANLASS",
                anlass.id().toString(),
                anlass.vereinId().toString(),
                anlass.vereinName(),
                engagement.id().toString(),
                engagement.sponsorId().toString(),
                engagement.sponsorName(),
                sprache.toLanguageTag(),
                text);
        return new AnlassEinwilligungsAnzeige(text, kennung);
    }

    private UUID pruefeEngagement(UUID vereinId, UUID engagementId) {
        if (engagementId == null) {
            return null;
        }
        return engagements.findeNachIdFuerVerein(engagementId, vereinId)
                .map(AnlassEngagement::id)
                .orElseThrow(AnlassNichtGefundenException::new);
    }

    private Kurzlink erzeugeFreienKurzlink() {
        for (int versuch = 0; versuch < KURZLINK_VERSUCHE; versuch++) {
            Kurzlink kurzlink = zufall.erzeugeKurzlink();
            if (!ablage.existiertKurzlink(kurzlink)) {
                return kurzlink;
            }
        }
        throw new IllegalStateException("Ein Kurzlink konnte nicht erzeugt werden.");
    }

    private AnlassVerwaltungView verwaltungsView(AnlassDaten anlass, String vereinSlug) {
        return new AnlassVerwaltungView(
                anlass.id(),
                vereinSlug,
                anlass.vereinName(),
                anlass.name(),
                anlass.datum(),
                anlass.ort(),
                anlass.oeffentlich(),
                anlass.kurzlink(),
                anlass.angeboteAmStand(),
                anlass.engagementId(),
                anlass.wettbewerbAktiv(),
                anlass.gewinnnummer(),
                anlass.teilnahmen(),
                engagements.findeFuerVerein(anlass.vereinId()));
    }

    private String bereinigeAngebote(String angebote) {
        if (angebote == null || angebote.isBlank()) {
            return null;
        }
        String bereinigt = angebote.strip();
        if (bereinigt.length() > ANGEBOTE_MAX) {
            throw new IllegalArgumentException("Die Angebote am Stand sind zu lang.");
        }
        return bereinigt;
    }

    private Losnummer nummer(String wert) {
        return wert == null ? null : new Losnummer(wert);
    }

    private static String leereAlsNull(String wert) {
        return wert == null || wert.isBlank() ? null : wert.strip();
    }

    private record AnlassEinwilligungsAnzeige(String wortlaut, String kennung) {
    }
}
