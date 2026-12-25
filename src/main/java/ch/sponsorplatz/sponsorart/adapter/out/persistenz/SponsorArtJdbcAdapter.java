package ch.sponsorplatz.sponsorart.adapter.out.persistenz;

import ch.sponsorplatz.organisation.OrgStatus;
import ch.sponsorplatz.sponsorart.application.SponsorArtSpeicherPort;
import ch.sponsorplatz.sponsorart.domain.MarkenProgramm;
import ch.sponsorplatz.sponsorart.domain.SponsorArt;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Repository
public class SponsorArtJdbcAdapter implements SponsorArtSpeicherPort {

    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate namedJdbc;

    public SponsorArtJdbcAdapter(JdbcTemplate jdbc, NamedParameterJdbcTemplate namedJdbc) {
        this.jdbc = jdbc;
        this.namedJdbc = namedJdbc;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<SponsorProfilDaten> findeProfil(UUID organisationId) {
        List<ProfilKopf> profile = jdbc.query("""
                select sponsor_art, marke_id
                  from sponsor_profil
                 where organisation_id = ?
                """, (rs, row) -> new ProfilKopf(
                rs.getString("sponsor_art") == null ? null : SponsorArt.valueOf(rs.getString("sponsor_art")),
                rs.getObject("marke_id", UUID.class)), organisationId);
        return profile.stream().findFirst().map(kopf -> new SponsorProfilDaten(
                kopf.art(),
                kopf.markeId(),
                findeIds("select region_id from sponsor_marktgebiet where organisation_id = ?", organisationId),
                findeIds("select programm_id from sponsor_programm where sponsor_id = ?", organisationId)));
    }

    @Override
    @Transactional(readOnly = true)
    public List<LokalerPartnerView> findeGepruefteLokalePartner() {
        return namedJdbc.query(
                """
                        select o.id, o.slug, o.name
                          from sponsor_profil p
                          join organisation o on o.id = p.organisation_id
                         where p.sponsor_art = 'LOKALER_PARTNER'
                           and o.status in (:sichtbareStati)
                         order by o.name, o.id
                        """,
                Map.of("sichtbareStati", sichtbareStatusWerte()),
                (rs, row) -> new LokalerPartnerView(
                        rs.getObject("id", UUID.class),
                        rs.getString("slug"),
                        rs.getString("name")));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<LokalerPartnerView> findeGeprueftenLokalenPartner(UUID organisationId) {
        return namedJdbc.query(
                """
                        select o.id, o.slug, o.name
                          from sponsor_profil p
                          join organisation o on o.id = p.organisation_id
                         where p.organisation_id = :organisationId
                           and p.sponsor_art = 'LOKALER_PARTNER'
                           and o.status in (:sichtbareStati)
                        """,
                Map.of(
                        "organisationId", organisationId,
                        "sichtbareStati", sichtbareStatusWerte()),
                (rs, row) -> new LokalerPartnerView(
                        rs.getObject("id", UUID.class),
                        rs.getString("slug"),
                        rs.getString("name"))).stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<SponsorMarkeView> findeMarken() {
        return jdbc.query("""
                select p.organisation_id, o.slug, o.name, p.marke_pilot_zugang
                  from sponsor_profil p
                  join organisation o on o.id = p.organisation_id
                 where p.sponsor_art = 'MARKE' and o.status = 'VERIFIED'
                 order by o.name
                """, (rs, row) -> new SponsorMarkeView(
                rs.getObject("organisation_id", UUID.class),
                rs.getString("slug"),
                rs.getString("name"),
                rs.getBoolean("marke_pilot_zugang")));
    }

    @Override
    @Transactional(readOnly = true)
    public List<SponsorMarkeView> findeMarkenFuerVerwaltung() {
        return jdbc.query("""
                select p.organisation_id, o.slug, o.name, p.marke_pilot_zugang
                  from sponsor_profil p
                  join organisation o on o.id = p.organisation_id
                 where p.sponsor_art = 'MARKE'
                 order by o.name
                """, (rs, row) -> new SponsorMarkeView(
                rs.getObject("organisation_id", UUID.class),
                rs.getString("slug"),
                rs.getString("name"),
                rs.getBoolean("marke_pilot_zugang")));
    }

    @Override
    @Transactional(readOnly = true)
    public List<AgenturMarktgebietDaten> findeAgenturenFuerMarke(UUID markeId) {
        return jdbc.query("""
                WITH RECURSIVE marke_hierarchie(id) AS (
                    SELECT id
                      FROM organisation
                     WHERE id = ?
                    UNION ALL
                    SELECT kind.id
                      FROM organisation kind
                      JOIN marke_hierarchie eltern ON kind.uebergeordnete_org_id = eltern.id
                )
                SELECT p.organisation_id AS agentur_id,
                       o.slug,
                       o.name,
                       mg.region_id AS marktgebiet_id,
                       r.name AS marktgebiet
                  FROM sponsor_profil p
                  JOIN organisation o ON o.id = p.organisation_id
                  LEFT JOIN sponsor_marktgebiet mg ON mg.organisation_id = p.organisation_id
                  LEFT JOIN region r ON r.id = mg.region_id
                 WHERE p.sponsor_art = 'AGENTUR'
                   AND p.marke_id IN (SELECT id FROM marke_hierarchie)
                   AND o.status IN ('VERIFIED', 'ACTIVE')
                 ORDER BY o.name, r.name
                """, (rs, row) -> new AgenturMarktgebietDaten(
                rs.getObject("agentur_id", UUID.class),
                rs.getString("slug"),
                rs.getString("name"),
                rs.getObject("marktgebiet_id", UUID.class),
                rs.getString("marktgebiet")), markeId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<MarkenProgramm> findeProgramme(UUID markeId) {
        return jdbc.query("""
                select id, marke_id, name, beschreibung, aktiv
                  from markenprogramm
                 where marke_id = ?
                 order by name, id
                """, (rs, row) -> new MarkenProgramm(
                rs.getObject("id", UUID.class),
                rs.getObject("marke_id", UUID.class),
                rs.getString("name"),
                rs.getString("beschreibung"),
                rs.getBoolean("aktiv")), markeId);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<MarkenProgramm> findeProgramm(UUID programmId) {
        return jdbc.query("""
                select id, marke_id, name, beschreibung, aktiv
                  from markenprogramm
                 where id = ?
                """, (rs, row) -> new MarkenProgramm(
                rs.getObject("id", UUID.class),
                rs.getObject("marke_id", UUID.class),
                rs.getString("name"),
                rs.getString("beschreibung"),
                rs.getBoolean("aktiv")), programmId).stream().findFirst();
    }

    @Override
    @Transactional
    public void speichereProfil(
            UUID organisationId, SponsorArt art, UUID markeId, Set<UUID> marktgebiete) {
        String artName = art == null ? null : art.name();
        int aktualisiert = jdbc.update("""
                update sponsor_profil
                   set sponsor_art = ?, marke_id = ?
                 where organisation_id = ?
                """, artName, markeId, organisationId);
        if (aktualisiert == 0) {
            jdbc.update("""
                    insert into sponsor_profil (organisation_id, sponsor_art, marke_id, marke_pilot_zugang)
                    values (?, ?, ?, false)
                    """, organisationId, artName, markeId);
        }

        jdbc.update("delete from sponsor_marktgebiet where organisation_id = ?", organisationId);
        for (UUID regionId : marktgebiete) {
            jdbc.update("""
                    insert into sponsor_marktgebiet (organisation_id, region_id)
                    values (?, ?)
                    """, organisationId, regionId);
        }
    }

    @Override
    @Transactional
    public void setzeArtAusPilot(UUID organisationId, SponsorArt art) {
        int aktualisiert = jdbc.update("""
                update sponsor_profil
                   set sponsor_art = ?
                 where organisation_id = ?
                """, art.name(), organisationId);
        if (aktualisiert == 0) {
            jdbc.update("""
                    insert into sponsor_profil (organisation_id, sponsor_art, marke_pilot_zugang)
                    values (?, ?, false)
                    """, organisationId, art.name());
        }
    }

    @Override
    @Transactional
    public UUID legeProgrammAn(MarkenProgramm programm) {
        jdbc.update("""
                insert into markenprogramm (id, marke_id, name, beschreibung, aktiv)
                values (?, ?, ?, ?, true)
                """, programm.id(), programm.markeId(), programm.name(), programm.beschreibung());
        return programm.id();
    }

    @Override
    @Transactional
    public void setzeProgrammAktiv(UUID markeId, UUID programmId, boolean aktiv) {
        int aktualisiert = jdbc.update("""
                update markenprogramm
                   set aktiv = ?
                 where id = ? and marke_id = ?
                """, aktiv, programmId, markeId);
        if (aktualisiert == 0) {
            throw new IllegalArgumentException("Das Programm wurde für diese Marke nicht gefunden.");
        }
    }

    @Override
    @Transactional
    public void speichereTeilnahmen(UUID sponsorId, Set<UUID> programmIds) {
        jdbc.update("delete from sponsor_programm where sponsor_id = ?", sponsorId);
        for (UUID programmId : programmIds) {
            jdbc.update("""
                    insert into sponsor_programm (sponsor_id, programm_id)
                    values (?, ?)
                    """, sponsorId, programmId);
        }
    }

    @Override
    @Transactional
    public void setzePilotZugang(UUID markeId, boolean freigeschaltet) {
        int aktualisiert = jdbc.update("""
                update sponsor_profil
                   set marke_pilot_zugang = ?
                 where organisation_id = ? and sponsor_art = 'MARKE'
                """, freigeschaltet, markeId);
        if (aktualisiert == 0) {
            throw new IllegalArgumentException("Die Organisation ist keine Marke.");
        }
    }

    private Set<UUID> findeIds(String sql, UUID organisationId) {
        return new HashSet<>(jdbc.query(sql, (rs, row) -> rs.getObject(1, UUID.class), organisationId));
    }

    private static List<String> sichtbareStatusWerte() {
        return OrgStatus.SICHTBAR.stream().map(OrgStatus::name).toList();
    }

    private record ProfilKopf(SponsorArt art, UUID markeId) {
    }
}
