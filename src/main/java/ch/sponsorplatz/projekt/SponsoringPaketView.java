package ch.sponsorplatz.projekt;

import ch.sponsorplatz.gegenleistung.application.GegenleistungView;
import ch.sponsorplatz.gegenleistung.application.GegenleistungPaketUebersicht;
import ch.sponsorplatz.gegenleistung.domain.GegenleistungPaket;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Immutable View-DTO für Sponsoring-Pakete.
 */
public record SponsoringPaketView(
        UUID id,
        String name,
        String beschreibung,
        BigDecimal preisChf,
        boolean aktiv,
        List<GegenleistungView> gegenleistungen,
        int aktiveGegenleistungen,
        int passiveGegenleistungen,
        boolean aktivierbar
) {

    public SponsoringPaketView(
            UUID id, String name, String beschreibung, BigDecimal preisChf,
            boolean aktiv, List<GegenleistungView> gegenleistungen) {
        this(id, name, beschreibung, preisChf, aktiv, gegenleistungen, uebersicht(gegenleistungen));
    }

    private SponsoringPaketView(
            UUID id, String name, String beschreibung, BigDecimal preisChf,
            boolean aktiv, List<GegenleistungView> gegenleistungen, GegenleistungPaketUebersicht uebersicht) {
        this(id, name, beschreibung, preisChf, aktiv, gegenleistungen,
                uebersicht.aktiveAnzahl(), uebersicht.passiveAnzahl(), uebersicht.aktivierbar());
    }

    public static SponsoringPaketView von(SponsoringPaket paket, List<GegenleistungView> gegenleistungen) {
        return new SponsoringPaketView(
                paket.getId(),
                paket.getName(),
                paket.getBeschreibung(),
                paket.getPreisChf(),
                paket.isAktiv(),
                List.copyOf(gegenleistungen)
        );
    }

    public static SponsoringPaketView von(SponsoringPaket paket, GegenleistungPaketUebersicht uebersicht) {
        return new SponsoringPaketView(
                paket.getId(), paket.getName(), paket.getBeschreibung(), paket.getPreisChf(), paket.isAktiv(),
                uebersicht.gegenleistungen(), uebersicht.aktiveAnzahl(), uebersicht.passiveAnzahl(),
                uebersicht.aktivierbar());
    }

    private static GegenleistungPaketUebersicht uebersicht(List<GegenleistungView> gegenleistungen) {
        List<GegenleistungView> kopie = List.copyOf(gegenleistungen);
        var aktivierbarkeit = GegenleistungPaket.berechneAktivierbarkeit(
                kopie.stream().map(GegenleistungView::aktiv).toList());
        return new GegenleistungPaketUebersicht(kopie, aktivierbarkeit.aktiveAnzahl(),
                aktivierbarkeit.passiveAnzahl(), aktivierbarkeit.aktivierbar());
    }
}
