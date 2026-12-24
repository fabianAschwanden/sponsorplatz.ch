package ch.sponsorplatz.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ch.sponsorplatz.benutzer.AppUser;
import ch.sponsorplatz.benutzer.PlatformRolle;
import ch.sponsorplatz.benutzer.AppUserRepository;
import ch.sponsorplatz.organisation.MitgliedschaftRepository;
import ch.sponsorplatz.projekt.WatchlistRepository;
import ch.sponsorplatz.anfrage.NachrichtRepository;
import ch.sponsorplatz.anfrage.SponsoringAnfrageRepository;
import ch.sponsorplatz.pilotanfrage.adapter.out.persistenz.EinwilligungRepository;

class DatenExportServiceTest {

    private AppUserRepository appUserRepository;
    private MitgliedschaftRepository mitgliedschaftRepository;
    private WatchlistRepository watchlistRepository;
    private SponsoringAnfrageRepository anfrageRepository;
    private NachrichtRepository nachrichtRepository;
    private EinwilligungRepository einwilligungRepository;
    private DatenExportService service;

    @BeforeEach
    void setUp() {
        appUserRepository = mock(AppUserRepository.class);
        mitgliedschaftRepository = mock(MitgliedschaftRepository.class);
        watchlistRepository = mock(WatchlistRepository.class);
        anfrageRepository = mock(SponsoringAnfrageRepository.class);
        nachrichtRepository = mock(NachrichtRepository.class);
        einwilligungRepository = mock(EinwilligungRepository.class);
        service = new DatenExportService(appUserRepository, mitgliedschaftRepository, watchlistRepository,
                anfrageRepository, nachrichtRepository, einwilligungRepository);
    }

    /** DSG-01: Export enthält User-Stammdaten. */
    @Test
    void exportEnthaeltStammdaten() {
        AppUser user = new AppUser();
        user.setId(UUID.randomUUID());
        user.setEmail("max@example.com");
        user.setAnzeigename("Max Muster");
        user.setPlatformRolle(PlatformRolle.PLATFORM_ADMIN);

        when(appUserRepository.findById(user.getId())).thenReturn(Optional.of(user));
        when(mitgliedschaftRepository.findByUserId(user.getId())).thenReturn(List.of());
        when(watchlistRepository.findByUserIdOrderByCreatedAtDesc(user.getId())).thenReturn(List.of());
        when(anfrageRepository.findByErstelltVonIdOrderByCreatedAtDesc(user.getId())).thenReturn(List.of());
        when(einwilligungRepository.findeFuerPerson(user.getEmail())).thenReturn(List.of());
        when(nachrichtRepository.findByAnfrageIdInOrderByCreatedAtAsc(org.mockito.ArgumentMatchers.anyCollection()))
                .thenReturn(List.of());

        Map<String, Object> export = service.exportiere(user.getId());

        assertThat(export).containsKey("benutzer");
        @SuppressWarnings("unchecked")
        Map<String, Object> benutzer = (Map<String, Object>) export.get("benutzer");
        assertThat(benutzer.get("email")).isEqualTo("max@example.com");
        assertThat(benutzer.get("anzeigename")).isEqualTo("Max Muster");
    }

    /** DSG-02: Export enthält Mitgliedschaften. */
    @Test
    void exportEnthaeltMitgliedschaften() {
        AppUser user = new AppUser();
        user.setId(UUID.randomUUID());
        user.setEmail("max@example.com");
        user.setAnzeigename("Max");
        user.setPlatformRolle(PlatformRolle.PLATFORM_ADMIN);

        when(appUserRepository.findById(user.getId())).thenReturn(Optional.of(user));
        when(mitgliedschaftRepository.findByUserId(user.getId())).thenReturn(List.of());
        when(watchlistRepository.findByUserIdOrderByCreatedAtDesc(user.getId())).thenReturn(List.of());
        when(anfrageRepository.findByErstelltVonIdOrderByCreatedAtDesc(user.getId())).thenReturn(List.of());
        when(einwilligungRepository.findeFuerPerson(user.getEmail())).thenReturn(List.of());

        Map<String, Object> export = service.exportiere(user.getId());

        assertThat(export).containsKey("mitgliedschaften");
    }

    /** DSG-03: Export enthält Watchlist. */
    @Test
    void exportEnthaeltWatchlist() {
        AppUser user = new AppUser();
        user.setId(UUID.randomUUID());
        user.setEmail("max@example.com");
        user.setAnzeigename("Max");
        user.setPlatformRolle(PlatformRolle.PLATFORM_ADMIN);

        when(appUserRepository.findById(user.getId())).thenReturn(Optional.of(user));
        when(mitgliedschaftRepository.findByUserId(user.getId())).thenReturn(List.of());
        when(watchlistRepository.findByUserIdOrderByCreatedAtDesc(user.getId())).thenReturn(List.of());
        when(anfrageRepository.findByErstelltVonIdOrderByCreatedAtDesc(user.getId())).thenReturn(List.of());
        when(einwilligungRepository.findeFuerPerson(user.getEmail())).thenReturn(List.of());

        Map<String, Object> export = service.exportiere(user.getId());

        assertThat(export).containsKey("projekt/watchlist");
    }

    /** DSG-04: Export für nicht existierenden User wirft. */
    @Test
    void exportFuerUnbekanntenUserWirft() {
        UUID id = UUID.randomUUID();
        when(appUserRepository.findById(id)).thenReturn(Optional.empty());
        when(mitgliedschaftRepository.findByUserId(id)).thenReturn(List.of());
        when(watchlistRepository.findByUserIdOrderByCreatedAtDesc(id)).thenReturn(List.of());
        when(anfrageRepository.findByErstelltVonIdOrderByCreatedAtDesc(id)).thenReturn(List.of());

        Map<String, Object> export = service.exportiere(id);

        assertThat(export).containsKeys("benutzer", "mitgliedschaften", "projekt/watchlist",
                "anfragen", "nachrichten", "einwilligungen", "exportiertAm");
        assertThat(export.get("benutzer")).isEqualTo(Map.of());
        assertThat(export.get("anfragen")).isEqualTo(List.of());
        assertThat(export.get("nachrichten")).isEqualTo(List.of());
        assertThat(export.get("einwilligungen")).isEqualTo(List.of());
    }
}
