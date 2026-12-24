package ch.sponsorplatz.gegenleistung.application;

import ch.sponsorplatz.gegenleistung.domain.Gegenleistung;
import ch.sponsorplatz.gegenleistung.domain.GegenleistungPaket;
import ch.sponsorplatz.gegenleistung.domain.GegenleistungTyp;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class GegenleistungServiceTest {

    private final GegenleistungAblage ablage = mock(GegenleistungAblage.class);
    private final GegenleistungService service = new GegenleistungService(ablage);

    @Test
    void verlangtMindestensEineGegenleistung() {
        assertThatThrownBy(() -> service.speichere(UUID.randomUUID(), List.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Mindestens eine");
    }

    @Test
    void lehntUnbekanntenTypAb() {
        assertThatThrownBy(() -> service.speichere(
                UUID.randomUUID(), List.of(new GegenleistungEingabe("unbekannt", 10, null, "Einmal"))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unbekannter");
    }

    @Test
    void speichertAktivitaetUndReihenfolgeAusKatalogtyp() {
        UUID paketId = UUID.randomUUID();
        GegenleistungTyp aktiv = new GegenleistungTyp("stand", true, 0);
        GegenleistungTyp passiv = new GegenleistungTyp("trikot", false, 6);
        when(ablage.findeTypen()).thenReturn(Map.of("stand", aktiv, "trikot", passiv));

        service.speichere(paketId, List.of(
                new GegenleistungEingabe("trikot", 200, null, "Saison"),
                new GegenleistungEingabe("stand", 50, "Anlassgäste", "Einmal")));

        verify(ablage).ersetzeFuerPaket(new GegenleistungPaket(paketId, List.of(
                new Gegenleistung(passiv, 200, null, "Saison", 0),
                new Gegenleistung(aktiv, 50, "Anlassgäste", "Einmal", 1))));
        assertThat(service.katalog()).isEmpty();
    }
}
