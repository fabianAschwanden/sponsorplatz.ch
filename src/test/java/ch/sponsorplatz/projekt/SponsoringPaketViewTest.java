package ch.sponsorplatz.projekt;

import ch.sponsorplatz.gegenleistung.application.GegenleistungView;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class SponsoringPaketViewTest {

    /** VIEW-05: Mapping eines SponsoringPaket-Records. */
    @Test
    void mappingEinesPakets() {
        UUID paketId = UUID.randomUUID();

        SponsoringPaket paket = new SponsoringPaket();
        paket.setId(paketId);
        paket.setName("Gold");
        paket.setBeschreibung("Logo auf Trikot");
        paket.setPreisChf(new BigDecimal("5000"));
        paket.setAktiv(true);

        SponsoringPaketView view = SponsoringPaketView.von(paket, List.of());

        assertThat(view.id()).isEqualTo(paketId);
        assertThat(view.name()).isEqualTo("Gold");
        assertThat(view.beschreibung()).isEqualTo("Logo auf Trikot");
        assertThat(view.preisChf()).isEqualByComparingTo(new BigDecimal("5000"));
        assertThat(view.aktiv()).isTrue();
        assertThat(view.gegenleistungen()).isEmpty();
        assertThat(view.aktiveGegenleistungen()).isZero();
        assertThat(view.passiveGegenleistungen()).isZero();
        assertThat(view.aktivierbar()).isFalse();
    }

    @Test
    void berechnetAktivierbarkeitAusDenKatalogtypen() {
        SponsoringPaket paket = new SponsoringPaket();
        paket.setName("Beispielpaket");
        List<GegenleistungView> gegenleistungen = List.of(
                new GegenleistungView("stand", "pilot.gegenleistung.stand", true, 30, null, "Einmal", 0),
                new GegenleistungView("trikot", "pilot.gegenleistung.trikot", false, 200, null, "Saison", 1));

        SponsoringPaketView view = SponsoringPaketView.von(paket, gegenleistungen);

        assertThat(view.aktiveGegenleistungen()).isEqualTo(1);
        assertThat(view.passiveGegenleistungen()).isEqualTo(1);
        assertThat(view.aktivierbar()).isTrue();
    }
}
