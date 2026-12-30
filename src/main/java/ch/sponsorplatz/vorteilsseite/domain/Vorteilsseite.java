package ch.sponsorplatz.vorteilsseite.domain;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public record Vorteilsseite(
        UUID id,
        UUID vereinId,
        UUID partnerId,
        Kurzlink kurzlink,
        boolean partnerinMitNamen,
        VorteilsseiteStatus status,
        Instant freigabeVereinAm,
        Instant freigabePartnerAm,
        String einloesenSchritte,
        List<Vorteil> vorteile) {

    private static final String NEUTRALE_PARTNERIN = "Versicherungspartnerin";

    public Vorteilsseite {
        Objects.requireNonNull(id);
        Objects.requireNonNull(vereinId);
        Objects.requireNonNull(partnerId);
        Objects.requireNonNull(kurzlink);
        Objects.requireNonNull(status);
        vorteile = List.copyOf(vorteile);
        if (status == VorteilsseiteStatus.FREIGEGEBEN
                && (freigabeVereinAm == null || freigabePartnerAm == null)) {
            throw new IllegalArgumentException("Eine Vorteilsseite braucht beide Freigaben.");
        }
        if (vorteile.stream().anyMatch(vorteil -> !vorteil.vorteilsseiteId().equals(id))) {
            throw new IllegalArgumentException("Ein Vorteil gehört zu einer anderen Vorteilsseite.");
        }
    }

    public boolean darfPartnerinMitNamenNennen() {
        return partnerinMitNamen && freigabeVereinAm != null && freigabePartnerAm != null;
    }

    public String oeffentlichePartnerinAnzeige(String partnerName) {
        return darfPartnerinMitNamenNennen() ? partnerName : NEUTRALE_PARTNERIN;
    }

    public Vorteilsseite mitInhalt(
            boolean neuePartnerinMitNamen, String neueEinloesenSchritte, List<Vorteil> neueVorteile) {
        return new Vorteilsseite(
                id, vereinId, partnerId, kurzlink, neuePartnerinMitNamen,
                VorteilsseiteStatus.ENTWURF, null, freigabePartnerAm,
                neueEinloesenSchritte, neueVorteile);
    }

    public Vorteilsseite erteileFreigabe(boolean verein, Instant zeitpunkt) {
        Objects.requireNonNull(zeitpunkt);
        Instant neueVereinsfreigabe = verein ? zeitpunkt : freigabeVereinAm;
        Instant neuePartnerfreigabe = verein ? freigabePartnerAm : zeitpunkt;
        VorteilsseiteStatus neuerStatus = neueVereinsfreigabe != null && neuePartnerfreigabe != null
                ? VorteilsseiteStatus.FREIGEGEBEN
                : VorteilsseiteStatus.ENTWURF;
        return new Vorteilsseite(
                id, vereinId, partnerId, kurzlink, partnerinMitNamen,
                neuerStatus, neueVereinsfreigabe, neuePartnerfreigabe, einloesenSchritte, vorteile);
    }

    public Vorteilsseite zieheFreigabeZurueck(boolean verein) {
        return new Vorteilsseite(
                id, vereinId, partnerId, kurzlink, partnerinMitNamen,
                VorteilsseiteStatus.ENTWURF,
                verein ? null : freigabeVereinAm,
                verein ? freigabePartnerAm : null,
                einloesenSchritte, vorteile);
    }
}
