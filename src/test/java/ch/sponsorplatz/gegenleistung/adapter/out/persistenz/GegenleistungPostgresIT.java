package ch.sponsorplatz.gegenleistung.adapter.out.persistenz;

import ch.sponsorplatz.gegenleistung.application.AktivierbarkeitsFilter;
import ch.sponsorplatz.gegenleistung.application.GegenleistungEingabe;
import ch.sponsorplatz.gegenleistung.application.GegenleistungPaketAnwendung;
import ch.sponsorplatz.gegenleistung.application.GegenleistungView;
import ch.sponsorplatz.gegenleistung.domain.GegenleistungPaket;
import ch.sponsorplatz.projekt.SponsoringPaket;
import ch.sponsorplatz.shared.config.BetriebsUmgebung;
import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@ActiveProfiles("prod")
class GegenleistungPostgresIT {

    static {
        BetriebsUmgebung.bereit();
    }

    @DynamicPropertySource
    static void betriebswerte(DynamicPropertyRegistry registry) {
        BetriebsUmgebung.eintragen(registry, "gegenleistung_postgres");
    }

    @Autowired private JdbcTemplate jdbc;
    @Autowired private GegenleistungPaketAnwendung anwendung;
    @Autowired private AktivierbarkeitsFilter aktivierbarkeitsFilter;
    @Autowired private EntityManager entityManager;

    @BeforeEach
    void bereinigeDaten() {
        jdbc.update("delete from gegenleistung");
        jdbc.update("delete from sponsoring_paket");
        jdbc.update("delete from projekt");
        jdbc.update("delete from organisation");
    }

    @Test
    void katalogEnthaeltZehnTypenMitFestemAktivstatus() {
        Map<String, Boolean> aktiv = jdbc.query(
                "select code, aktiv from gegenleistung_typ order by position",
                (rs, zeile) -> Map.entry(rs.getString("code"), rs.getBoolean("aktiv")))
                .stream()
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));

        assertThat(aktiv).hasSize(10);
        assertThat(aktiv).containsAllEntriesOf(Map.of(
                "stand", true,
                "newsletter", true,
                "schnuppertraining", true,
                "qr-wettbewerb", true,
                "kurzauftritt", true,
                "mitgliedervorteil", true,
                "trikot", false,
                "bande", false,
                "website", false,
                "mitgliederversammlung", false));
    }

    @Test
    void speichertAenderungenUndReihenfolgeDerGegenleistungen() {
        UUID paketId = legePaketAn();
        anwendung.speichere(paketId, List.of(
                new GegenleistungEingabe("stand", 50, "Turniergäste", "Einmal pro Saison"),
                new GegenleistungEingabe("trikot", 200, null, "Während der Saison")));

        List<GegenleistungView> gespeichert = anwendung.findeNachPaket(paketId);
        assertThat(gespeichert).extracting(GegenleistungView::typCode)
                .containsExactly("stand", "trikot");
        assertThat(gespeichert.getFirst().aktiv()).isTrue();
        assertThat(gespeichert.get(1).aktiv()).isFalse();

        anwendung.speichere(paketId, List.of(
                new GegenleistungEingabe("trikot", 300, "Mitglieder", "Ganze Saison"),
                new GegenleistungEingabe("stand", 75, null, "Zwei Anlässe")));
        List<GegenleistungView> aktualisiert = anwendung.findeNachPaket(paketId);
        assertThat(aktualisiert).extracting(GegenleistungView::typCode)
                .containsExactly("trikot", "stand");
        assertThat(aktualisiert.getFirst().reichweitePersonen()).isEqualTo(300);
        assertThat(aktualisiert.getFirst().verfuegbarkeit()).isEqualTo("Ganze Saison");
        assertThat(aktualisiert).extracting(GegenleistungView::position).containsExactly(0, 1);
    }

    @Test
    void criteriaFilterStimmtMitDerDomainRegelFuerDieselbenPaketeUeberein() {
        UUID aktivierbar = legePaketAn();
        UUID passiv = legePaketAn();
        anwendung.speichere(aktivierbar,
                List.of(new GegenleistungEingabe("stand", 50, null, "Einmal")));
        anwendung.speichere(passiv,
                List.of(new GegenleistungEingabe("bande", 50, null, "Saison")));

        List<UUID> paketIds = List.of(aktivierbar, passiv);
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<UUID> query = cb.createQuery(UUID.class);
        Root<SponsoringPaket> paket = query.from(SponsoringPaket.class);
        Predicate filter = aktivierbarkeitsFilter.hatAktiveGegenleistung(paket.get("id"), query, cb);
        Set<UUID> abfrage = new HashSet<>(entityManager.createQuery(
                query.select(paket.get("id")).where(filter)).getResultList());
        Set<UUID> domain = paketIds.stream()
                .filter(paketId -> GegenleistungPaket.berechneAktivierbarkeit(
                        anwendung.findeNachPaket(paketId).stream().map(GegenleistungView::aktiv).toList())
                        .aktivierbar())
                .collect(Collectors.toSet());

        assertThat(abfrage).containsExactlyInAnyOrderElementsOf(domain);
        assertThat(abfrage).containsExactly(aktivierbar);
    }

    private UUID legePaketAn() {
        UUID organisationId = UUID.randomUUID();
        UUID projektId = UUID.randomUUID();
        UUID paketId = UUID.randomUUID();
        jdbc.update("""
                insert into organisation (id, typ, name, slug, branche, status)
                values (?, 'VEREIN', 'Beispielverein', ?, 'SPORT', 'VERIFIED')
                """, organisationId, "gegenleistung-" + organisationId);
        jdbc.update("""
                insert into projekt (id, org_id, name, slug)
                values (?, ?, 'Beispielprojekt', ?)
                """, projektId, organisationId, "projekt-" + projektId);
        jdbc.update("""
                insert into sponsoring_paket (id, projekt_id, name)
                values (?, ?, 'Beispielpaket')
                """, paketId, projektId);
        return paketId;
    }
}
