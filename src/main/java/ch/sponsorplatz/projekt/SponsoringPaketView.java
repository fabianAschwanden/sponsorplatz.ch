package ch.sponsorplatz.projekt;

import ch.sponsorplatz.gegenleistung.application.GegenleistungView;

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
        List<GegenleistungView> gegenleistungen
) {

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
}
