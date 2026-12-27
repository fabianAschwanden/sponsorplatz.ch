package ch.sponsorplatz.pilotanfrage.application;

import ch.sponsorplatz.pilotanfrage.domain.Einwilligung;
import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrage;
import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrageRolle;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PilotAnfrageImportServiceTest {

    private static final UUID ADMIN_ID = UUID.randomUUID();

    @Mock private PilotAnfrageImportAblage ablage;
    @Mock private PilotAnfrageAdminRechtePort rechte;
    @Mock private PilotAnfrageImportProtokollPort protokoll;
    private PilotAnfrageImportService service;

    @BeforeEach
    void setUp() {
        service = new PilotAnfrageImportService(ablage, rechte, protokoll);
        when(rechte.istPlattformAdmin(ADMIN_ID)).thenReturn(true);
    }

    @Test
    void previewZaehlteNeueVorhandeneUndInnerhalbDerDateiDoppelteZeilen() {
        var erste = datensatz("1", "Beispielverein", "kontakt@example.org", true);
        var bereitsVorhanden = datensatz("2", "Weitere Organisation", "anderer@example.org", false);
        var doppelteIdentitaet = datensatz("3", "beispielverein", "KONTAKT@example.org", true);
        when(ablage.findeDoppelteQuellIds(List.of(erste, bereitsVorhanden, doppelteIdentitaet)))
                .thenReturn(Set.of("2"));

        var vorschau = service.pruefe(
                ADMIN_ID,
                new PilotAnfrageImportDatei(List.of(erste, bereitsVorhanden, doppelteIdentitaet), List.of()));

        assertThat(vorschau.neu()).isEqualTo(1);
        assertThat(vorschau.bereitsVorhanden()).isEqualTo(2);
        assertThat(vorschau.quellstatusAbweichend()).isEqualTo(1);
        assertThat(vorschau.ohnePlz()).isEqualTo(1);
    }

    @Test
    void blockiertUebernahmeMitFehlerzeilenOhneAusdruecklichesAuslassen() {
        var datensatz = datensatz("4", "Beispielverein", "kontakt@example.org", false);
        var fehler = new PilotAnfrageImportFehler(
                "5", "Weitere Organisation", "admin.pilotanfragen.import.fehler.rolle");
        var datei = new PilotAnfrageImportDatei(List.of(datensatz), List.of(fehler));

        assertThatThrownBy(() -> service.uebernehme(ADMIN_ID, datei, false))
                .isInstanceOf(PilotAnfrageImportFehlerzeilenException.class);

        verifyNoInteractions(ablage, protokoll);
    }

    @Test
    void uebernimmtGueltigeZeilenUndProtokolliertNurZaehlerUndQuellIds() {
        var neu = datensatz("6", "Beispielverein", "kontakt@example.org", true);
        var doppelt = datensatz("7", "Weitere Organisation", "anderer@example.org", false);
        var fehler = new PilotAnfrageImportFehler(
                "8", "Dritte Organisation", "admin.pilotanfragen.import.fehler.rolle");
        var datei = new PilotAnfrageImportDatei(List.of(neu, doppelt), List.of(fehler));
        when(ablage.findeDoppelteQuellIds(List.of(neu, doppelt))).thenReturn(Set.of("7"));

        var ergebnis = service.uebernehme(ADMIN_ID, datei, true);

        assertThat(ergebnis.uebernommen()).isEqualTo(1);
        assertThat(ergebnis.bereitsVorhanden()).isEqualTo(1);
        assertThat(ergebnis.fehlerAusgelassen()).isEqualTo(1);
        assertThat(ergebnis.quellstatusGeaendert()).isEqualTo(1);
        verify(ablage).speichereAlle(List.of(neu));
        verify(protokoll).protokolliere(ADMIN_ID, 1, 1, 1, 1, List.of("6"));
    }

    private PilotAnfrageImportDatensatz datensatz(
            String quellId, String organisationsName, String email, boolean statusAbweichend) {
        Instant zeitpunkt = Instant.parse("2026-12-01T10:00:00Z");
        PilotAnfrage anfrage = new PilotAnfrage(
                PilotAnfrageRolle.VEREIN,
                organisationsName,
                null,
                null,
                "",
                "Beispielort",
                "Beispiel",
                "Kontakt",
                email,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                false,
                zeitpunkt,
                zeitpunkt);
        return new PilotAnfrageImportDatensatz(
                quellId,
                anfrage,
                new Einwilligung("PILOT_ANFRAGE", "Beispielwortlaut", zeitpunkt),
                statusAbweichend);
    }
}
