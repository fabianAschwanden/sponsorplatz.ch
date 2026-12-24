package ch.sponsorplatz.e2e;

import ch.sponsorplatz.benutzer.AppUserRepository;
import ch.sponsorplatz.organisation.Branche;
import ch.sponsorplatz.organisation.MitgliedschaftService;
import ch.sponsorplatz.organisation.OrgStatus;
import ch.sponsorplatz.organisation.OrgTyp;
import ch.sponsorplatz.organisation.Organisation;
import ch.sponsorplatz.organisation.OrganisationRepository;
import ch.sponsorplatz.organisation.Rolle;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseitePdfPort;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteService;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteTeilenKitView;
import io.cucumber.java.After;
import io.cucumber.java.de.Angenommen;
import io.cucumber.java.de.Dann;
import io.cucumber.java.de.Wenn;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.io.ByteArrayInputStream;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

public class VorteilsseiteTeilenKitSteps {

    @Autowired private AppUserRepository benutzer;
    @Autowired private OrganisationRepository organisationen;
    @Autowired private MitgliedschaftService mitgliedschaften;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private VorteilsseiteService service;
    @Autowired private VorteilsseitePdfPort pdf;

    private UUID benutzerId;
    private UUID vereinId;
    private UUID partnerId;
    private String vereinSlug;
    private String partnerSlug;
    private String kurzlink;
    private VorteilsseiteTeilenKitView kit;
    private byte[] plakat;

    @Angenommen("eine Vorteilsseite mit Bearbeitungsrecht besteht")
    public void vorteilsseiteMitBearbeitungsrechtBesteht() {
        legeSeiteAn(true);
    }

    @Angenommen("eine freigegebene Vorteilsseite mit Vereinsname besteht")
    public void freigegebeneVorteilsseiteBesteht() {
        legeSeiteAn(true);
    }

    @Angenommen("eine noch nicht freigegebene Vorteilsseite besteht")
    public void entwurfVorteilsseiteBesteht() {
        legeSeiteAn(false);
    }

    @Wenn("das Teilen-Kit geöffnet wird")
    public void teilenKitOeffnen() {
        erzeugeKit();
    }

    @Wenn("das Teilen-Kit erzeugt wird")
    public void teilenKitErzeugen() {
        erzeugeKit();
    }

    @Wenn("das Teilen-Kit geöffnet und das Plakat erzeugt wird")
    public void teilenKitUndPlakatErzeugen() {
        erzeugeKit();
        plakat = pdf.erzeugePlakat(kit);
    }

    @Dann("enthält es den Link, den Chat-Text, die Mail-Vorlage und ein A4-Plakat mit QR-Code")
    public void alleTeilenMaterialienSindVorhanden() {
        assertThat(kit.adresse()).contains("/v/" + kurzlink);
        assertThat(kit.chatText()).contains(kit.adresse());
        assertThat(kit.mailBetreff()).contains(kit.vereinName());
        assertThat(kit.mailText()).contains(kit.vereinName(), kit.adresse());
        assertThat(kit.qrCodeDataUrl()).startsWith("data:image/png;base64,");
        assertThat(new String(plakat, 0, 4, java.nio.charset.StandardCharsets.ISO_8859_1)).isEqualTo("%PDF");
    }

    @Dann("nennen Link, Chat-Text, Mail-Vorlage und Plakat den Verein und die Adresse der Vorteilsseite")
    public void teilenMaterialienNennenVereinUndAdresse() throws Exception {
        assertThat(kit.linkBeschreibung()).contains(kit.vereinName(), kit.adresse(), kit.partnerinAnzeige());
        assertThat(kit.chatText()).contains(kit.vereinName(), kit.adresse(), kit.partnerinAnzeige());
        assertThat(kit.mailText()).contains(kit.vereinName(), kit.adresse(), kit.partnerinAnzeige());
        assertThat(kit.partnerinAnzeige()).isEqualTo("Versicherungspartnerin");
        assertThat(pdfText()).contains(kit.vereinName(), kit.adresse(), kit.partnerinAnzeige());
        try (PDDocument dokument = PDDocument.load(new ByteArrayInputStream(plakat))) {
            assertThat(dokument.getPage(0).getMediaBox().getWidth()).isBetween(590f, 600f);
            assertThat(dokument.getPage(0).getMediaBox().getHeight()).isBetween(837f, 847f);
        }
    }

    @Dann("warnen Kit und Plakat vor dem Verteilen")
    public void kitUndPlakatWarnenVorVerteilen() throws Exception {
        assertThat(kit.nichtVerteilen()).isTrue();
        assertThat(kit.verteilHinweis()).contains("Noch nicht verteilen", "nicht freigegeben");
        assertThat(pdfText()).contains("Entwurf", "nicht verteilen", "Noch nicht verteilen");
    }

    @After
    public void bereinigeTeilenKit() {
        if (vereinId != null && kurzlink != null) {
            UUID seiteId = jdbc.queryForObject(
                    "select id from vorteilsseite where kurzlink = ?", UUID.class, kurzlink);
            jdbc.update("delete from audit_log where ziel_id = ?", seiteId);
            jdbc.update("delete from vorteil where vorteilsseite_id = ?", seiteId);
            jdbc.update("delete from vorteilsseite where id = ?", seiteId);
            jdbc.update(
                    "delete from sponsoring_anfrage where anfragender_org_id = ? and empfaenger_org_id = ?",
                    partnerId, vereinId);
        }
        SecurityContextHolder.clearContext();
    }

    private void legeSeiteAn(boolean freigegeben) {
        var konto = benutzer.findByEmail(E2EFixtures.SPONSOR_EMAIL).orElseThrow();
        benutzerId = konto.getId();
        Organisation partner = organisationen.findBySlug("muster-versicherung").orElseThrow();
        partnerId = partner.getId();
        partnerSlug = partner.getSlug();

        Organisation verein = new Organisation();
        verein.setName("Beispielverein Teilen-Kit");
        verein.setSlug("teilen-kit-" + UUID.randomUUID());
        verein.setTyp(OrgTyp.VEREIN);
        verein.setBranche(Branche.SPORT);
        verein.setStatus(OrgStatus.VERIFIED);
        verein = organisationen.saveAndFlush(verein);
        vereinId = verein.getId();
        vereinSlug = verein.getSlug();
        mitgliedschaften.fuegeHinzu(vereinId, benutzerId, Rolle.ORG_OWNER, null);

        jdbc.update("""
                insert into sponsoring_anfrage
                    (id, paket_id, anfragender_org_id, empfaenger_org_id, status)
                values (?, null, ?, ?, 'ANGENOMMEN')
                """, UUID.randomUUID(), partnerId, vereinId);
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(
                        E2EFixtures.SPONSOR_EMAIL, "", List.of()));

        kurzlink = service.legeAn(partnerSlug, vereinId, benutzerId);
        if (freigegeben) {
            service.erteileFreigabe(partnerSlug, kurzlink, benutzerId);
            service.erteileFreigabe(vereinSlug, kurzlink, benutzerId);
        }
    }

    private void erzeugeKit() {
        kit = service.teilenKit(partnerSlug, kurzlink);
        plakat = pdf.erzeugePlakat(kit);
    }

    private String pdfText() throws Exception {
        try (PDDocument dokument = PDDocument.load(new ByteArrayInputStream(plakat))) {
            return new PDFTextStripper().getText(dokument).replaceAll("\\s+", " ");
        }
    }
}
