package ch.sponsorplatz.e2e;

import ch.sponsorplatz.sponsorart.domain.SponsorArt;
import ch.sponsorplatz.sponsorart.domain.SponsorProfilRegeln;
import io.cucumber.java.de.Angenommen;
import io.cucumber.java.de.Dann;
import io.cucumber.java.de.Wenn;

import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public class SponsorArtenSteps {

    private final UUID sponsorId = UUID.randomUUID();
    private final UUID markeId = UUID.randomUUID();
    private final UUID regionId = UUID.randomUUID();
    private RuntimeException fehler;

    @Angenommen("ein bestehender Sponsor hat keine Sponsor-Art")
    public void sponsorOhneArt() {
        fehler = null;
    }

    @Dann("bleibt das Sponsor-Profil gültig und die Art ist nicht angegeben")
    public void profilOhneArtIstGueltig() {
        assertThatCode(() -> SponsorProfilRegeln.validiere(sponsorId, null, null, Set.of()))
                .doesNotThrowAnyException();
    }

    @Angenommen("eine Agentur ohne zugeordnete Marke")
    public void agenturOhneMarke() {
        fehler = null;
    }

    @Dann("wird das Agentur-Profil abgelehnt")
    public void agenturProfilAbgelehnt() {
        assertThatThrownBy(() -> SponsorProfilRegeln.validiere(
                sponsorId, SponsorArt.AGENTUR, null, Set.of(regionId)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Angenommen("eine Marke wird als eigene Agentur zugeordnet")
    public void markeAlsEigeneAgentur() {
        fehler = null;
    }

    @Dann("wird die Zuordnung abgelehnt")
    public void zuordnungAbgelehnt() {
        assertThatThrownBy(() -> SponsorProfilRegeln.validiere(
                sponsorId, SponsorArt.AGENTUR, sponsorId, Set.of(regionId)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Angenommen("eine Agentur mit einer zugeordneten Marke")
    public void agenturMitMarke() {
        fehler = null;
    }

    @Wenn("die Agentur ein aktives Programm ihrer Marke auswählt")
    public void agenturWaehltEigenesAktivesProgramm() {
        try {
            SponsorProfilRegeln.pruefeProgrammTeilnahme(SponsorArt.AGENTUR, markeId, markeId, true);
        } catch (RuntimeException ex) {
            fehler = ex;
        }
    }

    @Dann("ist die Programmteilnahme gültig")
    public void teilnahmeGueltig() {
        assertThat(fehler).isNull();
    }

    @Wenn("die Agentur ein Programm einer anderen Marke auswählt")
    public void agenturWaehltFremdesProgramm() {
        try {
            SponsorProfilRegeln.pruefeProgrammTeilnahme(
                    SponsorArt.AGENTUR, markeId, UUID.randomUUID(), true);
        } catch (RuntimeException ex) {
            fehler = ex;
        }
    }

    @Dann("wird die Programmteilnahme abgelehnt")
    public void teilnahmeAbgelehnt() {
        assertThat(fehler).isInstanceOf(IllegalArgumentException.class);
    }
}
