package ch.sponsorplatz.vorteilsseite.application;

import java.time.LocalDate;
import java.util.List;

public record VorteilsseiteReichweiteView(
        String vereinName,
        String partnerName,
        String kurzlink,
        LocalDate von,
        LocalDate bis,
        List<TagView> tage) {

    public VorteilsseiteReichweiteView {
        tage = List.copyOf(tage);
    }

    public record TagView(
            String tag,
            long aufrufe,
            long qrAufrufe,
            long beratungsanfragen) {
    }
}
