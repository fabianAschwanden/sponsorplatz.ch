package ch.sponsorplatz.vorteilsseite.application;

import ch.sponsorplatz.vorteilsseite.domain.Vorteil;
import ch.sponsorplatz.vorteilsseite.domain.VorteilZielgruppe;
import ch.sponsorplatz.vorteilsseite.domain.VorteilsseiteStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class VorteilsseiteService {

    private static final ZoneId ZEITZONE = ZoneId.of("Europe/Zurich");
    private static final String NEUTRALE_PARTNERIN = "Versicherungspartnerin";

    private final VorteilsseiteAblage ablage;
    private final VorteilsseiteRechtePort rechte;
    private final Clock clock;

    public VorteilsseiteService(VorteilsseiteAblage ablage, VorteilsseiteRechtePort rechte, Clock clock) {
        this.ablage = ablage;
        this.rechte = rechte;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Optional<VorteilsseiteView> findeOeffentlicheSeite(String kurzlink) {
        return ablage.findeNachKurzlink(kurzlink)
                .filter(daten -> daten.seite().status() == VorteilsseiteStatus.FREIGEGEBEN)
                .filter(daten -> daten.vereinOeffentlichSichtbar() && daten.partnerOeffentlichSichtbar())
                .map(daten -> alsView(daten, false));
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

    private Optional<UUID> findeOrganisationsId(VorteilsseiteDaten daten, String slug) {
        if (daten.vereinSlug().equals(slug)) {
            return Optional.of(daten.seite().vereinId());
        }
        if (daten.partnerSlug().equals(slug)) {
            return Optional.of(daten.seite().partnerId());
        }
        return Optional.empty();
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
                vorteile, vorschau);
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
