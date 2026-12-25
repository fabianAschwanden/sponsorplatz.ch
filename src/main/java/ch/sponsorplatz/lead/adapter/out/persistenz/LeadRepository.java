package ch.sponsorplatz.lead.adapter.out.persistenz;

import ch.sponsorplatz.lead.domain.LeadStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LeadRepository extends JpaRepository<LeadEntity, UUID> {

    String COCKPIT_ZUORDNUNG = """
            WITH zuordnung AS (
                SELECT l.besitzende_organisation_id AS sponsor_id,
                       l.status,
                       (
                           SELECT e.id
                             FROM vorteilsseite v
                             JOIN engagement e
                               ON e.verein_org_id = v.verein_id
                              AND (
                                  e.sponsor_org_id = v.partner_id
                                  OR EXISTS (
                                      SELECT 1
                                        FROM engagement_beteiligung b
                                       WHERE b.engagement_id = e.id
                                         AND b.sponsor_org_id = v.partner_id
                                         AND b.status = 'ZUGESAGT'
                                  )
                              )
                            WHERE l.quelle = 'VORTEILSSEITE'
                              AND l.bezug_art = 'VORTEILSSEITE'
                              AND l.bezug_id = v.id
                              AND v.partner_id = l.besitzende_organisation_id
                              AND (e.sponsor_org_id = :sponsorId OR EXISTS (
                                  SELECT 1
                                    FROM engagement_beteiligung b
                                   WHERE b.engagement_id = e.id
                                     AND b.sponsor_org_id = :sponsorId
                                     AND b.status = 'ZUGESAGT'
                              ))
                              AND e.laufzeit_von IS NOT NULL
                              AND e.laufzeit_bis IS NOT NULL
                              AND CAST(l.erstellt_am AS DATE) BETWEEN e.laufzeit_von AND e.laufzeit_bis
                            ORDER BY e.laufzeit_von DESC, e.id DESC
                            FETCH FIRST 1 ROW ONLY
                       ) AS engagement_id
                  FROM lead l
                 WHERE l.besitzende_organisation_id = :sponsorId
            )
            """;

    interface CockpitKontaktProjektion {
        UUID getEngagementId();

        Long getKontakte();

        Long getBeratungen();

        Long getKunden();
    }

    interface CockpitSummenProjektion {
        Long getKontakte();

        Long getBeratungen();

        Long getKunden();
    }

    interface AgenturCockpitProjektion {
        UUID getAgenturId();

        Long getKontakte();

        Long getBeratungen();

        Long getKunden();
    }

    @Query(value = COCKPIT_ZUORDNUNG + """
            SELECT engagement_id AS "engagementId",
                   COUNT(*) AS "kontakte",
                   SUM(CASE WHEN status = 'BERATUNG' THEN 1 ELSE 0 END) AS "beratungen",
                   SUM(CASE WHEN status = 'KUNDE' THEN 1 ELSE 0 END) AS "kunden"
              FROM zuordnung
             GROUP BY engagement_id
            """, nativeQuery = true)
    List<CockpitKontaktProjektion> zaehleCockpitKontakte(@Param("sponsorId") UUID sponsorId);

    @Query(value = COCKPIT_ZUORDNUNG + """
            SELECT COUNT(*) AS "kontakte",
                   SUM(CASE WHEN status = 'BERATUNG' THEN 1 ELSE 0 END) AS "beratungen",
                   SUM(CASE WHEN status = 'KUNDE' THEN 1 ELSE 0 END) AS "kunden"
              FROM zuordnung
             WHERE engagement_id IS NOT NULL
             GROUP BY sponsor_id
            """, nativeQuery = true)
    List<CockpitSummenProjektion> summiereCockpitKontakte(@Param("sponsorId") UUID sponsorId);

    @Query(value = """
            WITH RECURSIVE agentur_hierarchie(agentur_id, organisation_id, tiefe) AS (
                SELECT o.id, o.id, 0
                  FROM organisation o
                 WHERE o.id IN (:agenturIds)
                UNION ALL
                SELECT h.agentur_id, kind.id, h.tiefe + 1
                  FROM organisation kind
                  JOIN agentur_hierarchie h ON kind.uebergeordnete_org_id = h.organisation_id
            ),
            kontakt_hierarchie AS (
                SELECT l.id, h.agentur_id, l.status,
                       ROW_NUMBER() OVER (PARTITION BY l.id ORDER BY h.tiefe) AS rang
                  FROM agentur_hierarchie h
                  JOIN lead l ON l.besitzende_organisation_id = h.organisation_id
            )
            SELECT agentur_id AS "agenturId",
                   COUNT(*) AS "kontakte",
                   SUM(CASE WHEN status = 'BERATUNG' THEN 1 ELSE 0 END) AS "beratungen",
                   SUM(CASE WHEN status = 'KUNDE' THEN 1 ELSE 0 END) AS "kunden"
              FROM kontakt_hierarchie
             WHERE rang = 1
             GROUP BY agentur_id
            """, nativeQuery = true)
    List<AgenturCockpitProjektion> zaehleAgenturCockpitKontakte(@Param("agenturIds") List<UUID> agenturIds);

    List<LeadEntity> findByBesitzendeOrganisationIdOrderByErstelltAmDesc(UUID organisationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select lead from LeadEntity lead where lead.widerrufsTokenHash = :tokenHash")
    Optional<LeadEntity> findeUndSperreNachWiderrufsTokenHash(@Param("tokenHash") String tokenHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select lead from LeadEntity lead
            where lead.besitzendeOrganisationId = :organisationId and lead.id = :leadId
            """)
    Optional<LeadEntity> findeUndSperreStatus(
            @Param("organisationId") UUID organisationId, @Param("leadId") UUID leadId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select lead from LeadEntity lead
            where lead.status = :status and lead.erstelltAm < :stichtag
            order by lead.erstelltAm
            """)
    List<LeadEntity> findeUndSperreNeueKontakteVor(
            @Param("status") LeadStatus status, @Param("stichtag") Instant stichtag);
}
