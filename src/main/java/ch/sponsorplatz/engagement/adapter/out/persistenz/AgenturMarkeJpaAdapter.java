package ch.sponsorplatz.engagement.adapter.out.persistenz;

import ch.sponsorplatz.benutzer.AppUserRepository;
import ch.sponsorplatz.benutzer.PlatformRolle;
import ch.sponsorplatz.engagement.application.AgenturMarkeAblage;
import ch.sponsorplatz.organisation.MitgliedschaftRepository;
import ch.sponsorplatz.organisation.OrganisationRepository;
import ch.sponsorplatz.organisation.Rolle;
import ch.sponsorplatz.sponsorart.application.SponsorArtSpeicherPort;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Repository
public class AgenturMarkeJpaAdapter implements AgenturMarkeAblage {

    private static final Set<Rolle> ROLLEN = Set.of(
            Rolle.ORG_OWNER, Rolle.ORG_EDITOR, Rolle.ORG_VIEWER);
    private static final String ENGAGEMENT_KENNZAHLEN = """
            WITH RECURSIVE agentur_hierarchie(agentur_id, organisation_id, tiefe) AS (
                SELECT o.id, o.id, 0
                  FROM organisation o
                 WHERE o.id IN (:agenturIds)
                UNION ALL
                SELECT h.agentur_id, kind.id, h.tiefe + 1
                  FROM organisation kind
                  JOIN agentur_hierarchie h ON kind.uebergeordnete_org_id = h.organisation_id
            ),
            engagemente AS (
                SELECT h.agentur_id, e.id, e.betrag_chf
                  FROM agentur_hierarchie h
                  JOIN engagement e ON e.sponsor_org_id = h.organisation_id
                UNION ALL
                SELECT h.agentur_id, e.id, b.betrag_chf
                  FROM agentur_hierarchie h
                  JOIN engagement_beteiligung b ON b.sponsor_org_id = h.organisation_id
                   AND b.status = 'ZUGESAGT'
                  JOIN engagement e ON e.id = b.engagement_id
            ),
            summen AS (
                SELECT agentur_id, COUNT(DISTINCT id) AS engagemente, SUM(betrag_chf) AS betrag_chf
                  FROM engagemente
                 GROUP BY agentur_id
            )
            SELECT h.agentur_id,
                   COALESCE(s.engagemente, 0) AS engagemente,
                   COALESCE(s.betrag_chf, 0) AS betrag_chf
              FROM (SELECT DISTINCT agentur_id FROM agentur_hierarchie) h
              LEFT JOIN summen s ON s.agentur_id = h.agentur_id
             ORDER BY h.agentur_id
            """;

    private final OrganisationRepository organisationen;
    private final AppUserRepository benutzer;
    private final MitgliedschaftRepository mitgliedschaften;
    private final SponsorArtSpeicherPort sponsorArten;
    private final NamedParameterJdbcTemplate jdbc;

    public AgenturMarkeJpaAdapter(
            OrganisationRepository organisationen,
            AppUserRepository benutzer,
            MitgliedschaftRepository mitgliedschaften,
            SponsorArtSpeicherPort sponsorArten,
            NamedParameterJdbcTemplate jdbc) {
        this.organisationen = organisationen;
        this.benutzer = benutzer;
        this.mitgliedschaften = mitgliedschaften;
        this.sponsorArten = sponsorArten;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<OrganisationDaten> findeOrganisation(String slug) {
        return organisationen.findBySlug(slug).map(organisation -> {
            var profil = sponsorArten.findeProfil(organisation.getId());
            return new OrganisationDaten(
                    organisation.getId(),
                    organisation.getSlug(),
                    organisation.getName(),
                    profil.map(daten -> daten.art() != null && daten.art().name().equals("AGENTUR"))
                            .orElse(false),
                    profil.map(daten -> daten.art() != null && daten.art().name().equals("MARKE"))
                            .orElse(false));
        });
    }

    @Override
    @Transactional(readOnly = true)
    public boolean istDirektesMitglied(String email, UUID organisationId) {
        return findeBenutzerId(email)
                .map(userId -> mitgliedschaften.existsByUserIdAndOrgIdAndRolleIn(
                        userId, organisationId, ROLLEN))
                .orElse(false);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean istMitgliedInHierarchie(String email, UUID organisationId) {
        return findeBenutzerId(email)
                .map(userId -> benutzer.findById(userId)
                        .map(user -> user.getPlatformRolle() == PlatformRolle.PLATFORM_ADMIN
                                || mitgliedschaften.zaehleMitgliedschaftenInHierarchie(
                                        userId,
                                        organisationId,
                                        ROLLEN.stream().map(Rolle::name).toList()) > 0)
                        .orElse(false))
                .orElse(false);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AgenturDaten> findeAgenturenFuerMarke(UUID markeId) {
        Map<UUID, AgenturBuilder> agenturen = new LinkedHashMap<>();
        sponsorArten.findeAgenturenFuerMarke(markeId).forEach(daten -> {
            AgenturBuilder agentur = agenturen.computeIfAbsent(
                    daten.agenturId(), id -> new AgenturBuilder(id, daten.slug(), daten.name()));
            if (daten.marktgebietId() != null) {
                agentur.marktgebiete().putIfAbsent(
                        daten.marktgebietId(), new MarktgebietDaten(daten.marktgebietId(), daten.marktgebiet()));
            }
        });
        return agenturen.values().stream()
                .map(agentur -> new AgenturDaten(
                        agentur.id(), agentur.slug(), agentur.name(),
                        new ArrayList<>(agentur.marktgebiete().values())))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<EngagementKennzahlen> findeEngagementKennzahlen(List<UUID> agenturIds) {
        if (agenturIds.isEmpty()) {
            return List.of();
        }
        return jdbc.query(ENGAGEMENT_KENNZAHLEN, Map.of("agenturIds", agenturIds),
                (rs, row) -> new EngagementKennzahlen(
                        rs.getObject("agentur_id", UUID.class),
                        rs.getLong("engagemente"),
                        rs.getBigDecimal("betrag_chf")));
    }

    private Optional<UUID> findeBenutzerId(String email) {
        if (email == null || email.isBlank()) {
            return Optional.empty();
        }
        return benutzer.findByEmail(email.toLowerCase(Locale.ROOT)).map(user -> user.getId());
    }

    private static final class AgenturBuilder {
        private final UUID id;
        private final String slug;
        private final String name;
        private final Map<UUID, MarktgebietDaten> marktgebiete = new LinkedHashMap<>();

        private AgenturBuilder(UUID id, String slug, String name) {
            this.id = id;
            this.slug = slug;
            this.name = name;
        }

        UUID id() {
            return id;
        }

        String slug() {
            return slug;
        }

        String name() {
            return name;
        }

        Map<UUID, MarktgebietDaten> marktgebiete() {
            return marktgebiete;
        }
    }
}
