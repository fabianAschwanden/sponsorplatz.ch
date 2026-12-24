package ch.sponsorplatz.vorteilsseite.application;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class VorteilsseiteReichweiteViewTest {

    @Test
    void kopiertDieTageszahlenUnveraenderlich() {
        List<VorteilsseiteReichweiteView.TagView> tage = new ArrayList<>();
        tage.add(new VorteilsseiteReichweiteView.TagView("24.12.2026", 1, 2, 3));

        VorteilsseiteReichweiteView view = new VorteilsseiteReichweiteView(
                "Beispielverein",
                "Beispielagentur",
                "abc23456",
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 12, 30),
                tage);
        tage.clear();

        assertThat(view.tage()).hasSize(1);
        assertThat(view.tage()).isUnmodifiable();
    }
}
