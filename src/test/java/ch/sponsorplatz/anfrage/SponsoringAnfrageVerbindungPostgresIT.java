package ch.sponsorplatz.anfrage;

import ch.sponsorplatz.organisation.Branche;
import ch.sponsorplatz.organisation.OrgStatus;
import ch.sponsorplatz.organisation.OrgTyp;
import ch.sponsorplatz.organisation.Organisation;
import ch.sponsorplatz.organisation.OrganisationRepository;
import ch.sponsorplatz.organisation.SponsorBranche;
import ch.sponsorplatz.shared.config.BetriebsUmgebung;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("prod")
class SponsoringAnfrageVerbindungPostgresIT {

    static {
        BetriebsUmgebung.bereit();
    }

    @DynamicPropertySource
    static void betriebswerte(DynamicPropertyRegistry registry) {
        BetriebsUmgebung.eintragen(registry, "anfrage_verbindung_postgres");
    }

    @Autowired private OrganisationRepository organisationen;
    @Autowired private SponsoringAnfrageRepository anfrageRepository;
    @Autowired private VertragRepository vertragRepository;
    @Autowired private SponsoringAnfrageService anfrageService;

    private final List<UUID> organisationsIds = new ArrayList<>();
    private final List<UUID> anfrageIds = new ArrayList<>();
    private final List<UUID> vertragsIds = new ArrayList<>();

    @AfterEach
    void bereinigeDaten() {
        vertragsIds.forEach(vertragRepository::deleteById);
        anfrageIds.forEach(anfrageRepository::deleteById);
        organisationsIds.forEach(organisationen::deleteById);
        vertragsIds.clear();
        anfrageIds.clear();
        organisationsIds.clear();
    }

    @Test
    void angenommeneAnfrageUndAktiveVertraegeStiftenVerbindung() {
        Organisation verein = neueOrganisation(OrgTyp.VEREIN);
        Organisation sponsorDurchAnnahme = neueOrganisation(OrgTyp.UNTERNEHMEN);
        Organisation sponsorImEntwurf = neueOrganisation(OrgTyp.UNTERNEHMEN);
        Organisation sponsorGekuendigt = neueOrganisation(OrgTyp.UNTERNEHMEN);

        anfrageRepository.saveAndFlush(neueAnfrage(
                verein, sponsorDurchAnnahme, AnfrageStatus.ANGENOMMEN));
        SponsoringAnfrage entwurfsAnfrage = anfrageRepository.saveAndFlush(
                neueAnfrage(sponsorImEntwurf, verein, AnfrageStatus.ABGELEHNT));
        SponsoringAnfrage gekuendigteAnfrage = anfrageRepository.saveAndFlush(
                neueAnfrage(sponsorGekuendigt, verein, AnfrageStatus.ABGELEHNT));

        vertragRepository.saveAndFlush(neuerVertrag(
                entwurfsAnfrage, verein, sponsorImEntwurf, VertragsStatus.ENTWURF));
        vertragRepository.saveAndFlush(neuerVertrag(
                gekuendigteAnfrage, verein, sponsorGekuendigt, VertragsStatus.GEKUENDIGT));

        Set<UUID> verbundeneIds = anfrageService.findeVerbundeneSponsorIds(verein.getId());

        assertThat(verbundeneIds).contains(sponsorDurchAnnahme.getId(), sponsorImEntwurf.getId())
                .doesNotContain(sponsorGekuendigt.getId());
    }

    private Organisation neueOrganisation(OrgTyp typ) {
        Organisation organisation = new Organisation();
        organisation.setName("Beispielorganisation");
        organisation.setSlug("beispiel-" + UUID.randomUUID());
        organisation.setTyp(typ);
        organisation.setStatus(OrgStatus.ACTIVE);
        organisation.setBeispiel(true);
        if (typ == OrgTyp.VEREIN) {
            organisation.setBranche(Branche.SPORT);
        } else {
            organisation.setSponsorBranche(SponsorBranche.VERSICHERUNG);
        }
        Organisation gespeichert = organisationen.saveAndFlush(organisation);
        organisationsIds.add(gespeichert.getId());
        return gespeichert;
    }

    private SponsoringAnfrage neueAnfrage(
            Organisation anfragender, Organisation empfaenger, AnfrageStatus status) {
        SponsoringAnfrage anfrage = new SponsoringAnfrage();
        anfrage.setAnfragenderOrg(anfragender);
        anfrage.setEmpfaengerOrg(empfaenger);
        anfrage.setStatus(status);
        anfrage.setNachricht("Beispielnachricht");
        anfrage.setKontaktName("Beispielkontakt");
        anfrage.setKontaktEmail("kontakt@example.test");
        SponsoringAnfrage gespeichert = anfrageRepository.saveAndFlush(anfrage);
        anfrageIds.add(gespeichert.getId());
        return gespeichert;
    }

    private Vertrag neuerVertrag(
            SponsoringAnfrage anfrage,
            Organisation verein,
            Organisation sponsor,
            VertragsStatus status) {
        Vertrag vertrag = new Vertrag();
        vertrag.setAnfrage(anfrage);
        vertrag.setOrg(verein);
        vertrag.setSponsorOrg(sponsor);
        vertrag.setOrgName(verein.getName());
        vertrag.setPaketName("Beispielpaket");
        vertrag.setPreisChf(new BigDecimal("100.00"));
        vertrag.setStatus(status);
        Vertrag gespeichert = vertragRepository.saveAndFlush(vertrag);
        vertragsIds.add(gespeichert.getId());
        return gespeichert;
    }
}
