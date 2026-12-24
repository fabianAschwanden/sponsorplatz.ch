package ch.sponsorplatz.sponsorart.application;

import ch.sponsorplatz.sponsorart.domain.MarkenProgramm;
import ch.sponsorplatz.sponsorart.domain.SponsorArt;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SponsorArtAnwendungTest {

    private static final UUID SPONSOR_ID = UUID.randomUUID();
    private static final UUID BENUTZER_ID = UUID.randomUUID();
    private static final UUID MARKE_ID = UUID.randomUUID();
    private static final UUID REGION_ID = UUID.randomUUID();

    @Mock private SponsorArtSpeicherPort speicher;
    @Mock private SponsorOrganisationPort organisationen;
    @Mock private SponsorRegionPort regionen;

    private SponsorArtAnwendung anwendung;

    @BeforeEach
    void setUp() {
        anwendung = new SponsorArtAnwendung(speicher, organisationen, regionen);
        when(organisationen.findeNachSlug("beispiel-sponsor"))
                .thenReturn(Optional.of(new SponsorOrganisationPort.OrganisationDaten(
                        SPONSOR_ID, "beispiel-sponsor", "Beispielsponsor", true)));
    }

    @Test
    void legacyProfilOhneArtWirdAlsNichtAngegebenGelesen() {
        when(organisationen.kannBearbeiten(BENUTZER_ID, SPONSOR_ID)).thenReturn(true);
        when(speicher.findeProfil(SPONSOR_ID)).thenReturn(Optional.empty());
        when(regionen.alleRegionen()).thenReturn(List.of());
        when(speicher.findeMarken()).thenReturn(List.of());

        SponsorArtAnsicht profil = anwendung.profil("beispiel-sponsor", BENUTZER_ID);

        assertThat(profil.art()).isNull();
        assertThat(profil.marktgebiete()).isEmpty();
    }

    @Test
    void agenturOhneMarkeWirdVorSpeichernAbgelehnt() {
        when(organisationen.kannBearbeiten(BENUTZER_ID, SPONSOR_ID)).thenReturn(true);

        assertThatThrownBy(() -> anwendung.speichereProfil(
                "beispiel-sponsor", SponsorArt.AGENTUR, null, Set.of(REGION_ID), BENUTZER_ID))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Marke");
        verify(speicher, never()).speichereProfil(any(), any(), any(), any());
    }

    @Test
    void profilAendernOhneBearbeitungsrechtWirdVerweigert() {
        when(organisationen.istPlattformAdmin(BENUTZER_ID)).thenReturn(false);
        when(organisationen.kannBearbeiten(BENUTZER_ID, SPONSOR_ID)).thenReturn(false);

        assertThatThrownBy(() -> anwendung.speichereProfil(
                "beispiel-sponsor", SponsorArt.LOKALER_PARTNER, null, Set.of(), BENUTZER_ID))
                .isInstanceOf(SponsorArtZugriffVerweigertException.class);
        verify(speicher, never()).speichereProfil(any(), any(), any(), any());
    }

    @Test
    void agenturKannNurAktiveProgrammeDerZugeordnetenMarkeSpeichern() {
        UUID programmId = UUID.randomUUID();
        when(organisationen.kannBearbeiten(BENUTZER_ID, SPONSOR_ID)).thenReturn(true);
        when(speicher.findeProfil(SPONSOR_ID)).thenReturn(Optional.of(
                new SponsorArtSpeicherPort.SponsorProfilDaten(
                        SponsorArt.AGENTUR, MARKE_ID, Set.of(REGION_ID), Set.of())));
        when(speicher.findeProgramm(programmId)).thenReturn(Optional.of(
                new MarkenProgramm(programmId, MARKE_ID, "Beispielprogramm", null, true)));

        anwendung.speichereTeilnahmen("beispiel-sponsor", Set.of(programmId), BENUTZER_ID);

        verify(speicher).speichereTeilnahmen(SPONSOR_ID, Set.of(programmId));
    }

    @Test
    void programmverwaltungVerweigertKontenOhneBearbeitungsrecht() {
        when(organisationen.findeNachSlug("beispiel-sponsor"))
                .thenReturn(Optional.of(new SponsorOrganisationPort.OrganisationDaten(
                        SPONSOR_ID, "beispiel-sponsor", "Beispielmarke", true)));
        when(organisationen.istMarke(SPONSOR_ID)).thenReturn(true);
        when(organisationen.istPlattformAdmin(BENUTZER_ID)).thenReturn(false);
        when(organisationen.kannBearbeiten(BENUTZER_ID, SPONSOR_ID)).thenReturn(false);

        assertThatThrownBy(() -> anwendung.programme("beispiel-sponsor", BENUTZER_ID))
                .isInstanceOf(SponsorArtZugriffVerweigertException.class);
        verify(speicher, never()).findeProgramme(SPONSOR_ID);
    }
}
