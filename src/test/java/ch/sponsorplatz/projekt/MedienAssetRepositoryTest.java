package ch.sponsorplatz.projekt;

import ch.sponsorplatz.organisation.Branche;
import ch.sponsorplatz.organisation.OrgStatus;
import ch.sponsorplatz.organisation.OrgTyp;
import ch.sponsorplatz.organisation.Organisation;
import ch.sponsorplatz.organisation.OrganisationRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("dev")
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:projekt-cover-repository;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
class MedienAssetRepositoryTest {

    @Autowired private MedienAssetRepository medienAssetRepository;
    @Autowired private OrganisationRepository organisationRepository;
    @Autowired private ProjektRepository projektRepository;
    @Autowired private EventRepository eventRepository;

    @Test
    void findeOeffentlicheProjektCoversFiltertSichtbarkeitUndSortiertInEinerAbfrage() {
        Projekt oeffentlichesProjekt = projekt(OrgStatus.ACTIVE, Sichtbarkeit.OEFFENTLICH);
        Projekt ungeprueftesProjekt = projekt(OrgStatus.PENDING, Sichtbarkeit.OEFFENTLICH);
        Projekt entwurf = projekt(OrgStatus.ACTIVE, Sichtbarkeit.ENTWURF);
        MedienAsset coverMitSortierungZwei = cover(oeffentlichesProjekt, 2);
        MedienAsset coverMitSortierungEins = cover(oeffentlichesProjekt, 1);
        cover(ungeprueftesProjekt, 0);
        cover(entwurf, 0);

        List<MedienAsset> covers = medienAssetRepository.findeOeffentlicheProjektCovers(
                List.of(oeffentlichesProjekt.getId(), ungeprueftesProjekt.getId(), entwurf.getId()),
                EntityTyp.PROJEKT,
                AssetTyp.COVER,
                Sichtbarkeit.OEFFENTLICH,
                OrgStatus.SICHTBAR);

        assertThat(covers).extracting(MedienAsset::getId)
                .containsExactly(coverMitSortierungEins.getId(), coverMitSortierungZwei.getId());
        assertThat(covers).extracting(MedienAsset::getEntityId)
                .containsOnly(oeffentlichesProjekt.getId());
    }

    @Test
    void findeEventBilderLaedtBilderMehrererAnlaesseGemeinsam() {
        Organisation organisation = neueOrganisation();
        Event ersterAnlass = event(organisation, "erster");
        Event zweiterAnlass = event(organisation, "zweiter");
        MedienAsset erstesBild = eventBild(ersterAnlass, 1);
        MedienAsset zweitesBild = eventBild(zweiterAnlass, 0);

        List<MedienAsset> bilder = medienAssetRepository.findeEventBilder(
                List.of(ersterAnlass.getId(), zweiterAnlass.getId()), EntityTyp.EVENT, AssetTyp.COVER);

        assertThat(bilder).extracting(MedienAsset::getId)
                .containsExactly(zweitesBild.getId(), erstesBild.getId());
    }

    private Organisation neueOrganisation() {
        Organisation organisation = new Organisation();
        organisation.setName("Beispielverein");
        organisation.setSlug("beispiel-" + UUID.randomUUID());
        organisation.setTyp(OrgTyp.VEREIN);
        organisation.setBranche(Branche.SPORT);
        organisation.setStatus(OrgStatus.VERIFIED);
        return organisationRepository.saveAndFlush(organisation);
    }

    private Event event(Organisation organisation, String namenszusatz) {
        Event event = new Event();
        event.setOrg(organisation);
        event.setName("Anlass " + namenszusatz);
        event.setSlug("anlass-" + namenszusatz + "-" + UUID.randomUUID());
        event.setDatum(java.time.LocalDate.now().plusDays(1));
        return eventRepository.saveAndFlush(event);
    }

    private MedienAsset eventBild(Event event, int sortierung) {
        MedienAsset bild = new MedienAsset();
        bild.setDateiname("bild.jpg");
        bild.setContentType("image/jpeg");
        bild.setGroesseBytes(100);
        bild.setStoragePfad("event/" + event.getId() + "/bild.jpg");
        bild.setEntityTyp(EntityTyp.EVENT);
        bild.setEntityId(event.getId());
        bild.setAssetTyp(AssetTyp.COVER);
        bild.setSortierung(sortierung);
        return medienAssetRepository.saveAndFlush(bild);
    }

    private Projekt projekt(OrgStatus orgStatus, Sichtbarkeit sichtbarkeit) {
        String suffix = UUID.randomUUID().toString();
        Organisation organisation = new Organisation();
        organisation.setName("Beispielverein");
        organisation.setSlug("beispiel-" + suffix);
        organisation.setTyp(OrgTyp.VEREIN);
        organisation.setBranche(Branche.SPORT);
        organisation.setStatus(orgStatus);
        organisationRepository.saveAndFlush(organisation);

        Projekt projekt = new Projekt();
        projekt.setName("Beispielprojekt");
        projekt.setSlug("projekt-" + suffix);
        projekt.setOrg(organisation);
        projekt.setSichtbarkeit(sichtbarkeit);
        return projektRepository.saveAndFlush(projekt);
    }

    private MedienAsset cover(Projekt projekt, int sortierung) {
        MedienAsset cover = new MedienAsset();
        cover.setDateiname("cover.jpg");
        cover.setContentType("image/jpeg");
        cover.setGroesseBytes(100);
        cover.setStoragePfad("projekt/" + projekt.getId() + "/cover.jpg");
        cover.setEntityTyp(EntityTyp.PROJEKT);
        cover.setEntityId(projekt.getId());
        cover.setAssetTyp(AssetTyp.COVER);
        cover.setSortierung(sortierung);
        return medienAssetRepository.saveAndFlush(cover);
    }
}
