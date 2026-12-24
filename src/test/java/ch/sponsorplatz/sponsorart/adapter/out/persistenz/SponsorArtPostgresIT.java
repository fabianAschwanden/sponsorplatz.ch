package ch.sponsorplatz.sponsorart.adapter.out.persistenz;

import ch.sponsorplatz.sponsorart.application.SponsorArtSpeicherPort;
import ch.sponsorplatz.sponsorart.domain.MarkenProgramm;
import ch.sponsorplatz.sponsorart.domain.SponsorArt;
import ch.sponsorplatz.shared.config.BetriebsUmgebung;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@ActiveProfiles("prod")
class SponsorArtPostgresIT {

    static {
        BetriebsUmgebung.bereit();
    }

    @DynamicPropertySource
    static void betriebswerte(DynamicPropertyRegistry registry) {
        BetriebsUmgebung.eintragen(registry, "sponsorart_postgres");
    }

    @Autowired private JdbcTemplate jdbc;
    @Autowired private SponsorArtSpeicherPort speicher;

    @Test
    void speichertSponsorArtMarktgebietProgrammeUndLegacySponsor() {
        UUID markeId = UUID.randomUUID();
        UUID agenturId = UUID.randomUUID();
        UUID legacyId = UUID.randomUUID();
        UUID regionId = UUID.randomUUID();
        legeOrganisationAn(markeId, "Beispielmarke");
        legeOrganisationAn(agenturId, "Beispielagentur");
        legeOrganisationAn(legacyId, "Beispielpartner");
        jdbc.update("insert into region (id, code, name) values (?, ?, ?)",
                regionId, "region-" + regionId, "Beispielregion");

        speicher.setzeArtAusPilot(markeId, SponsorArt.MARKE);
        speicher.speichereProfil(agenturId, SponsorArt.AGENTUR, markeId, Set.of(regionId));
        UUID programmId = speicher.legeProgrammAn(new MarkenProgramm(
                UUID.randomUUID(), markeId, "Beispielprogramm", "Neutrales Beispiel", true));
        speicher.speichereTeilnahmen(agenturId, Set.of(programmId));

        SponsorArtSpeicherPort.SponsorProfilDaten agentur = speicher.findeProfil(agenturId).orElseThrow();
        assertThat(agentur.art()).isEqualTo(SponsorArt.AGENTUR);
        assertThat(agentur.markeId()).isEqualTo(markeId);
        assertThat(agentur.marktgebiete()).containsExactly(regionId);
        assertThat(agentur.programmIds()).containsExactly(programmId);
        assertThat(speicher.findeProfil(legacyId)).isEmpty();
        assertThat(speicher.findeProgramme(markeId)).singleElement()
                .satisfies(programm -> {
                    assertThat(programm.aktiv()).isTrue();
                    assertThat(programm.name()).isEqualTo("Beispielprogramm");
                });
    }

    private void legeOrganisationAn(UUID id, String name) {
        jdbc.update("""
                insert into organisation (id, typ, name, slug, status, sponsor_branche)
                values (?, 'UNTERNEHMEN', ?, ?, 'VERIFIED', 'ANDERE')
                """, id, name, "sponsorart-" + id);
    }
}
