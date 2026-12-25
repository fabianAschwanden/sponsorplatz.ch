package ch.sponsorplatz.engagement.adapter.out.persistenz;

import ch.sponsorplatz.engagement.application.EngagementErinnerung;
import ch.sponsorplatz.engagement.application.CockpitEngagement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface EngagementRepository extends JpaRepository<EngagementEntity, UUID> {

    @Query("select e.id from EngagementEntity e where e.anfrageId = :anfrageId")
    Optional<UUID> findeIdNachAnfrage(@Param("anfrageId") UUID anfrageId);

    @Query("""
            select distinct e from EngagementEntity e
              join fetch e.verein
              join fetch e.sponsor
              join fetch e.paket p
              join fetch p.projekt
              left join fetch e.gegenleistungen
             where e.veroeffentlicht = true
                and e.verein.status in (
                    ch.sponsorplatz.organisation.OrgStatus.VERIFIED,
                    ch.sponsorplatz.organisation.OrgStatus.ACTIVE)
                and e.sponsor.status in (
                    ch.sponsorplatz.organisation.OrgStatus.VERIFIED,
                    ch.sponsorplatz.organisation.OrgStatus.ACTIVE)
             order by e.erstelltAm desc
            """)
    List<EngagementEntity> findeVeroeffentlichte();

    @Query("""
            select distinct e from EngagementEntity e
              join fetch e.verein
              join fetch e.sponsor
              join fetch e.paket p
              join fetch p.projekt
              left join fetch e.gegenleistungen
             where e.veroeffentlicht = true and e.sponsor.id = :sponsorId
                and e.verein.status in (
                    ch.sponsorplatz.organisation.OrgStatus.VERIFIED,
                    ch.sponsorplatz.organisation.OrgStatus.ACTIVE)
                and e.sponsor.status in (
                    ch.sponsorplatz.organisation.OrgStatus.VERIFIED,
                    ch.sponsorplatz.organisation.OrgStatus.ACTIVE)
             order by e.erstelltAm desc
            """)
    List<EngagementEntity> findeVeroeffentlichteNachSponsor(@Param("sponsorId") UUID sponsorId);

    @Query("""
            select distinct e from EngagementEntity e
              join fetch e.verein
              join fetch e.sponsor
              left join fetch e.beteiligungen b
              left join fetch b.sponsor
             where e.veroeffentlicht = true
               and e.schaufensterFreigegeben = true
               and e.verein.status in (
                    ch.sponsorplatz.organisation.OrgStatus.VERIFIED,
                    ch.sponsorplatz.organisation.OrgStatus.ACTIVE)
               and e.sponsor.status in (
                    ch.sponsorplatz.organisation.OrgStatus.VERIFIED,
                    ch.sponsorplatz.organisation.OrgStatus.ACTIVE)
             order by e.erstelltAm desc
            """)
    List<EngagementEntity> findeFreigegebeneFuerSchaufenster();

    @Query("""
            select distinct e from EngagementEntity e
              join fetch e.verein
              join fetch e.sponsor
              join fetch e.paket p
              join fetch p.projekt
              left join fetch e.gegenleistungen
              where e.verein.id = :organisationId or e.sponsor.id = :organisationId
                 or exists (
                     select b.id from EngagementBeteiligungEntity b
                      where b.engagement.id = e.id
                        and b.sponsor.id = :organisationId
                        and b.status <> ch.sponsorplatz.engagement.domain.EngagementBeteiligungStatus.ABGELEHNT
                 )
             order by e.erstelltAm desc
            """)
    List<EngagementEntity> findeNachOrganisation(@Param("organisationId") UUID organisationId);

    @Query("""
            select distinct e from EngagementEntity e
              join fetch e.verein
              join fetch e.sponsor
              join fetch e.paket p
              join fetch p.projekt
              left join fetch e.gegenleistungen
             where e.id = :id
            """)
    Optional<EngagementEntity> findeNachId(@Param("id") UUID id);

    @Query("select e.anfrageId, e.id from EngagementEntity e where e.anfrageId in :anfrageIds")
    List<Object[]> findeIdPaareNachAnfragen(@Param("anfrageIds") Collection<UUID> anfrageIds);

    @Query("""
            select new ch.sponsorplatz.engagement.application.CockpitEngagement(
                e.id, e.verein.name, e.paket.name,
                case when e.sponsor.id = :sponsorId then e.betragChf else b.betragChf end)
              from EngagementEntity e
              left join e.beteiligungen b
                on b.sponsor.id = :sponsorId
               and b.status = ch.sponsorplatz.engagement.domain.EngagementBeteiligungStatus.ZUGESAGT
             where e.sponsor.id = :sponsorId or b.id is not null
             order by e.erstelltAm desc
            """)
    List<CockpitEngagement> findeCockpitEngagements(@Param("sponsorId") UUID sponsorId);

    @Query("""
            select sum(case when e.sponsor.id = :sponsorId then e.betragChf else b.betragChf end)
              from EngagementEntity e
              left join e.beteiligungen b
                on b.sponsor.id = :sponsorId
               and b.status = ch.sponsorplatz.engagement.domain.EngagementBeteiligungStatus.ZUGESAGT
             where e.sponsor.id = :sponsorId or b.id is not null
            """)
    List<java.math.BigDecimal> summiereCockpitBetrag(@Param("sponsorId") UUID sponsorId);

    @Query("""
            select new ch.sponsorplatz.engagement.application.EngagementErinnerung(
                e.id, e.sponsor.id, e.sponsor.slug, e.sponsor.name, e.verein.name, e.laufzeitBis,
                (e.erinnerungGesendetAm is not null), (e.erinnerungMailGesendetAm is not null))
              from EngagementEntity e
             where e.status = ch.sponsorplatz.engagement.domain.EngagementStatus.ZUGESAGT
               and e.laufzeitBis between :heute and :spaetestens
               and (e.erinnerungGesendetAm is null or e.erinnerungMailGesendetAm is null)
            """)
    List<EngagementErinnerung> findeFaelligeErinnerungen(
            @Param("heute") LocalDate heute, @Param("spaetestens") LocalDate spaetestens);

    @Modifying
    @Query("""
            update EngagementEntity e
               set e.erinnerungGesendetAm = :zeitpunkt
             where e.id = :engagementId
               and e.erinnerungGesendetAm is null
            """)
    int markiereBenachrichtigungGesendet(
            @Param("engagementId") UUID engagementId, @Param("zeitpunkt") Instant zeitpunkt);

    @Modifying
    @Query("""
            update EngagementEntity e
               set e.erinnerungMailSperreToken = :token,
                   e.erinnerungMailSperreBis = :reserviertBis
             where e.id = :engagementId
               and e.erinnerungMailGesendetAm is null
               and (e.erinnerungMailSperreBis is null or e.erinnerungMailSperreBis <= :jetzt)
            """)
    int reserviereErinnerungsmail(
            @Param("engagementId") UUID engagementId,
            @Param("token") UUID token,
            @Param("jetzt") Instant jetzt,
            @Param("reserviertBis") Instant reserviertBis);

    @Modifying
    @Query("""
            update EngagementEntity e
               set e.erinnerungMailGesendetAm = :zeitpunkt,
                   e.erinnerungMailSperreToken = null,
                   e.erinnerungMailSperreBis = null
             where e.id = :engagementId
               and e.erinnerungMailSperreToken = :token
               and e.erinnerungMailGesendetAm is null
            """)
    int markiereErinnerungsmailGesendet(
            @Param("engagementId") UUID engagementId,
            @Param("token") UUID token,
            @Param("zeitpunkt") Instant zeitpunkt);

    @Modifying
    @Query("""
            update EngagementEntity e
               set e.erinnerungMailSperreToken = null,
                   e.erinnerungMailSperreBis = null
             where e.id = :engagementId
               and e.erinnerungMailSperreToken = :token
            """)
    int loeseErinnerungsmailReservierung(
            @Param("engagementId") UUID engagementId, @Param("token") UUID token);

    @Query(value = """
            WITH RECURSIVE elternkette(id, uebergeordnete_org_id) AS (
                SELECT id, uebergeordnete_org_id
                  FROM organisation
                 WHERE id = :sponsorId
                UNION ALL
                SELECT o.id, o.uebergeordnete_org_id
                  FROM organisation o
                  JOIN elternkette e ON e.uebergeordnete_org_id = o.id
            )
            SELECT DISTINCT u.id, u.email, u.sprache
              FROM mitgliedschaft m
              JOIN app_user u ON u.id = m.user_id
             WHERE m.org_id IN (SELECT id FROM elternkette)
               AND m.rolle IN ('ORG_OWNER', 'ORG_EDITOR')
               AND u.aktiv = TRUE
             ORDER BY u.email
            """, nativeQuery = true)
    List<Object[]> findeBearbeitungsberechtigteMitgliederInHierarchie(@Param("sponsorId") UUID sponsorId);
}
