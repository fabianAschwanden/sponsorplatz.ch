package ch.sponsorplatz.engagement;

import ch.sponsorplatz.engagement.application.EngagementAnsicht;
import ch.sponsorplatz.organisation.Branche;
import ch.sponsorplatz.organisation.Kanton;
import ch.sponsorplatz.organisation.PlzVerzeichnis;

import java.time.Instant;
import java.util.UUID;

/**
 * Öffentliche Ansicht eines freigegebenen Engagements.
 */
public record EngagementView(
        UUID id,
        String sponsorName,
        String sponsorSlug,
        String vereinName,
        String vereinSlug,
        Branche vereinBranche,
        String vereinLogoUrl,
        String projektName,
        String projektSlug,
        String projektCoverUrl,
        String paketName,
        String region,
        Kanton kanton,
        Instant angenommenAm
) {
    public static EngagementView von(EngagementAnsicht engagement, String vereinLogoUrl) {
        Kanton kanton = PlzVerzeichnis.kantonVon(engagement.vereinPostleitzahl())
                .or(() -> PlzVerzeichnis.kantonVonOrt(engagement.vereinOrt()))
                .or(() -> PlzVerzeichnis.kantonVonOrt(engagement.projektOrt()))
                .orElse(null);
        return new EngagementView(
                engagement.id(),
                engagement.sponsorName(),
                engagement.sponsorSlug(),
                engagement.vereinName(),
                engagement.vereinSlug(),
                engagement.vereinBranche() == null ? null : Branche.valueOf(engagement.vereinBranche()),
                vereinLogoUrl,
                engagement.projektName(),
                engagement.projektSlug(),
                null,
                engagement.paketName(),
                engagement.projektOrt(),
                kanton,
                engagement.erstelltAm()
        );
    }

    public EngagementView mitProjektCoverUrl(String url) {
        return new EngagementView(id, sponsorName, sponsorSlug, vereinName, vereinSlug, vereinBranche,
                vereinLogoUrl, projektName, projektSlug, url, paketName, region, kanton, angenommenAm);
    }
}

