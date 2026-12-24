package ch.sponsorplatz.e2e;

import ch.sponsorplatz.benachrichtigung.BenachrichtigungRepository;
import ch.sponsorplatz.benachrichtigung.BenachrichtigungTyp;
import ch.sponsorplatz.benutzer.AppUser;
import ch.sponsorplatz.benutzer.AppUserRepository;
import ch.sponsorplatz.engagement.application.EngagementErinnerungService;
import ch.sponsorplatz.organisation.MitgliedschaftService;
import ch.sponsorplatz.organisation.Rolle;
import ch.sponsorplatz.projekt.Projekt;
import ch.sponsorplatz.projekt.ProjektRepository;
import ch.sponsorplatz.projekt.SponsoringPaket;
import ch.sponsorplatz.projekt.SponsoringPaketRepository;
import io.cucumber.java.de.Dann;
import io.cucumber.java.de.Wenn;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

public class EngagementErinnerungSteps {

    @Autowired private E2EContext ctx;
    @Autowired private SponsoringPaketRepository pakete;
    @Autowired private ProjektRepository projekte;
    @Autowired private AppUserRepository benutzer;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private MitgliedschaftService mitgliedschaften;
    @Autowired private BenachrichtigungRepository benachrichtigungen;
    @Autowired private E2EMailCaptureConfig.CapturingMailVersand mails;
    @Autowired private EngagementErinnerungService erinnerungen;

    @Wenn("das Engagement endet in 90 Tagen und ein Vereinsmitglied kann es bearbeiten")
    @Transactional
    public void richteVereinsmitgliedUndLaufzeitEin() {
        LocalDate heute = LocalDate.now(ZoneId.of("Europe/Zurich"));
        SponsoringPaket paket = pakete.findById(ctx.daten("engagementPaketId")).orElseThrow();
        Projekt projekt = paket.getProjekt();
        projekt.setStartDatum(heute.minusDays(1));
        projekt.setEndDatum(heute.plusDays(90));
        projekte.saveAndFlush(projekt);

        AppUser vereinsmitglied = new AppUser();
        vereinsmitglied.setEmail(ctx.eindeutigeEmail("verein-editor"));
        vereinsmitglied.setAnzeigename("Beispiel Vereinsmitglied");
        vereinsmitglied.setPasswortHash(passwordEncoder.encode("E2E-Testpasswort"));
        vereinsmitglied.setAktiv(true);
        vereinsmitglied = benutzer.saveAndFlush(vereinsmitglied);
        mitgliedschaften.fuegeHinzu(
                ctx.daten("engagementVereinId"), vereinsmitglied.getId(), Rolle.ORG_EDITOR, null);
        ctx.getDaten().put("erinnerungVereinsmitgliedId", vereinsmitglied.getId());
    }

    @Wenn("die Mail-Erfassung geleert wird")
    public void leereMailErfassung() {
        mails.leere();
    }

    @Wenn("der nächste Mail-Versand fehlschlägt")
    public void fehlerBeimNaechstenMailVersand() {
        mails.fehlerBeiNaechsterPlainMail();
    }

    @Wenn("die tägliche Erinnerung läuft")
    public void sendeErinnerungen() {
        erinnerungen.sendeFaelligeErinnerungen();
    }

    @Wenn("die tägliche Erinnerung erneut läuft")
    public void sendeErinnerungenErneut() {
        erinnerungen.sendeFaelligeErinnerungen();
    }

    @Dann("erhält der Sponsor genau eine Erinnerung und der Verein keine")
    public void sponsorErhaeltEinmalErinnerung() {
        UUID sponsorUserId = benutzer.findByEmail(E2EFixtures.SPONSOR_EMAIL).orElseThrow().getId();
        UUID vereinsUserId = ctx.daten("erinnerungVereinsmitgliedId");
        assertThat(benachrichtigungen.findByEmpfaengerIdOrderByCreatedAtDesc(sponsorUserId))
                .filteredOn(n -> n.getTyp() == BenachrichtigungTyp.SYSTEM)
                .hasSize(1);
        assertThat(benachrichtigungen.findByEmpfaengerIdOrderByCreatedAtDesc(vereinsUserId)).isEmpty();
        assertThat(mails.nachrichten()).hasSize(1);
        assertThat(mails.nachrichten().getFirst().empfaenger()).isEqualTo(E2EFixtures.SPONSOR_EMAIL);
        assertThat(mails.nachrichten().getFirst().inhalt())
                .contains("http://localhost:8080/organisationen/muster-versicherung/engagements/");
    }

    @Dann("bleibt eine Plattform-Benachrichtigung und es ist keine E-Mail versandt")
    public void mailFehlerLaesstPlattformbenachrichtigungBestehen() {
        UUID sponsorUserId = benutzer.findByEmail(E2EFixtures.SPONSOR_EMAIL).orElseThrow().getId();
        assertThat(benachrichtigungen.findByEmpfaengerIdOrderByCreatedAtDesc(sponsorUserId))
                .filteredOn(n -> n.getTyp() == BenachrichtigungTyp.SYSTEM)
                .hasSize(1);
        assertThat(mails.nachrichten()).isEmpty();
    }

    @Dann("ist die Plattform-Benachrichtigung einmal vorhanden und eine E-Mail versandt")
    public void mailWirdErneutVersandt() {
        UUID sponsorUserId = benutzer.findByEmail(E2EFixtures.SPONSOR_EMAIL).orElseThrow().getId();
        assertThat(benachrichtigungen.findByEmpfaengerIdOrderByCreatedAtDesc(sponsorUserId))
                .filteredOn(n -> n.getTyp() == BenachrichtigungTyp.SYSTEM)
                .hasSize(1);
        assertThat(mails.nachrichten()).hasSize(1);
    }
}
