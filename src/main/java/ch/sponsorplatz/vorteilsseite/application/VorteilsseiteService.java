package ch.sponsorplatz.vorteilsseite.application;

import ch.sponsorplatz.vorteilsseite.domain.Vorteil;
import ch.sponsorplatz.vorteilsseite.domain.VorteilZielgruppe;
import ch.sponsorplatz.vorteilsseite.domain.Kurzlink;
import ch.sponsorplatz.vorteilsseite.domain.Vorteilsseite;
import ch.sponsorplatz.vorteilsseite.domain.VorteilsseiteStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class VorteilsseiteService {

    public static final String BEISPIEL_KURZLINK = "muster22";

    private static final ZoneId ZEITZONE = ZoneId.of("Europe/Zurich");
    private static final String NEUTRALE_PARTNERIN = "Versicherungspartnerin";

    private final VorteilsseiteAblage ablage;
    private final VorteilsseiteRechtePort rechte;
    private final VorteilsseiteVerbindungPort verbindungen;
    private final VorteilsseiteProtokollPort protokoll;
    private final VorteilsseiteBasisAdressePort basisAdresse;
    private final VorteilsseiteQrCodePort qrCode;
    private final VorteilsseitePdfPort pdf;
    private final Clock clock;

    public VorteilsseiteService(
            VorteilsseiteAblage ablage,
            VorteilsseiteRechtePort rechte,
            VorteilsseiteVerbindungPort verbindungen,
            VorteilsseiteProtokollPort protokoll,
            VorteilsseiteBasisAdressePort basisAdresse,
            VorteilsseiteQrCodePort qrCode,
            VorteilsseitePdfPort pdf,
            Clock clock) {
        this.ablage = ablage;
        this.rechte = rechte;
        this.verbindungen = verbindungen;
        this.protokoll = protokoll;
        this.basisAdresse = basisAdresse;
        this.qrCode = qrCode;
        this.pdf = pdf;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Optional<VorteilsseiteView> findeOeffentlicheSeite(String kurzlink) {
        return findeOeffentlicheDaten(kurzlink)
                .map(daten -> alsView(daten, false));
    }

    @Transactional(readOnly = true)
    public Optional<VorteilsseiteBeratungsDaten> findeOeffentlicheBeratungsDaten(String kurzlink) {
        return findeOeffentlicheDaten(kurzlink)
                .filter(daten -> daten.seite().darfPartnerinMitNamenNennen())
                .map(daten -> new VorteilsseiteBeratungsDaten(
                        daten.seite().id(),
                        daten.seite().vereinId(),
                        daten.vereinName(),
                        daten.seite().partnerId(),
                        daten.partnerName(),
                        daten.partnerSlug()));
    }

    @Transactional(readOnly = true)
    public Optional<VorteilsseiteView> findeOeffentlicheBeispielseite() {
        return findeOeffentlicheSeite(BEISPIEL_KURZLINK);
    }

    @Transactional(readOnly = true)
    public Optional<VorteilsseiteView> findeVorschau(String organisationsSlug, String kurzlink) {
        return ablage.findeNachKurzlink(kurzlink).map(daten -> {
            UUID organisationsId = findeOrganisationsId(daten, organisationsSlug)
                    .orElseThrow(VorteilsseiteZugriffVerweigertException::new);
            if (!rechte.kannOrganisationBearbeiten(organisationsId)) {
                throw new VorteilsseiteZugriffVerweigertException();
            }
            return alsView(daten, true);
        });
    }

    @Transactional(readOnly = true)
    public VorteilsseiteBereichView bereich(String organisationsSlug) {
        VorteilsseiteOrganisation organisation = findeOrganisation(organisationsSlug);
        pruefeBearbeitungsrecht(organisation.id());
        List<VorteilsseiteDaten> vorhandeneSeiten = ablage.findeFuerOrganisation(organisation.id());
        List<VorteilsseiteUebersichtView> seiten = vorhandeneSeiten.stream()
                .map(daten -> new VorteilsseiteUebersichtView(
                        daten.vereinName(),
                        daten.partnerName(),
                        daten.seite().kurzlink().wert(),
                        daten.seite().status(),
                        daten.seite().freigabeVereinAm(),
                        daten.seite().freigabePartnerAm(),
                        "/organisationen/" + organisationsSlug + "/vorteilsseite/"
                                + daten.seite().kurzlink().wert() + "/vorschau"))
                .toList();
        List<VorteilsseiteVereinView> vereine = organisation.verein()
                ? List.of()
                : verbindungen.findeVerbundeneVereine(organisation.id()).stream()
                        .filter(verein -> vorhandeneSeiten.stream()
                                .noneMatch(daten -> daten.seite().vereinId().equals(verein.id())))
                        .toList();
        return new VorteilsseiteBereichView(!organisation.verein(), seiten, vereine);
    }

    @Transactional(readOnly = true)
    public VorteilsseitePflegeView pflege(String organisationsSlug, String kurzlink) {
        VorteilsseiteDaten daten = ablage.findeNachKurzlink(kurzlink)
                .orElseThrow(VorteilsseiteNichtGefundenException::new);
        UUID organisationsId = findeOrganisationsId(daten, organisationsSlug)
                .orElseThrow(VorteilsseiteZugriffVerweigertException::new);
        pruefeBearbeitungsrecht(organisationsId);
        return alsPflegeView(daten, organisationsSlug.equals(daten.partnerSlug()));
    }

    @Transactional(readOnly = true)
    public VorteilsseiteTeilenKitView teilenKit(String organisationsSlug, String kurzlink) {
        VorteilsseiteDaten daten = findeBeteiligteSeite(organisationsSlug, kurzlink);
        String adresse = URI.create(basisAdresse.basisAdresse())
                .resolve("/v/" + daten.seite().kurzlink().wert())
                .toASCIIString();
        String partnerinAnzeige = daten.seite().darfPartnerinMitNamenNennen()
                ? daten.partnerName()
                : NEUTRALE_PARTNERIN;
        String mailBetreff = "Vorteile für Mitglieder von " + daten.vereinName();
        String mailText = "Hallo\n\n"
                + daten.vereinName() + " und " + partnerinAnzeige
                + " haben die Vorteile für Vereinsmitglieder zusammengestellt.\n"
                + "Alle Informationen findest du hier:\n" + adresse
                + "\n\nHerzliche Grüsse\n" + daten.vereinName();
        String chatText = "Hallo zusammen! " + daten.vereinName() + " und " + partnerinAnzeige
                + " haben die Vorteile für euch zusammengestellt. Hier findet ihr alle Informationen: " + adresse;
        String qrAdresse = adresse + "?q=1";
        boolean nichtVerteilen = daten.seite().status() != VorteilsseiteStatus.FREIGEGEBEN;
        String verteilHinweis = nichtVerteilen
                ? "Noch nicht verteilen – die Seite ist noch nicht freigegeben."
                : "";
        return new VorteilsseiteTeilenKitView(
                daten.vereinName(),
                partnerinAnzeige,
                daten.seite().kurzlink().wert(),
                adresse,
                "Vorteilsseite von " + daten.vereinName() + " · " + partnerinAnzeige + ": " + adresse,
                chatText,
                mailBetreff,
                mailText,
                "mailto:?subject=" + urlKodieren(mailBetreff) + "&body=" + urlKodieren(mailText),
                qrCode.erzeugeDataUrl(qrAdresse),
                nichtVerteilen,
                verteilHinweis);
    }

    @Transactional(readOnly = true)
    public byte[] plakat(String organisationsSlug, String kurzlink) {
        return pdf.erzeugePlakat(teilenKit(organisationsSlug, kurzlink));
    }

    @Transactional
    public String legeAn(String organisationsSlug, UUID vereinId, UUID benutzerId) {
        VorteilsseiteOrganisation partner = findeOrganisation(organisationsSlug);
        pruefeBearbeitungsrecht(partner.id());
        if (partner.verein() || vereinId == null || !verbindungen.istVerbunden(partner.id(), vereinId)) {
            throw new VorteilsseiteZugriffVerweigertException();
        }
        if (ablage.existiertFuerVerein(vereinId)) {
            throw new VorteilsseiteZugriffVerweigertException();
        }

        Vorteilsseite seite = new Vorteilsseite(
                UUID.randomUUID(), vereinId, partner.id(), Kurzlink.neu(), false,
                VorteilsseiteStatus.ENTWURF, null, null, null, List.of());
        ablage.speichere(seite);
        protokoll.protokolliere(
                benutzerId, seite.id(), null, VorteilsseiteProtokollAktion.SEITE_ANGELEGT);
        return seite.kurzlink().wert();
    }

    @Transactional
    public void aktualisiereEinstellungen(
            String organisationsSlug,
            String kurzlink,
            boolean partnerinMitNamen,
            String einloesenSchritte,
            UUID benutzerId) {
        Vorteilsseite seite = findePartnerseite(organisationsSlug, kurzlink).seite();
        String schritte = normiereSchritte(einloesenSchritte);
        if (seite.partnerinMitNamen() == partnerinMitNamen
                && java.util.Objects.equals(seite.einloesenSchritte(), schritte)) {
            return;
        }
        ablage.speichere(seite.mitInhalt(partnerinMitNamen, schritte, seite.vorteile()));
        protokoll.protokolliere(
                benutzerId, seite.id(), null, VorteilsseiteProtokollAktion.SEITENINHALT_GEAENDERT);
    }

    @Transactional
    public UUID speichereVorteil(
            String organisationsSlug,
            String kurzlink,
            UUID vorteilId,
            VorteilsseiteVorteilDaten eingabe,
            UUID benutzerId) {
        Vorteilsseite seite = findePartnerseite(organisationsSlug, kurzlink).seite();
        List<Vorteil> vorteile = new ArrayList<>(seite.vorteile());
        Vorteil alterVorteil = null;
        int position;
        UUID neueId;
        if (vorteilId == null) {
            position = vorteile.stream().mapToInt(Vorteil::position).max().orElse(-1) + 1;
            neueId = UUID.randomUUID();
        } else {
            int index = findeVorteilIndex(vorteile, vorteilId);
            alterVorteil = vorteile.get(index);
            position = alterVorteil.position();
            neueId = alterVorteil.id();
        }
        Vorteil vorteil = new Vorteil(
                neueId, seite.id(), eingabe.art(), eingabe.titel().strip(), eingabe.kurztext().strip(),
                eingabe.zielgruppe(), eingabe.hinweisPartnerin().strip(),
                eingabe.hinweisAnderswo().strip(), eingabe.gueltigBis(), position);
        if (vorteil.equals(alterVorteil)) {
            return neueId;
        }
        if (alterVorteil == null) {
            vorteile.add(vorteil);
        } else {
            vorteile.set(findeVorteilIndex(vorteile, vorteilId), vorteil);
        }
        ablage.speichere(seite.mitInhalt(seite.partnerinMitNamen(), seite.einloesenSchritte(), vorteile));
        protokoll.protokolliere(
                benutzerId, seite.id(), neueId, alterVorteil == null
                        ? VorteilsseiteProtokollAktion.VORTEIL_ANGELEGT
                        : VorteilsseiteProtokollAktion.VORTEIL_GEAENDERT);
        return neueId;
    }

    @Transactional
    public void entferneVorteil(
            String organisationsSlug, String kurzlink, UUID vorteilId, UUID benutzerId) {
        Vorteilsseite seite = findePartnerseite(organisationsSlug, kurzlink).seite();
        List<Vorteil> vorteile = new ArrayList<>(seite.vorteile());
        vorteile.remove(findeVorteilIndex(vorteile, vorteilId));
        ablage.speichere(seite.mitInhalt(seite.partnerinMitNamen(), seite.einloesenSchritte(), vorteile));
        protokoll.protokolliere(
                benutzerId, seite.id(), vorteilId, VorteilsseiteProtokollAktion.VORTEIL_ENTFERNT);
    }

    @Transactional
    public void verschiebeVorteil(
            String organisationsSlug,
            String kurzlink,
            UUID vorteilId,
            int richtung,
            UUID benutzerId) {
        if (richtung != -1 && richtung != 1) {
            throw new IllegalArgumentException("Die Reihenfolge kann nur um einen Platz geändert werden.");
        }
        Vorteilsseite seite = findePartnerseite(organisationsSlug, kurzlink).seite();
        List<Vorteil> vorteile = new ArrayList<>(seite.vorteile());
        vorteile.sort(Comparator.comparingInt(Vorteil::position));
        int index = findeVorteilIndex(vorteile, vorteilId);
        int ziel = index + richtung;
        if (ziel < 0 || ziel >= vorteile.size()) {
            return;
        }
        Collections.swap(vorteile, index, ziel);
        List<Vorteil> neuGeordnet = new ArrayList<>();
        for (int stelle = 0; stelle < vorteile.size(); stelle++) {
            Vorteil aktuell = vorteile.get(stelle);
            Vorteil neu = new Vorteil(
                    aktuell.id(), aktuell.vorteilsseiteId(), aktuell.art(), aktuell.titel(), aktuell.kurztext(),
                    aktuell.zielgruppe(), aktuell.hinweisPartnerin(), aktuell.hinweisAnderswo(),
                    aktuell.gueltigBis(), stelle);
            neuGeordnet.add(neu);
            if (neu.position() != aktuell.position()) {
                protokoll.protokolliere(
                        benutzerId, seite.id(), neu.id(), VorteilsseiteProtokollAktion.VORTEIL_VERSCHOBEN);
            }
        }
        ablage.speichere(seite.mitInhalt(
                seite.partnerinMitNamen(), seite.einloesenSchritte(), neuGeordnet));
    }

    @Transactional
    public void erteileFreigabe(String organisationsSlug, String kurzlink, UUID benutzerId) {
        VorteilsseiteDaten daten = findeBeteiligteSeite(organisationsSlug, kurzlink);
        boolean verein = organisationsSlug.equals(daten.vereinSlug());
        Instant bisherigeFreigabe = verein
                ? daten.seite().freigabeVereinAm()
                : daten.seite().freigabePartnerAm();
        if (bisherigeFreigabe != null) {
            return;
        }
        Vorteilsseite aktualisiert = daten.seite().erteileFreigabe(verein, clock.instant());
        ablage.speichere(aktualisiert);
        protokoll.protokolliere(
                benutzerId, aktualisiert.id(), null, verein
                        ? VorteilsseiteProtokollAktion.FREIGABE_VEREIN_ERTEILT
                        : VorteilsseiteProtokollAktion.FREIGABE_PARTNER_ERTEILT);
    }

    @Transactional
    public void zieheFreigabeZurueck(String organisationsSlug, String kurzlink, UUID benutzerId) {
        VorteilsseiteDaten daten = findeBeteiligteSeite(organisationsSlug, kurzlink);
        boolean verein = organisationsSlug.equals(daten.vereinSlug());
        Instant bisherigeFreigabe = verein
                ? daten.seite().freigabeVereinAm()
                : daten.seite().freigabePartnerAm();
        if (bisherigeFreigabe == null) {
            return;
        }
        Vorteilsseite aktualisiert = daten.seite().zieheFreigabeZurueck(verein);
        ablage.speichere(aktualisiert);
        protokoll.protokolliere(
                benutzerId, aktualisiert.id(), null, verein
                        ? VorteilsseiteProtokollAktion.FREIGABE_VEREIN_ZURUECKGEZOGEN
                        : VorteilsseiteProtokollAktion.FREIGABE_PARTNER_ZURUECKGEZOGEN);
    }

    private Optional<UUID> findeOrganisationsId(VorteilsseiteDaten daten, String slug) {
        if (daten.vereinSlug().equals(slug)) {
            return Optional.of(daten.seite().vereinId());
        }
        if (daten.partnerSlug().equals(slug)) {
            return Optional.of(daten.seite().partnerId());
        }
        return Optional.empty();
    }

    private VorteilsseiteOrganisation findeOrganisation(String slug) {
        return ablage.findeOrganisationNachSlug(slug)
                .orElseThrow(VorteilsseiteNichtGefundenException::new);
    }

    private VorteilsseiteDaten findePartnerseite(String slug, String kurzlink) {
        VorteilsseiteDaten daten = findeBeteiligteSeite(slug, kurzlink);
        if (!slug.equals(daten.partnerSlug())) {
            throw new VorteilsseiteZugriffVerweigertException();
        }
        return daten;
    }

    private VorteilsseiteDaten findeBeteiligteSeite(String slug, String kurzlink) {
        VorteilsseiteDaten daten = ablage.findeNachKurzlink(kurzlink)
                .orElseThrow(VorteilsseiteNichtGefundenException::new);
        UUID organisationsId = findeOrganisationsId(daten, slug)
                .orElseThrow(VorteilsseiteZugriffVerweigertException::new);
        pruefeBearbeitungsrecht(organisationsId);
        return daten;
    }

    private Optional<VorteilsseiteDaten> findeOeffentlicheDaten(String kurzlink) {
        return ablage.findeNachKurzlink(kurzlink)
                .filter(daten -> daten.seite().status() == VorteilsseiteStatus.FREIGEGEBEN)
                .filter(daten -> daten.vereinOeffentlichSichtbar() && daten.partnerOeffentlichSichtbar());
    }

    private void pruefeBearbeitungsrecht(UUID organisationsId) {
        if (!rechte.kannOrganisationBearbeiten(organisationsId)) {
            throw new VorteilsseiteZugriffVerweigertException();
        }
    }

    private static int findeVorteilIndex(List<Vorteil> vorteile, UUID vorteilId) {
        for (int index = 0; index < vorteile.size(); index++) {
            if (vorteile.get(index).id().equals(vorteilId)) {
                return index;
            }
        }
        throw new VorteilsseiteNichtGefundenException();
    }

    private static String normiereSchritte(String schritte) {
        if (schritte == null || schritte.isBlank()) {
            return null;
        }
        return schritte.lines()
                .map(String::strip)
                .filter(schritt -> !schritt.isEmpty())
                .collect(java.util.stream.Collectors.joining("\n"));
    }

    private static String urlKodieren(String text) {
        return URLEncoder.encode(text, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private VorteilsseiteView alsView(VorteilsseiteDaten daten, boolean vorschau) {
        LocalDate heute = LocalDate.now(clock.withZone(ZEITZONE));
        var vorteile = daten.seite().vorteile().stream()
                .filter(vorteil -> vorteil.istGueltigAm(heute))
                .sorted(Comparator.comparingInt(Vorteil::position))
                .map(VorteilsseiteService::alsView)
                .toList();
        long anzahlFuerAlle = daten.seite().vorteile().stream()
                .filter(vorteil -> vorteil.istGueltigAm(heute))
                .filter(vorteil -> vorteil.zielgruppe() == VorteilZielgruppe.ALLE)
                .count();
        String partnerinAnzeige = daten.seite().darfPartnerinMitNamenNennen()
                ? daten.partnerName()
                : NEUTRALE_PARTNERIN;
        return new VorteilsseiteView(
                daten.vereinName(), partnerinAnzeige, daten.seite().kurzlink().wert(),
                anzahlFuerAlle, einloesenSchritte(daten.seite().einloesenSchritte()),
                vorteile, vorschau, daten.vereinBeispiel());
    }

    private VorteilsseitePflegeView alsPflegeView(VorteilsseiteDaten daten, boolean istPartner) {
        List<VorteilPflegeView> vorteile = daten.seite().vorteile().stream()
                .sorted(Comparator.comparingInt(Vorteil::position))
                .map(vorteil -> new VorteilPflegeView(
                        vorteil.id(), vorteil.art(), vorteil.titel(), vorteil.kurztext(), vorteil.zielgruppe(),
                        vorteil.hinweisPartnerin(), vorteil.hinweisAnderswo(),
                        vorteil.gueltigBis(), vorteil.position()))
                .toList();
        return new VorteilsseitePflegeView(
                daten.vereinName(), daten.partnerName(), daten.seite().kurzlink().wert(),
                daten.seite().status(), daten.seite().partnerinMitNamen(), daten.seite().einloesenSchritte(),
                daten.seite().freigabeVereinAm(), daten.seite().freigabePartnerAm(), istPartner, vorteile);
    }

    private static List<String> einloesenSchritte(String schritte) {
        if (schritte == null || schritte.isBlank()) {
            return List.of();
        }
        return schritte.lines()
                .map(String::strip)
                .filter(schritt -> !schritt.isEmpty())
                .toList();
    }

    private static VorteilView alsView(Vorteil vorteil) {
        return new VorteilView(
                "vorteil-" + vorteil.id(),
                vorteil.art(),
                vorteil.titel(),
                vorteil.kurztext(),
                vorteil.zielgruppe(),
                vorteil.hinweisPartnerin(),
                vorteil.hinweisAnderswo(),
                vorteil.gueltigBis());
    }
}
