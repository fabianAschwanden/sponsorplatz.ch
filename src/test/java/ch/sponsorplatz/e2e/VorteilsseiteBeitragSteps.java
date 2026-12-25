package ch.sponsorplatz.e2e;

import ch.sponsorplatz.benutzer.AppUser;
import ch.sponsorplatz.benutzer.AppUserRepository;
import ch.sponsorplatz.organisation.Branche;
import ch.sponsorplatz.organisation.MitgliedschaftService;
import ch.sponsorplatz.organisation.OrgStatus;
import ch.sponsorplatz.organisation.OrgTyp;
import ch.sponsorplatz.organisation.Organisation;
import ch.sponsorplatz.organisation.OrganisationRepository;
import ch.sponsorplatz.organisation.Rolle;
import ch.sponsorplatz.vorteilsseite.application.BeitragEingabe;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteNichtGefundenException;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteAblage;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteBeitragService;
import ch.sponsorplatz.vorteilsseite.domain.Kurzlink;
import ch.sponsorplatz.vorteilsseite.domain.Vorteilsseite;
import ch.sponsorplatz.vorteilsseite.domain.VorteilsseiteStatus;
import io.cucumber.java.After;
import io.cucumber.java.de.Angenommen;
import io.cucumber.java.de.Dann;
import io.cucumber.java.de.Wenn;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public class VorteilsseiteBeitragSteps {

    @Autowired private AppUserRepository benutzer;
    @Autowired private OrganisationRepository organisationen;
    @Autowired private MitgliedschaftService mitgliedschaften;
    @Autowired private VorteilsseiteAblage vorteilsseiten;
    @Autowired private VorteilsseiteBeitragService beitraege;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private MockMvc mockMvc;

    private UUID seiteId;
    private UUID partnerId;
    private UUID vereinId;
    private UUID partnerBeitragId;
    private String kurzlink;
    private String partnerSlug;
    private String vereinSlug;
    private String email;

    @Angenommen("eine freigegebene Vorteilsseite für Beiträge besteht")
    public void freigegebeneSeiteBesteht() {
        email = E2EFixtures.SPONSOR_EMAIL;
        AppUser benutzerKonto = benutzer.findByEmail(email).orElseThrow();
        Organisation partner = organisationen.findBySlug("muster-versicherung").orElseThrow();
        partnerId = partner.getId();
        partnerSlug = partner.getSlug();

        Organisation verein = new Organisation();
        verein.setName("Beispielverein Beiträge");
        verein.setSlug("beispielverein-beitraege-" + UUID.randomUUID());
        verein.setTyp(OrgTyp.VEREIN);
        verein.setBranche(Branche.SPORT);
        verein.setStatus(OrgStatus.VERIFIED);
        verein = organisationen.saveAndFlush(verein);
        vereinId = verein.getId();
        vereinSlug = verein.getSlug();
        mitgliedschaften.fuegeHinzu(vereinId, benutzerKonto.getId(), Rolle.ORG_OWNER, null);

        kurzlink = Kurzlink.neu().wert();
        seiteId = UUID.randomUUID();
        Instant freigabe = Instant.now();
        vorteilsseiten.speichere(new Vorteilsseite(
                seiteId, vereinId, partnerId, new Kurzlink(kurzlink), false,
                VorteilsseiteStatus.FREIGEGEBEN, freigabe, freigabe, null, List.of()));
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(email, "", List.of()));
    }

    @Wenn("Verein und Partner je einen Beitrag einstellen")
    public void beideOrganisationenStellenEinenBeitragEin() {
        partnerBeitragId = beitraege.speichere(
                partnerSlug, kurzlink, null,
                new BeitragEingabe("Partnerbeitrag", "Ein Beitrag des Partners", LocalDate.of(2026, 12, 24),
                        null, null), null);
        beitraege.speichere(
                vereinSlug, kurzlink, null,
                new BeitragEingabe("Vereinsbeitrag", "Ein Beitrag des Vereins", LocalDate.of(2026, 12, 25),
                        null, null), null);
    }

    @Dann("sieht jede Organisation den eigenen Beitrag und kann den fremden nicht ändern")
    public void jedeOrganisationKannNurEigenesAendern() throws Exception {
        assertThat(beitraege.pflege(vereinSlug, kurzlink).beitraege())
                .filteredOn(beitrag -> beitrag.eigenerBeitrag())
                .extracting(beitrag -> beitrag.titel())
                .containsExactly("Vereinsbeitrag");
        assertThat(beitraege.pflege(partnerSlug, kurzlink).beitraege())
                .filteredOn(beitrag -> beitrag.eigenerBeitrag())
                .extracting(beitrag -> beitrag.titel())
                .containsExactly("Partnerbeitrag");
        assertThatThrownBy(() -> beitraege.speichere(
                vereinSlug, kurzlink, partnerBeitragId,
                new BeitragEingabe("Fremde Änderung", "Text", null, null, null), null))
                .isInstanceOf(VorteilsseiteNichtGefundenException.class);
        assertThat(mockMvc.perform(get("/v/{kurzlink}", kurzlink))
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse()
                        .getContentAsString())
                .contains("Partnerbeitrag", "Vereinsbeitrag");
    }

    @Wenn("vier Beiträge mit unterschiedlichen Daten bestehen")
    public void vierBeitraegeMitUnterschiedlichenDaten() {
        for (int tag = 1; tag <= 4; tag++) {
            beitraege.speichere(
                    tag % 2 == 0 ? vereinSlug : partnerSlug,
                    kurzlink, null,
                    new BeitragEingabe(
                            "Beitrag " + tag, "Text " + tag, LocalDate.of(2026, 12, tag), null, null),
                    null);
        }
    }

    @Dann("zeigt die Vorteilsseite die drei neuesten Beiträge in der richtigen Reihenfolge")
    public void neuesteDreiWerdenAngezeigt() throws Exception {
        String html = mockMvc.perform(get("/v/{kurzlink}", kurzlink))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(html.indexOf("Beitrag 4")).isLessThan(html.indexOf("Beitrag 3"));
        assertThat(html.indexOf("Beitrag 3")).isLessThan(html.indexOf("Beitrag 2"));
        assertThat(html).doesNotContain("Beitrag 1");
    }

    @After
    public void bereinigeBeitragsszenario() {
        if (seiteId != null) {
            jdbc.update("delete from beitrag where vorteilsseite_id = ?", seiteId);
            jdbc.update("delete from vorteilsseite where id = ?", seiteId);
        }
        SecurityContextHolder.clearContext();
    }
}
