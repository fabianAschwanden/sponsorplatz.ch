package ch.sponsorplatz.engagement;

import ch.sponsorplatz.engagement.application.EngagementAnsicht;
import ch.sponsorplatz.engagement.application.EngagementGegenleistungAnsicht;
import ch.sponsorplatz.engagement.domain.EngagementStatus;
import ch.sponsorplatz.organisation.Branche;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class EngagementViewTest {

    @Test
    void mapptSnapshotAufOeffentlicheAnsicht() {
        EngagementAnsicht ansicht = new EngagementAnsicht(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                "Verein Beispiel", "verein-beispiel", Branche.SPORT.name(), "8001", "Zürich", true,
                UUID.randomUUID(), "Beispielmarke", "beispielmarke", true,
                UUID.randomUUID(), "Paket", UUID.randomUUID(), "Sommerfest", "sommerfest", "Zürich",
                null, null, null, EngagementStatus.ZUGESAGT, true,
                Instant.parse("2026-01-01T00:00:00Z"),
                List.of(new EngagementGegenleistungAnsicht("stand", true, 20, null, "Am Anlass", 0)));

        EngagementView view = EngagementView.von(ansicht, "/medien/logo");

        assertThat(view.sponsorSlug()).isEqualTo("beispielmarke");
        assertThat(view.vereinName()).isEqualTo("Verein Beispiel");
        assertThat(view.vereinBranche()).isEqualTo(Branche.SPORT);
        assertThat(view.kanton()).isEqualTo(ch.sponsorplatz.organisation.Kanton.ZH);
        assertThat(view.vereinLogoUrl()).isEqualTo("/medien/logo");
    }

    @Test
    void bestimmtKantonAusProjektortWennVereinsPlzFehlt() {
        EngagementAnsicht ansicht = new EngagementAnsicht(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                "Verein Beispiel", "verein-beispiel", null, null, null, true,
                UUID.randomUUID(), "Beispielmarke", "beispielmarke", true,
                UUID.randomUUID(), "Paket", UUID.randomUUID(), "Anlass", "anlass", "Bern",
                null, null, null, EngagementStatus.ZUGESAGT, true,
                Instant.parse("2026-01-01T00:00:00Z"), List.of());

        assertThat(EngagementView.von(ansicht, null).kanton())
                .isEqualTo(ch.sponsorplatz.organisation.Kanton.BE);
    }
}
