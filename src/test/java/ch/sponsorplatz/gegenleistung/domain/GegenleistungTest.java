package ch.sponsorplatz.gegenleistung.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GegenleistungTest {

    @Test
    void uebernimmtAktivitaetVomKatalogtyp() {
        Gegenleistung aktiv = new Gegenleistung(
                new GegenleistungTyp("stand", true, 0), 30, null, "Einmal pro Saison", 0);
        Gegenleistung passiv = new Gegenleistung(
                new GegenleistungTyp("trikot", false, 6), 300, "Mitglieder", "Während der Saison", 1);

        assertThat(aktiv.aktiv()).isTrue();
        assertThat(passiv.aktiv()).isFalse();
    }

    @Test
    void lehntUnbekanntenTypAb() {
        assertThatThrownBy(() -> new GegenleistungTyp("unbekannt", true, 0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void nutztDenBestehendenPilotUebersetzungsschluesselAuchFuerDenQrCodeTyp() {
        assertThat(GegenleistungCode.namensSchluessel("qr-wettbewerb"))
                .isEqualTo("pilot.gegenleistung.qr");
    }

    @Test
    void paketOhneGegenleistungWirdAbgelehnt() {
        assertThatThrownBy(() -> new GegenleistungPaket(java.util.UUID.randomUUID(), java.util.List.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Mindestens eine");
    }

    @Test
    void zaehltAktiveUndPassiveGegenleistungenUndIstNurMitAktiverLeistungAktivierbar() {
        var aktivierbarkeit = GegenleistungPaket.berechneAktivierbarkeit(
                java.util.List.of(true, false, true));

        assertThat(aktivierbarkeit.aktiveAnzahl()).isEqualTo(2);
        assertThat(aktivierbarkeit.passiveAnzahl()).isEqualTo(1);
        assertThat(aktivierbarkeit.aktivierbar()).isTrue();
        assertThat(GegenleistungPaket.berechneAktivierbarkeit(java.util.List.of(false))
                .aktivierbar()).isFalse();
        assertThat(GegenleistungPaket.berechneAktivierbarkeit(java.util.List.of())
                .aktivierbar()).isFalse();
    }

    @Test
    void lehntFehlendeReichweiteUndVerfuegbarkeitAb() {
        GegenleistungTyp typ = new GegenleistungTyp("stand", true, 0);

        assertThatThrownBy(() -> new Gegenleistung(typ, 0, null, "Einmal", 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Gegenleistung(typ, 10, null, " ", 0))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
