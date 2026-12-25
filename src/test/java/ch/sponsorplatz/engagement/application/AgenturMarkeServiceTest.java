package ch.sponsorplatz.engagement.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;

class AgenturMarkeServiceTest {

    private final UUID markeId = UUID.randomUUID();
    private final UUID ersteAgenturId = UUID.randomUUID();
    private final UUID zweiteAgenturId = UUID.randomUUID();
    private final UUID erstesMarktgebietId = UUID.randomUUID();
    private final UUID zweitesMarktgebietId = UUID.randomUUID();
    private AgenturMarkeAblage ablage;
    private CockpitLeadPort kontakte;
    private AgenturMarkeService service;

    @BeforeEach
    void setUp() {
        ablage = mock(AgenturMarkeAblage.class);
        kontakte = mock(CockpitLeadPort.class);
        service = new AgenturMarkeService(ablage, kontakte);
    }

    @Test
    void summiertJeMarktgebietUndZaehltAgenturenInGesamtsummeNurEinmal() {
        when(ablage.findeOrganisation("beispiel-marke")).thenReturn(Optional.of(
                new AgenturMarkeAblage.OrganisationDaten(markeId, "beispiel-marke", "Beispielmarke", false, true)));
        when(ablage.istMitgliedInHierarchie("marke@example.test", markeId)).thenReturn(true);
        when(ablage.findeAgenturenFuerMarke(markeId)).thenReturn(List.of(
                new AgenturMarkeAblage.AgenturDaten(
                        ersteAgenturId, "agentur-eins", "Beispielagentur Eins", List.of(
                                new AgenturMarkeAblage.MarktgebietDaten(erstesMarktgebietId, "Gebiet A"),
                                new AgenturMarkeAblage.MarktgebietDaten(zweitesMarktgebietId, "Gebiet B"))),
                new AgenturMarkeAblage.AgenturDaten(
                        zweiteAgenturId, "agentur-zwei", "Beispielagentur Zwei", List.of(
                                new AgenturMarkeAblage.MarktgebietDaten(zweitesMarktgebietId, "Gebiet B")))));
        when(ablage.findeEngagementKennzahlen(List.of(ersteAgenturId, zweiteAgenturId))).thenReturn(List.of(
                new AgenturMarkeAblage.EngagementKennzahlen(
                        ersteAgenturId, 2, new BigDecimal("100.00")),
                new AgenturMarkeAblage.EngagementKennzahlen(
                        zweiteAgenturId, 1, new BigDecimal("50.00"))));
        when(kontakte.findeKontaktzahlenFuerAgenturen(List.of(ersteAgenturId, zweiteAgenturId)))
                .thenReturn(List.of(
                        new CockpitAgenturKontaktzahlen(ersteAgenturId, 3, 1, 1),
                        new CockpitAgenturKontaktzahlen(zweiteAgenturId, 2, 1, 0)));

        MarkeCockpitAnsicht cockpit = service
                .findeMarkenCockpit("beispiel-marke", "marke@example.test", true)
                .orElseThrow();

        assertThat(cockpit.marktgebiete()).hasSize(2);
        assertThat(cockpit.marktgebiete().get(0).summe().betragChf()).isEqualByComparingTo("100.00");
        assertThat(cockpit.marktgebiete().get(0).summe().kontakte()).isEqualTo(3);
        assertThat(cockpit.marktgebiete().get(1).summe().betragChf()).isEqualByComparingTo("150.00");
        assertThat(cockpit.marktgebiete().get(1).summe().kontakte()).isEqualTo(5);
        assertThat(cockpit.summe().betragChf()).isEqualByComparingTo("150.00");
        assertThat(cockpit.summe().engagemente()).isEqualTo(3);
        assertThat(cockpit.summe().kontakte()).isEqualTo(5);
        assertThat(cockpit.summe().beratungen()).isEqualTo(2);
        assertThat(cockpit.summe().kunden()).isEqualTo(1);
    }

    @Test
    void liefertKeineKontaktzahlenWennSchalterAusIst() {
        when(ablage.findeOrganisation("beispiel-marke")).thenReturn(Optional.of(
                new AgenturMarkeAblage.OrganisationDaten(markeId, "beispiel-marke", "Beispielmarke", false, true)));
        when(ablage.istMitgliedInHierarchie("marke@example.test", markeId)).thenReturn(true);
        when(ablage.findeAgenturenFuerMarke(markeId)).thenReturn(List.of(
                new AgenturMarkeAblage.AgenturDaten(
                        ersteAgenturId, "agentur-eins", "Beispielagentur Eins", List.of())));

        MarkeCockpitAnsicht cockpit = service
                .findeMarkenCockpit("beispiel-marke", "marke@example.test", false)
                .orElseThrow();

        assertThat(cockpit.kontakteAktiv()).isFalse();
        assertThat(cockpit.summe().kontakte()).isZero();
        verify(kontakte, never()).findeKontaktzahlenFuerAgenturen(List.of(ersteAgenturId));
    }

    @Test
    void agenturuebersichtBleibtAufDirekteMitgliederBeschraenkt() {
        when(ablage.findeOrganisation("beispiel-agentur")).thenReturn(Optional.of(
                new AgenturMarkeAblage.OrganisationDaten(
                        ersteAgenturId, "beispiel-agentur", "Beispielagentur", true, false)));
        when(ablage.istDirektesMitglied("marke@example.test", ersteAgenturId)).thenReturn(false);

        assertThat(service.findeAgentur("beispiel-agentur", "marke@example.test", true)).isEmpty();
    }
}
