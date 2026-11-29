package ch.sponsorplatz.engagement;

import ch.sponsorplatz.anfrage.AnfrageStatus;
import ch.sponsorplatz.anfrage.SponsoringAnfrage;
import ch.sponsorplatz.anfrage.SponsoringAnfrageRepository;
import ch.sponsorplatz.organisation.Branche;
import ch.sponsorplatz.organisation.Kanton;
import ch.sponsorplatz.organisation.Organisation;
import ch.sponsorplatz.organisation.OrganisationRepository;
import ch.sponsorplatz.organisation.OrgStatus;
import ch.sponsorplatz.shared.exception.NotFoundException;
import ch.sponsorplatz.shared.medien.OrganisationLogoLookup;
import ch.sponsorplatz.shared.medien.ProjektCoverLookup;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Liefert öffentlich sichtbare Engagements — abgeleitet aus {@link SponsoringAnfrage}
 * mit Status {@link AnfrageStatus#ANGENOMMEN}.
 */
@Service
@Transactional(readOnly = true)
public class EngagementService {

    private final SponsoringAnfrageRepository anfrageRepository;
    private final OrganisationRepository orgRepository;
    private final OrganisationLogoLookup logoLookup;
    private final ProjektCoverLookup projektCoverLookup;

    public EngagementService(SponsoringAnfrageRepository anfrageRepository,
                             OrganisationRepository orgRepository,
                             OrganisationLogoLookup logoLookup,
                             ProjektCoverLookup projektCoverLookup) {
        this.anfrageRepository = anfrageRepository;
        this.orgRepository = orgRepository;
        this.logoLookup = logoLookup;
        this.projektCoverLookup = projektCoverLookup;
    }

    /** Obergrenze der Kandidaten für den Startseiten-Teaser (genug Kanton-Vielfalt vor dem Limit). */
    private static final int TEASER_KANDIDATEN = 200;

    /**
     * Engagement-Teaser für die anonyme Startseite: optional nach Kanton gefiltert,
     * auf {@code anzahl} limitiert, plus die für die Inline-Auswahlbox verfügbaren
     * Kantone (aus dem ungefilterten Kandidaten-Set, damit die Box vollständig bleibt).
     * Nur ANGENOMMEN-Anfragen, neueste zuerst.
     */
    public StartseitenTeaser findeStartseitenEngagements(String kantonCode, int anzahl) {
        List<SponsoringAnfrage> anfragen = anfrageRepository.findNeuesteNachStatus(
                AnfrageStatus.ANGENOMMEN, oeffentlicheOrgStati(), PageRequest.of(0, TEASER_KANDIDATEN));
        Map<UUID, String> coverUrls = findeProjektCoverUrls(anfragen);
        List<EngagementView> kandidaten = mitLogos(anfragen, coverUrls);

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
     * Mappt Anfragen auf Views und reichert sie mit Verein-Logo- und Projekt-Cover-URL an.
     * Logos werden pro Verein nur einmal nachgeschlagen, weil ein Verein mehrfach vorkommen kann.
     */
    private List<EngagementView> mitLogos(List<SponsoringAnfrage> anfragen, Map<UUID, String> coverUrls) {
        Map<UUID, String> logoCache = new HashMap<>();
        return anfragen.stream().map(a -> {
                    EngagementView view = EngagementView.von(a, logoCache.computeIfAbsent(
                            EngagementView.vereinVon(a).getId(),
                            id -> logoLookup.findeLogoUrl(id).orElse(null)));
                    UUID projektId = projektId(a);
                    return view.mitProjektCoverUrl(projektId == null ? null : coverUrls.get(projektId));
                })
                .toList();
    }

    private Map<UUID, String> findeProjektCoverUrls(List<SponsoringAnfrage> anfragen) {
        List<UUID> projektIds = anfragen.stream()
                .map(EngagementService::projektId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        return projektIds.isEmpty() ? Map.of() : projektCoverLookup.findeCoverUrls(projektIds);
    }

    private static UUID projektId(SponsoringAnfrage anfrage) {
        if (anfrage.getPaket() == null || anfrage.getPaket().getProjekt() == null) {
            return null;
        }
        return anfrage.getPaket().getProjekt().getId();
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
        List<EngagementView> alle = mitLogos(
                anfrageRepository.findByAnfragenderOrgIdAndStatusOrderByCreatedAtDesc(
                        org.getId(), AnfrageStatus.ANGENOMMEN, oeffentlicheOrgStati()), Map.of());
        String logoUrl = logoLookup.findeLogoUrl(org.getId()).orElse(null);
        return SchaufensterAnsicht.erstelle(org.getName(), slug, logoUrl, alle, kantonCode, branche);
    }

    private Set<OrgStatus> oeffentlicheOrgStati() {
        return OrgStatus.SICHTBAR;
    }
}
