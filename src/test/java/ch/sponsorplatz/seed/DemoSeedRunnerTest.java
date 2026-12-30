package ch.sponsorplatz.seed;

import ch.sponsorplatz.anfrage.SponsoringAnfrage;
import ch.sponsorplatz.anfrage.SponsoringAnfrageRepository;
import ch.sponsorplatz.benutzer.AppUserRepository;
import ch.sponsorplatz.engagement.application.EngagementAnlegen;
import ch.sponsorplatz.engagement.application.EngagementBeispielVeroeffentlichen;
import ch.sponsorplatz.gegenleistung.application.GegenleistungPaketAnwendung;
import ch.sponsorplatz.organisation.*;
import ch.sponsorplatz.projekt.*;
import ch.sponsorplatz.region.application.RegionVerwaltung;
import ch.sponsorplatz.sponsorart.application.SponsorArtAnwendung;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteAblage;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;
import java.util.ArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DemoSeedRunnerTest {

    @Mock private AppUserRepository userRepository;
    @Mock private OrganisationRepository orgRepository;
    @Mock private MitgliedschaftRepository mitgliedschaftRepository;
    @Mock private ProjektRepository projektRepository;
    @Mock private SponsoringPaketRepository paketRepository;
    @Mock private SponsoringAnfrageRepository anfrageRepository;
    @Mock private GegenleistungPaketAnwendung gegenleistungAnwendung;
    @Mock private MedienAssetService medienAssetService;
    @Mock private PasswordEncoder encoder;
    @Mock private SponsorArtAnwendung sponsorArtAnwendung;
    @Mock private EventRepository eventRepository;
    @Mock private VorteilsseiteAblage vorteilsseiteAblage;
    @Mock private EngagementAnlegen engagementAnlegen;
    @Mock private EngagementBeispielVeroeffentlichen engagementBeispielVeroeffentlichen;
    @Mock private RegionVerwaltung regionVerwaltung;

    private DemoSeedRunner erstelleRunner() {
        return new DemoSeedRunner(userRepository, orgRepository, mitgliedschaftRepository,
                projektRepository, paketRepository, anfrageRepository, gegenleistungAnwendung,
                medienAssetService, encoder, sponsorArtAnwendung, eventRepository, vorteilsseiteAblage,
                engagementAnlegen, engagementBeispielVeroeffentlichen, regionVerwaltung);
    }

    /** SEED-01: DemoSeedRunner erstellt konsistente Daten (Vereine, Projekte, Anfragen). */
    @Test
    @DisplayName("SEED-01: DemoSeed erstellt Vereine, Projekte und Anfragen mit konsistenten FKs")
    void erstelltKonsistenteDaten() {
        when(orgRepository.findBySlug(any())).thenReturn(Optional.empty());
        when(encoder.encode(any())).thenReturn("HASH");
        when(userRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(orgRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(mitgliedschaftRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(projektRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(paketRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(anfrageRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        DemoSeedRunner runner = erstelleRunner();
        runner.run();

        // Mindestens 5 Vereine + 3 Sponsor-Orgs
        ArgumentCaptor<Organisation> orgCaptor = ArgumentCaptor.forClass(Organisation.class);
        verify(orgRepository, atLeast(8)).save(orgCaptor.capture());
        List<Organisation> orgs = orgCaptor.getAllValues();

        long vereine = orgs.stream().filter(o -> o.getTyp() == OrgTyp.VEREIN).count();
        long unternehmen = orgs.stream().filter(o -> o.getTyp() == OrgTyp.UNTERNEHMEN).count();
        assertThat(vereine).isGreaterThanOrEqualTo(5);
        assertThat(unternehmen).isGreaterThanOrEqualTo(3);
        assertThat(orgs).allMatch(Organisation::isBeispiel);

        // Projekte erstellt
        verify(projektRepository, atLeast(10)).save(any(Projekt.class));

        // Anfragen erstellt
        verify(anfrageRepository, atLeast(3)).save(any(SponsoringAnfrage.class));
    }

    /** SEED-01b: DemoSeedRunner ist idempotent (überspringt bei existierendem Slug). */
    @Test
    @DisplayName("SEED-01b: Markiert vorhandene Demo-Organisationen ohne sie neu anzulegen")
    void idempotentBeiExistierendemSlug() {
        Organisation existing = new Organisation();
        existing.setSlug("fc-beispiel-zuerich");
        when(orgRepository.findBySlug("fc-beispiel-zuerich")).thenReturn(Optional.of(existing));

        DemoSeedRunner runner = erstelleRunner();
        runner.run();

        // Keine neuen Orgs/Projekte; die erkannte Demo-Organisation erhält nur die Kennzeichnung.
        assertThat(existing.isBeispiel()).isTrue();
        verify(orgRepository).save(existing);
        verify(projektRepository, never()).save(any());
    }

    @Test
    @DisplayName("Ein vorhandenes Organisationslogo wird beim erneuten Seed nicht dupliziert")
    void vorhandenesLogoWirdNichtDupliziert() {
        Organisation organisation = new Organisation();
        organisation.setId(java.util.UUID.randomUUID());
        organisation.setSlug("fc-beispiel-zuerich");
        when(orgRepository.findBySlug("fc-beispiel-zuerich")).thenReturn(Optional.of(organisation));

        MedienAsset logo = new MedienAsset();
        logo.setAssetTyp(AssetTyp.LOGO);
        when(medienAssetService.findeNachEntity(EntityTyp.ORGANISATION, organisation.getId()))
                .thenReturn(List.of(logo));

        erstelleRunner().run();

        verify(medienAssetService, never()).speichereBytes(
                any(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("Ein fehlendes Anlassbild wird auch bei wiederholtem Seed nur einmal angelegt")
    void fehlendesAnlassbildWirdIdempotentErgaenzt() {
        Organisation startOrganisation = new Organisation();
        startOrganisation.setId(java.util.UUID.randomUUID());
        startOrganisation.setSlug("fc-beispiel-zuerich");
        startOrganisation.setBeispiel(true);
        Organisation verein = new Organisation();
        verein.setId(java.util.UUID.randomUUID());
        verein.setSlug("turnverein-musterdorf");
        verein.setBeispiel(true);
        Event anlass = new Event();
        anlass.setId(java.util.UUID.randomUUID());
        anlass.setSlug("turnfest-musterdorf");
        anlass.setOrg(verein);

        when(orgRepository.findBySlug(any())).thenReturn(Optional.empty());
        when(orgRepository.findBySlug("fc-beispiel-zuerich")).thenReturn(Optional.of(startOrganisation));
        when(orgRepository.findBySlug("turnverein-musterdorf")).thenReturn(Optional.of(verein));
        when(eventRepository.findBySlug("turnfest-musterdorf")).thenReturn(Optional.of(anlass));
        List<MedienAsset> eventBilder = new ArrayList<>();
        when(medienAssetService.findeNachEntity(any(EntityTyp.class),
                org.mockito.ArgumentMatchers.nullable(java.util.UUID.class)))
                .thenAnswer(aufruf -> aufruf.getArgument(0) == EntityTyp.EVENT
                        && anlass.getId().equals(aufruf.getArgument(1))
                        ? List.copyOf(eventBilder)
                        : List.of());
        when(medienAssetService.speichereBytes(any(), any(), any(), any(), any(), any()))
                .thenAnswer(aufruf -> {
                    if (aufruf.getArgument(3) == EntityTyp.EVENT) {
                        MedienAsset bild = new MedienAsset();
                        bild.setAssetTyp((AssetTyp) aufruf.getArgument(5));
                        eventBilder.add(bild);
                    }
                    return new MedienAsset();
                });

        DemoSeedRunner runner = erstelleRunner();
        runner.run();
        runner.run();

        verify(medienAssetService, times(1)).speichereBytes(
                any(), eq("turnfest-musterdorf.jpg"), eq("image/jpeg"),
                eq(EntityTyp.EVENT), eq(anlass.getId()), eq(AssetTyp.COVER));
        assertThat(eventBilder).hasSize(1);
    }
}

