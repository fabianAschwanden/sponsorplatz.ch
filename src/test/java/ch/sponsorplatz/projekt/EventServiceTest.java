package ch.sponsorplatz.projekt;

import ch.sponsorplatz.organisation.Organisation;
import ch.sponsorplatz.organisation.OrganisationRepository;
import ch.sponsorplatz.shared.util.SlugGenerator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EventServiceTest {

    @Mock private EventRepository repository;
    @Mock private OrganisationRepository orgRepository;
    @Mock private SlugGenerator slugGenerator;
    @Mock private MedienAssetService medienAssetService;
    @InjectMocks private EventService service;

    @Test
    @DisplayName("EVT-01: erstelle/aktualisiere/loesche — Basis-Lifecycle")
    void crudLifecycle() {
        UUID orgId = UUID.randomUUID();
        Organisation org = new Organisation();
        org.setId(orgId);
        org.setName("FC Test");
        when(orgRepository.findById(orgId)).thenReturn(Optional.of(org));
        when(slugGenerator.findeFreienSlug(any(), any())).thenReturn("sommerfest");
        when(repository.save(any(Event.class))).thenAnswer(inv -> {
            Event e = inv.getArgument(0);
            e.setId(UUID.randomUUID());
            return e;
        });

        // Erstelle
        Event created = service.erstelle(orgId, "Sommerfest", "Ein tolles Fest", "Bern",
                LocalDate.of(2026, 7, 15), LocalDate.of(2026, 7, 15), 200);
        assertThat(created.getName()).isEqualTo("Sommerfest");
        assertThat(created.getOrg()).isEqualTo(org);

        // Aktualisiere
        when(repository.findById(any())).thenReturn(Optional.of(created));
        when(repository.findByIdAndOrgId(created.getId(), orgId)).thenReturn(Optional.of(created));
        service.aktualisiere(created.getId(), "Winterfest", null, "Luzern",
                LocalDate.of(2026, 12, 1), null, 100);
        assertThat(created.getName()).isEqualTo("Winterfest");

        // Loesche
        when(repository.findeUndSperreNachOrg(created.getId(), orgId)).thenReturn(Optional.of(created));
        service.loesche(orgId, created.getId());
        verify(repository).delete(created);
        verify(medienAssetService).loescheNachEntity(EntityTyp.EVENT, created.getId());
    }

    @Test
    @DisplayName("EVT-04: findeKommendeNachOrgIds sortiert nach Datum aufsteigend")
    void findeKommendeNachOrgIds() {
        UUID orgId = UUID.randomUUID();
        Organisation org = new Organisation();
        org.setId(orgId);
        org.setName("Verein");
        org.setSlug("verein");

        Event frueh = new Event();
        frueh.setName("Frueh");
        frueh.setDatum(LocalDate.now().plusDays(5));
        frueh.setOrg(org);

        Event spaet = new Event();
        spaet.setName("Spaet");
        spaet.setDatum(LocalDate.now().plusDays(30));
        spaet.setOrg(org);

        when(repository.findByOrgIdInAndDatumGreaterThanEqualOrderByDatumAsc(any(), any()))
                .thenReturn(List.of(frueh, spaet));

        List<Event> result = service.findeKommendeNachOrgIds(List.of(orgId), 3);
        assertThat(result).hasSize(2);
        assertThat(result.get(0).getName()).isEqualTo("Frueh");
    }

    @Test
    @DisplayName("EVT-01b: erstelle mit leerem Namen wirft IllegalArgumentException")
    void erstelleOhneNameWirft() {
        assertThatThrownBy(() -> service.erstelle(UUID.randomUUID(), "", null, null,
                LocalDate.now(), null, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("Anlass kann nur innerhalb der eigenen Organisation geändert werden")
    void fremderAnlassKannNichtGeaendertOderGeloeschtWerden() {
        UUID fremdeOrganisationId = UUID.randomUUID();
        UUID anlassId = UUID.randomUUID();
        when(repository.findByIdAndOrgId(anlassId, fremdeOrganisationId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.aktualisiere(fremdeOrganisationId, anlassId,
                "Unberechtigt", null, "Ort", LocalDate.now(), null, null))
                .isInstanceOf(ch.sponsorplatz.shared.exception.NotFoundException.class);
        assertThatThrownBy(() -> service.loesche(fremdeOrganisationId, anlassId))
                .isInstanceOf(ch.sponsorplatz.shared.exception.NotFoundException.class);
        verify(repository, never()).delete(any(Event.class));
    }

    @Test
    void ersetzenLoeschtAltesBildErstNachErfolgreichemSpeichern() {
        UUID orgId = UUID.randomUUID();
        UUID eventId = UUID.randomUUID();
        Event event = new Event();
        MedienAsset alt = new MedienAsset();
        alt.setId(UUID.randomUUID());
        alt.setAssetTyp(AssetTyp.COVER);
        MedienAsset neu = new MedienAsset();
        neu.setId(UUID.randomUUID());
        when(repository.findeUndSperreNachOrg(eventId, orgId)).thenReturn(Optional.of(event));
        when(medienAssetService.speichere(any(), eq(EntityTyp.EVENT), eq(eventId), eq(AssetTyp.COVER)))
                .thenReturn(neu);
        when(medienAssetService.findeNachEntity(EntityTyp.EVENT, eventId)).thenReturn(List.of(alt, neu));

        service.speichereBild(orgId, eventId,
                new org.springframework.mock.web.MockMultipartFile("datei", "neu.jpg", "image/jpeg", new byte[] {1}));

        org.mockito.InOrder aufrufReihenfolge = inOrder(medienAssetService);
        aufrufReihenfolge.verify(medienAssetService)
                .speichere(any(), eq(EntityTyp.EVENT), eq(eventId), eq(AssetTyp.COVER));
        aufrufReihenfolge.verify(medienAssetService).loesche(alt.getId());
    }

    @Test
    void ersetzenLaesstAltesBildBeiSpeicherfehlerBestehen() {
        UUID orgId = UUID.randomUUID();
        UUID eventId = UUID.randomUUID();
        when(repository.findeUndSperreNachOrg(eventId, orgId)).thenReturn(Optional.of(new Event()));
        when(medienAssetService.speichere(any(), eq(EntityTyp.EVENT), eq(eventId), eq(AssetTyp.COVER)))
                .thenThrow(new IllegalArgumentException("ungültig"));

        assertThatThrownBy(() -> service.speichereBild(orgId, eventId,
                new org.springframework.mock.web.MockMultipartFile("datei", "falsch.svg",
                        "image/svg+xml", new byte[] {1})))
                .isInstanceOf(IllegalArgumentException.class);
        verify(medienAssetService, never()).loescheNachEntity(EntityTyp.EVENT, eventId);
    }

    @Test
    void loeschenEinesAnlassesEntferntSeineBilderVorDemDatensatz() {
        UUID orgId = UUID.randomUUID();
        UUID eventId = UUID.randomUUID();
        Event event = new Event();
        event.setId(eventId);
        when(repository.findeUndSperreNachOrg(eventId, orgId)).thenReturn(Optional.of(event));

        service.loesche(orgId, eventId);

        org.mockito.InOrder aufrufReihenfolge = inOrder(medienAssetService, repository);
        aufrufReihenfolge.verify(medienAssetService).loescheNachEntity(EntityTyp.EVENT, eventId);
        aufrufReihenfolge.verify(repository).delete(event);
    }
}

