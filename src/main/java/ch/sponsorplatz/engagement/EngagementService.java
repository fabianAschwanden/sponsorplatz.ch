package ch.sponsorplatz.engagement;

import ch.sponsorplatz.engagement.application.EngagementAbfragen;
import ch.sponsorplatz.engagement.application.EngagementAnsicht;
import ch.sponsorplatz.organisation.Branche;
import ch.sponsorplatz.organisation.Kanton;
import ch.sponsorplatz.organisation.Organisation;
import ch.sponsorplatz.organisation.OrganisationRepository;
import ch.sponsorplatz.shared.exception.NotFoundException;
import ch.sponsorplatz.shared.medien.OrganisationLogoLookup;
import ch.sponsorplatz.shared.medien.ProjektCoverLookup;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Liefert öffentliche Ansichten aus veröffentlichten Engagement-Datensätzen.
 */
@Service
@Transactional(readOnly = true)
public class EngagementService {

    private final EngagementAbfragen engagementAbfragen;
    private final OrganisationRepository orgRepository;
    private final OrganisationLogoLookup logoLookup;
    private final ProjektCoverLookup projektCoverLookup;

    public EngagementService(EngagementAbfragen engagementAbfragen,
                             OrganisationRepository orgRepository,
                             OrganisationLogoLookup logoLookup,
                             ProjektCoverLookup projektCoverLookup) {
        this.engagementAbfragen = engagementAbfragen;
        this.orgRepository = orgRepository;
        this.logoLookup = logoLookup;
        this.projektCoverLookup = projektCoverLookup;
    }

    /** Obergrenze der Kandidaten für den Startseiten-Teaser (genug Kanton-Vielfalt vor dem Limit). */
    private static final int TEASER_KANDIDATEN = 200;

    /**
     * Engagement-Teaser für die anonyme Startseite: optional nach Kanton gefiltert,
     * auf {@code anzahl} limitiert, plus die für die Inline-Auswahlbox verfügbaren
     * Kantone (aus dem ungefilterten veröffentlichten Set, damit die Box vollständig bleibt).
     */
    public StartseitenTeaser findeStartseitenEngagements(String kantonCode, int anzahl) {
        List<EngagementAnsicht> daten = engagementAbfragen.findeVeroeffentlichte().stream()
                .limit(TEASER_KANDIDATEN)
                .toList();
        Map<UUID, String> coverUrls = findeProjektCoverUrls(daten);
        List<EngagementView> kandidaten = mitLogos(daten, coverUrls);

        List<Kanton> verfuegbareKantone = kandidaten.stream()
                .map(EngagementView::kanton)
                .filter(Objects::nonNull)
                .distinct()
                .sorted(Comparator.comparing(Kanton::getAnzeige))
                .toList();

        Kanton filter = parseKanton(kantonCode);
        List<EngagementView> gefiltert = kandidaten.stream()
                .filter(e -> filter == null || filter == e.kanton())
                .limit(anzahl)
                .toList();

        return new StartseitenTeaser(gefiltert, verfuegbareKantone, filter, !kandidaten.isEmpty());
    }

    private static Kanton parseKanton(String code) {
        if (code == null || code.isBlank()) return null;
        try {
            return Kanton.valueOf(code.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /**
     * Aufbereitete Schaufenster-Ansicht einer Marke: Marken-Kopf (Name + Logo),
     * nach Kanton gruppierte Engagements und die Filter-Optionen. Kanton- und
     * Branche-Filter wirken kombiniert; die Filter-Optionen kommen stets aus dem
     * ungefilterten Set, bleiben also vollständig.
     */
    public SchaufensterAnsicht findeSchaufenster(String slug, String kantonCode, Branche branche) {
        Organisation org = orgRepository.findBySlug(slug)
                .orElseThrow(() -> new NotFoundException("Organisation nicht gefunden: " + slug));
        if (!org.getStatus().istSichtbar()) {
            throw new NotFoundException("Organisation nicht gefunden: " + slug);
        }
        List<EngagementAnsicht> daten = engagementAbfragen.findeVeroeffentlichteNachSponsor(org.getId());
        List<EngagementView> alle = mitLogos(daten, findeProjektCoverUrls(daten));
        String logoUrl = logoLookup.findeLogoUrl(org.getId()).orElse(null);
        return SchaufensterAnsicht.erstelle(org.getName(), slug, logoUrl, alle, kantonCode, branche);
    }

    private List<EngagementView> mitLogos(List<EngagementAnsicht> engagements, Map<UUID, String> coverUrls) {
        Map<UUID, String> logoCache = new HashMap<>();
        return engagements.stream().map(engagement -> {
                    EngagementView view = EngagementView.von(engagement, logoCache.computeIfAbsent(
                            engagement.vereinId(), id -> logoLookup.findeLogoUrl(id).orElse(null)));
                    return view.mitProjektCoverUrl(coverUrls.get(engagement.projektId()));
                })
                .toList();
    }

    private Map<UUID, String> findeProjektCoverUrls(List<EngagementAnsicht> engagements) {
        List<UUID> projektIds = engagements.stream()
                .map(EngagementAnsicht::projektId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        return projektIds.isEmpty() ? Map.of() : projektCoverLookup.findeCoverUrls(projektIds);
    }
}
