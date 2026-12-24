package ch.sponsorplatz.anfrage;

import ch.sponsorplatz.organisation.Branche;
import ch.sponsorplatz.organisation.OrgStatus;
import ch.sponsorplatz.organisation.OrgTyp;
import ch.sponsorplatz.organisation.Organisation;
import ch.sponsorplatz.organisation.OrganisationRepository;
import ch.sponsorplatz.organisation.SponsorBranche;
import ch.sponsorplatz.shared.config.BetriebsUmgebung;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteVerbindungPort;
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
    @Autowired private VorteilsseiteVerbindungPort vorteilsseiteVerbindungen;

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
        Organisation sponsorDurchAnfrageInGegenrichtung = neueOrganisation(OrgTyp.UNTERNEHMEN);
        Organisation sponsorImEntwurf = neueOrganisation(OrgTyp.UNTERNEHMEN);
        Organisation sponsorUnterzeichnet = neueOrganisation(OrgTyp.UNTERNEHMEN);
        Organisation sponsorGekuendigt = neueOrganisation(OrgTyp.UNTERNEHMEN);
        Organisation ungepruefterVerein = neueOrganisation(OrgTyp.VEREIN, OrgStatus.PENDING);

        anfrageRepository.saveAndFlush(neueAnfrage(
                verein, sponsorDurchAnnahme, AnfrageStatus.ANGENOMMEN));
        anfrageRepository.saveAndFlush(neueAnfrage(
                sponsorDurchAnfrageInGegenrichtung, verein, AnfrageStatus.ANGENOMMEN));
        SponsoringAnfrage entwurfsAnfrage = anfrageRepository.saveAndFlush(
                neueAnfrage(sponsorImEntwurf, verein, AnfrageStatus.ABGELEHNT));
        SponsoringAnfrage unterzeichneteAnfrage = anfrageRepository.saveAndFlush(
                neueAnfrage(sponsorUnterzeichnet, verein, AnfrageStatus.ABGELEHNT));
        SponsoringAnfrage gekuendigteAnfrage = anfrageRepository.saveAndFlush(
                neueAnfrage(sponsorGekuendigt, verein, AnfrageStatus.ABGELEHNT));
        anfrageRepository.saveAndFlush(neueAnfrage(
                ungepruefterVerein, sponsorDurchAnnahme, AnfrageStatus.ANGENOMMEN));

        vertragRepository.saveAndFlush(neuerVertrag(
                entwurfsAnfrage, verein, sponsorImEntwurf, VertragsStatus.ENTWURF));
        vertragRepository.saveAndFlush(neuerVertrag(
                unterzeichneteAnfrage, verein, sponsorUnterzeichnet, VertragsStatus.UNTERZEICHNET));
        vertragRepository.saveAndFlush(neuerVertrag(
                gekuendigteAnfrage, verein, sponsorGekuendigt, VertragsStatus.GEKUENDIGT));

        Set<UUID> verbundeneIds = anfrageService.findeVerbundeneSponsoren(verein.getId());

        assertThat(verbundeneIds).contains(
                sponsorDurchAnnahme.getId(),
                sponsorDurchAnfrageInGegenrichtung.getId(),
                sponsorImEntwurf.getId(),
                sponsorUnterzeichnet.getId())
                .doesNotContain(sponsorGekuendigt.getId());
        assertThat(anfrageService.istVerbunden(verein.getId(), sponsorDurchAnnahme.getId())).isTrue();
        assertThat(anfrageService.istVerbunden(verein.getId(), sponsorDurchAnfrageInGegenrichtung.getId())).isTrue();
        assertThat(anfrageService.istVerbunden(verein.getId(), sponsorImEntwurf.getId())).isTrue();
        assertThat(anfrageService.istVerbunden(verein.getId(), sponsorUnterzeichnet.getId())).isTrue();
        assertThat(anfrageService.istVerbunden(verein.getId(), sponsorGekuendigt.getId())).isFalse();
        assertThat(anfrageService.istVerbunden(ungepruefterVerein.getId(), sponsorDurchAnnahme.getId())).isFalse();
        assertThat(vorteilsseiteVerbindungen.findeVerbundeneVereine(sponsorDurchAnnahme.getId()))
                .extracting(vereinView -> vereinView.id()).contains(verein.getId());
        assertThat(vorteilsseiteVerbindungen.findeVerbundeneVereine(sponsorDurchAnfrageInGegenrichtung.getId()))
                .extracting(vereinView -> vereinView.id()).contains(verein.getId());
        assertThat(vorteilsseiteVerbindungen.findeVerbundeneVereine(sponsorImEntwurf.getId()))
                .extracting(vereinView -> vereinView.id()).contains(verein.getId());
        assertThat(vorteilsseiteVerbindungen.findeVerbundeneVereine(sponsorUnterzeichnet.getId()))
                .extracting(vereinView -> vereinView.id()).contains(verein.getId());
        assertThat(vorteilsseiteVerbindungen.findeVerbundeneVereine(sponsorDurchAnnahme.getId()))
                .extracting(vereinView -> vereinView.id()).doesNotContain(ungepruefterVerein.getId());
        assertThat(vorteilsseiteVerbindungen.istVerbunden(sponsorDurchAnnahme.getId(), verein.getId()))
                .isEqualTo(anfrageService.istVerbunden(verein.getId(), sponsorDurchAnnahme.getId()));
    }

    private Organisation neueOrganisation(OrgTyp typ) {
        return neueOrganisation(typ, OrgStatus.ACTIVE);
    }

    private Organisation neueOrganisation(OrgTyp typ, OrgStatus status) {
        Organisation organisation = new Organisation();
        organisation.setName("Beispielorganisation");
        organisation.setSlug("beispiel-" + UUID.randomUUID());
        organisation.setTyp(typ);
        organisation.setStatus(status);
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
