package ch.sponsorplatz.projekt;

import ch.sponsorplatz.gegenleistung.application.GegenleistungEingabe;
import ch.sponsorplatz.gegenleistung.application.GegenleistungPaketAnwendung;
import ch.sponsorplatz.gegenleistung.application.GegenleistungPaketUebersicht;
import ch.sponsorplatz.organisation.Organisation;
import ch.sponsorplatz.organisation.OrgStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SponsoringPaketServiceTest {

    private SponsoringPaketRepository repository;
    private GegenleistungPaketAnwendung gegenleistungAnwendung;
    private SponsoringPaketService service;

    @BeforeEach
    void setUp() {
        repository = mock(SponsoringPaketRepository.class);
        gegenleistungAnwendung = mock(GegenleistungPaketAnwendung.class);
        service = new SponsoringPaketService(repository, mock(ProjektRepository.class), gegenleistungAnwendung);
    }

    /** SP-01: Paket erstellen mit gültigem Namen und Preis. */
    @Test
    void erstelleMitGueltigemNamenUndPreis() {
        Projekt projekt = new Projekt();
        projekt.setId(UUID.randomUUID());
        when(repository.save(any(SponsoringPaket.class))).thenAnswer(inv -> inv.getArgument(0));

        SponsoringPaket paket = service.erstelle(projekt, "Gold", "Logo auf Trikot", new BigDecimal("5000.00"),
                List.of(new GegenleistungEingabe("stand", 20, "Gäste", "Einmal pro Saison")));

        assertThat(paket.getName()).isEqualTo("Gold");
        assertThat(paket.getBeschreibung()).isEqualTo("Logo auf Trikot");
        assertThat(paket.getPreisChf()).isEqualByComparingTo("5000.00");
        assertThat(paket.getProjekt()).isEqualTo(projekt);
        assertThat(paket.isAktiv()).isTrue();
        verify(gegenleistungAnwendung).speichere(
                paket.getId(), List.of(new GegenleistungEingabe("stand", 20, "Gäste", "Einmal pro Saison")));
    }

    /** SP-02: Erstellen mit leerem Namen wirft. */
    @Test
    void erstelleOhneNameWirft() {
        Projekt projekt = new Projekt();
        assertThatThrownBy(() -> service.erstelle(projekt, "", null, null,
                List.of(new GegenleistungEingabe("stand", 1, null, "Einmal"))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    /** SP-03: Paket deaktivieren. */
    @Test
    void deaktivieren() {
        SponsoringPaket paket = new SponsoringPaket();
        paket.setId(UUID.randomUUID());
        paket.setAktiv(true);
        when(repository.findById(paket.getId())).thenReturn(Optional.of(paket));
        when(repository.save(any(SponsoringPaket.class))).thenAnswer(inv -> inv.getArgument(0));

        SponsoringPaket result = service.deaktiviere(paket.getId());

        assertThat(result.isAktiv()).isFalse();
    }

    /** SP-04: Pakete nach Projekt finden. */
    @Test
    void findeNachProjekt() {
        UUID projektId = UUID.randomUUID();
        when(repository.findByProjektIdOrderBySortierungAsc(projektId)).thenReturn(List.of());

        List<SponsoringPaket> result = service.findeNachProjekt(projektId);

        assertThat(result).isEmpty();
        verify(repository).findByProjektIdOrderBySortierungAsc(projektId);
    }

    @Test
    void paketAnfrageInfoLiefertGegenleistungenNurFuerAktivierbaresOeffentlichesPaket() {
        SponsoringPaket paket = anfragbaresPaket();
        GegenleistungPaketUebersicht uebersicht =
                new GegenleistungPaketUebersicht(List.of(), 1, 0, true);
        when(repository.findByIdMitProjektUndOrg(paket.getId())).thenReturn(Optional.of(paket));
        when(gegenleistungAnwendung.uebersicht(paket.getId())).thenReturn(uebersicht);

        SponsoringPaketService.PaketAnfrageInfo info = service.findePaketAnfrageInfo(paket.getId());

        assertThat(info.uebersicht()).isEqualTo(uebersicht);
        assertThat(info.empfaengerOrg().id()).isEqualTo(paket.getProjekt().getOrg().getId());
    }

    @Test
    void paketAnfrageInfoVerwirftNichtAktivierbaresPaket() {
        SponsoringPaket paket = anfragbaresPaket();
        when(repository.findByIdMitProjektUndOrg(paket.getId())).thenReturn(Optional.of(paket));
        when(gegenleistungAnwendung.uebersicht(paket.getId()))
                .thenReturn(new GegenleistungPaketUebersicht(List.of(), 0, 1, false));

        assertThatThrownBy(() -> service.findePaketAnfrageInfo(paket.getId()))
                .isInstanceOf(ch.sponsorplatz.shared.exception.NotFoundException.class);
    }

    private static SponsoringPaket anfragbaresPaket() {
        Organisation verein = new Organisation();
        verein.setId(UUID.randomUUID());
        verein.setName("Beispielverein");
        verein.setSlug("beispielverein");
        verein.setStatus(OrgStatus.ACTIVE);

        Projekt projekt = new Projekt();
        projekt.setName("Beispielanlass");
        projekt.setSlug("beispielanlass");
        projekt.setOrg(verein);
        projekt.setSichtbarkeit(Sichtbarkeit.OEFFENTLICH);

        SponsoringPaket paket = new SponsoringPaket();
        paket.setId(UUID.randomUUID());
        paket.setName("Gold");
        paket.setAktiv(true);
        paket.setProjekt(projekt);
        return paket;
    }
}

