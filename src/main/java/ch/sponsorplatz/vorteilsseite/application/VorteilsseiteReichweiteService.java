package ch.sponsorplatz.vorteilsseite.application;

import ch.sponsorplatz.vorteilsseite.domain.ReichweiteArt;
import ch.sponsorplatz.vorteilsseite.domain.ReichweiteTag;
import ch.sponsorplatz.vorteilsseite.domain.VorteilsseiteStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
public class VorteilsseiteReichweiteService {

    private static final int ANZAHL_TAGE = 30;
    private static final DateTimeFormatter DATUMSFORMAT =
            DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale.forLanguageTag("de-CH"));
    private static final List<String> BOT_MERKMALE = List.of(
            "bot", "crawler", "spider", "slurp", "curl", "wget", "python-requests",
            "headlesschrome", "selenium", "facebookexternalhit", "lighthouse");

    private final VorteilsseiteAblage ablage;
    private final VorteilsseiteRechtePort rechte;
    private final VorteilsseiteReichweitePort reichweite;
    private final Clock clock;

    public VorteilsseiteReichweiteService(
            VorteilsseiteAblage ablage,
            VorteilsseiteRechtePort rechte,
            VorteilsseiteReichweitePort reichweite,
            Clock clock) {
        this.ablage = ablage;
        this.rechte = rechte;
        this.reichweite = reichweite;
        this.clock = clock;
    }

    @Transactional
    public void erfasseAufruf(String kurzlink, String qrZusatz, String userAgent) {
        if (istBot(userAgent)) {
            return;
        }
        findeOeffentlicheDaten(kurzlink).ifPresent(daten ->
                reichweite.zaehle(
                        daten.seite().id(),
                        ReichweiteTag.aus(clock.instant()).wert(),
                        ReichweiteArt.ausQrZusatz(qrZusatz)));
    }

    @Transactional
    public void erfasseBeratungsanfrage(String kurzlink, String userAgent) {
        if (istBot(userAgent)) {
            return;
        }
        findeOeffentlicheDaten(kurzlink).ifPresent(daten ->
                reichweite.zaehle(
                        daten.seite().id(),
                        ReichweiteTag.aus(clock.instant()).wert(),
                        ReichweiteArt.BERATUNGSANFRAGE));
    }

    @Transactional(readOnly = true)
    public VorteilsseiteReichweiteView findeUebersicht(String organisationsSlug, String kurzlink) {
        VorteilsseiteDaten daten = ablage.findeNachKurzlink(kurzlink)
                .orElseThrow(VorteilsseiteNichtGefundenException::new);
        UUID organisationsId = findeBeteiligteOrganisation(daten, organisationsSlug);
        if (!rechte.kannOrganisationBearbeiten(organisationsId)) {
            throw new VorteilsseiteZugriffVerweigertException();
        }

        LocalDate bis = LocalDate.now(clock.withZone(ReichweiteTag.ZEITZONE));
        LocalDate von = bis.minusDays(ANZAHL_TAGE - 1);
        Map<LocalDate, Map<ReichweiteArt, Long>> anzahlNachTag = new HashMap<>();
        reichweite.findeFuerSeiteZwischen(daten.seite().id(), von, bis).forEach(eintrag ->
                anzahlNachTag.computeIfAbsent(eintrag.tag(), ignoriert -> new EnumMap<>(ReichweiteArt.class))
                        .put(eintrag.art(), eintrag.anzahl()));

        List<VorteilsseiteReichweiteView.TagView> tage = new ArrayList<>(ANZAHL_TAGE);
        for (LocalDate tag = von; !tag.isAfter(bis); tag = tag.plusDays(1)) {
            Map<ReichweiteArt, Long> anzahl = anzahlNachTag.getOrDefault(tag, Map.of());
            tage.add(new VorteilsseiteReichweiteView.TagView(
                    DATUMSFORMAT.format(tag),
                    anzahl.getOrDefault(ReichweiteArt.AUFRUF, 0L),
                    anzahl.getOrDefault(ReichweiteArt.AUFRUF_QR, 0L),
                    anzahl.getOrDefault(ReichweiteArt.BERATUNGSANFRAGE, 0L)));
        }
        return new VorteilsseiteReichweiteView(
                daten.vereinName(),
                daten.partnerName(),
                daten.seite().kurzlink().wert(),
                von,
                bis,
                tage);
    }

    private java.util.Optional<VorteilsseiteDaten> findeOeffentlicheDaten(String kurzlink) {
        return ablage.findeNachKurzlink(kurzlink)
                .filter(daten -> daten.seite().status() == VorteilsseiteStatus.FREIGEGEBEN)
                .filter(daten -> daten.vereinOeffentlichSichtbar() && daten.partnerOeffentlichSichtbar());
    }

    private static UUID findeBeteiligteOrganisation(VorteilsseiteDaten daten, String slug) {
        if (daten.vereinSlug().equals(slug)) {
            return daten.seite().vereinId();
        }
        if (daten.partnerSlug().equals(slug)) {
            return daten.seite().partnerId();
        }
        throw new VorteilsseiteNichtGefundenException();
    }

    private static boolean istBot(String userAgent) {
        if (userAgent == null || userAgent.isBlank()) {
            return false;
        }
        String normiert = userAgent.toLowerCase(Locale.ROOT);
        return BOT_MERKMALE.stream().anyMatch(normiert::contains);
    }
}
