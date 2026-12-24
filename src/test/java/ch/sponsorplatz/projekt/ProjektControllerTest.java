package ch.sponsorplatz.projekt;

import ch.sponsorplatz.gegenleistung.application.GegenleistungTypView;
import ch.sponsorplatz.gegenleistung.application.GegenleistungView;
import ch.sponsorplatz.gegenleistung.application.GegenleistungView;
import ch.sponsorplatz.shared.config.SecurityConfig;
import ch.sponsorplatz.organisation.Organisation;
import ch.sponsorplatz.organisation.OrgTyp;
import ch.sponsorplatz.organisation.AccessControl;
import ch.sponsorplatz.organisation.OrganisationService;
import ch.sponsorplatz.benutzer.SponsorplatzUserDetailsService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = ProjektController.class)
@Import(SecurityConfig.class)
@ActiveProfiles("dev")
class ProjektControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProjektService projektService;

    @MockitoBean
    private SponsoringPaketService paketService;

    @MockitoBean
    private OrganisationService orgService;

    @MockitoBean
    private SponsorplatzUserDetailsService userDetailsService;

    @MockitoBean
    private AccessControl accessControl;

    @MockitoBean
    private MedienAssetService medienAssetService;

    @MockitoBean
    private PaketEntwurfPort paketEntwurfService;

    private Organisation testOrg() {
        Organisation org = new Organisation();
        org.setId(UUID.randomUUID());
        org.setName("FC Test");
        org.setSlug("fc-test");
        org.setTyp(OrgTyp.VEREIN);
        return org;
    }

    private Projekt testProjekt(Organisation org) {
        Projekt p = new Projekt();
        p.setId(UUID.randomUUID());
        p.setOrg(org);
        p.setName("Sommerfest 2026");
        p.setSlug("sommerfest-2026");
        p.setSichtbarkeit(Sichtbarkeit.ENTWURF);
        return p;
    }

    /** PCTRL-01: Projekt-Liste wird angezeigt. */
    @Test
    @WithMockUser
    void listeWirdAngezeigt() throws Exception {
        Organisation org = testOrg();
        when(accessControl.kannOrgEditierenNachSlug(eq("fc-test"), any())).thenReturn(true);
        when(orgService.findeViewNachSlug("fc-test")).thenReturn(Optional.of(ch.sponsorplatz.organisation.OrganisationView.von(org)));
        when(projektService.findeNachOrg(org.getId())).thenReturn(List.of());

        mockMvc.perform(get("/organisationen/fc-test/projekte"))
                .andExpect(status().isOk())
                .andExpect(view().name("projekt/projekt-liste"))
                .andExpect(model().attributeExists("projekte"));
    }

    /** PROJ-LIST-01: Listen-UX (Toolbar/Zähler/Sort) + Sortierung nach Name absteigend. */
    @Test
    @WithMockUser
    void listeListenUxUndSort() throws Exception {
        Organisation meineOrg = testOrg();
        when(accessControl.kannOrgEditierenNachSlug(eq("fc-test"), any())).thenReturn(true);
        when(orgService.findeViewNachSlug("fc-test")).thenReturn(Optional.of(ch.sponsorplatz.organisation.OrganisationView.von(meineOrg)));
        when(projektService.findeViewsNachOrg(meineOrg.getId())).thenReturn(List.of(
                projektView("Alpha", "alpha"), projektView("Zeta", "zeta")));

        var html = mockMvc.perform(get("/organisationen/fc-test/projekte")
                        .param("sort", "name").param("dir", "desc"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("liste-anzahl")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("liste-sort")))
                .andReturn().getResponse().getContentAsString();
        org.assertj.core.api.Assertions.assertThat(html.indexOf("Zeta")).isLessThan(html.indexOf("Alpha"));
    }

    private ProjektView projektView(String name, String slug) {
        ch.sponsorplatz.projekt.Projekt p = new ch.sponsorplatz.projekt.Projekt();
        p.setId(UUID.randomUUID());
        p.setName(name);
        p.setSlug(slug);
        p.setSichtbarkeit(ch.sponsorplatz.projekt.Sichtbarkeit.OEFFENTLICH);
        p.setKategorie("Sport");
        p.setOrt("Zürich");
        p.setOrg(testOrg());
        return ProjektView.von(p, null);
    }

    /** PCTRL-02: Neues-Formular wird angezeigt. */
    @Test
    @WithMockUser
    void neuesFormularWirdAngezeigt() throws Exception {
        Organisation org = testOrg();
        when(accessControl.kannOrgEditierenNachSlug(eq("fc-test"), any())).thenReturn(true);
        when(orgService.findeViewNachSlug("fc-test")).thenReturn(Optional.of(ch.sponsorplatz.organisation.OrganisationView.von(org)));

        mockMvc.perform(get("/organisationen/fc-test/projekte/neu"))
                .andExpect(status().isOk())
                .andExpect(view().name("projekt/projekt-form"))
                .andExpect(model().attributeExists("projektForm"));
    }

    /** PCTRL-03: Projekt speichern redirected. */
    @Test
    @WithMockUser
    void speichernRedirected() throws Exception {
        Organisation org = testOrg();
        Projekt projekt = testProjekt(org);
        when(accessControl.kannOrgEditierenNachSlug(eq("fc-test"), any())).thenReturn(true);
        when(orgService.findeViewNachSlug("fc-test")).thenReturn(Optional.of(ch.sponsorplatz.organisation.OrganisationView.von(org)));
        when(projektService.erstelleAusFormAlsView(any(), eq("Sommerfest 2026"), any(), any(), any(), any(), any()))
                .thenReturn(ProjektView.von(projekt));

        mockMvc.perform(post("/organisationen/fc-test/projekte/speichern")
                        .with(csrf())
                        .param("name", "Sommerfest 2026")
                        .param("beschreibung", "Tolles Fest"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/organisationen/fc-test/projekte/sommerfest-2026"));
    }

    /** PCTRL-04: Detail zeigt Projekt und Pakete. */
    @Test
    @WithMockUser
    void detailZeigtProjektUndPakete() throws Exception {
        Organisation org = testOrg();
        Projekt projekt = testProjekt(org);
        when(accessControl.kannOrgEditierenNachSlug(eq("fc-test"), any())).thenReturn(true);
        when(orgService.findeViewNachSlug("fc-test")).thenReturn(Optional.of(ch.sponsorplatz.organisation.OrganisationView.von(org)));
        when(projektService.findeViewNachSlugOderWirf("sommerfest-2026")).thenReturn(ProjektView.von(projekt));
        when(paketService.findeViewsNachProjekt(projekt.getId())).thenReturn(List.of());
        when(paketService.katalog()).thenReturn(List.of(
                new GegenleistungTypView("stand", "pilot.gegenleistung.stand", true, 0),
                new GegenleistungTypView("trikot", "pilot.gegenleistung.trikot", false, 6)));
        when(medienAssetService.findeBilderUndAnhaengeViews(EntityTyp.PROJEKT, projekt.getId()))
                .thenReturn(new MedienAssetService.BilderUndAnhaenge(List.of(), List.of()));

        mockMvc.perform(get("/organisationen/fc-test/projekte/sommerfest-2026"))
                .andExpect(status().isOk())
                .andExpect(view().name("projekt/projekt-detail"))
                .andExpect(model().attributeExists("projekt", "pakete"));
    }

    @Test
    @WithMockUser
    void paketformularOhneGegenleistungZeigtVerstaendlichenFehler() throws Exception {
        Organisation org = testOrg();
        Projekt projekt = testProjekt(org);
        when(accessControl.kannOrgEditierenNachSlug(eq("fc-test"), any())).thenReturn(true);
        when(orgService.findeViewNachSlug("fc-test"))
                .thenReturn(Optional.of(ch.sponsorplatz.organisation.OrganisationView.von(org)));
        when(projektService.findeViewNachSlugOderWirf("sommerfest-2026"))
                .thenReturn(ProjektView.von(projekt));
        when(paketService.findeViewsNachProjekt(projekt.getId())).thenReturn(List.of());
        when(paketService.katalog()).thenReturn(List.of(
                new GegenleistungTypView("stand", "pilot.gegenleistung.stand", true, 0)));

        mockMvc.perform(post("/organisationen/fc-test/projekte/sommerfest-2026/pakete/speichern")
                        .with(csrf())
                        .param("name", "Gold")
                        .param("beschreibung", "Beispiel")
                        .param("preisChf", "1000")
                        .param("gegenleistungenListe[0].typCode", "stand")
                        .param("gegenleistungenListe[0].reichweitePersonen", "45"))
                .andExpect(status().isOk())
                .andExpect(view().name("projekt/projekt-detail"))
                .andExpect(content().string(containsString(
                        "Prüft die Gegenleistungen und ergänzt die fehlenden Angaben.")))
                .andExpect(content().string(containsString("value=\"45\"")))
                .andExpect(content().string(containsString(
                        "Gebt die Verfügbarkeit mit höchstens 200 Zeichen an.")));
    }

    @Test
    @WithMockUser
    void paketformularKannOhneJavascriptEineZeileHinzufuegen() throws Exception {
        Organisation org = testOrg();
        Projekt projekt = testProjekt(org);
        when(accessControl.kannOrgEditierenNachSlug(eq("fc-test"), any())).thenReturn(true);
        when(orgService.findeViewNachSlug("fc-test"))
                .thenReturn(Optional.of(ch.sponsorplatz.organisation.OrganisationView.von(org)));
        when(projektService.findeViewNachSlugOderWirf("sommerfest-2026"))
                .thenReturn(ProjektView.von(projekt));
        when(paketService.findeViewsNachProjekt(projekt.getId())).thenReturn(List.of());
        when(paketService.katalog()).thenReturn(List.of(
                new GegenleistungTypView("stand", "pilot.gegenleistung.stand", true, 0)));

        mockMvc.perform(post("/organisationen/fc-test/projekte/sommerfest-2026/pakete/speichern")
                        .with(csrf())
                        .param("name", "Gold")
                        .param("gegenleistungenListe[0].typCode", "stand")
                        .param("gegenleistungenListe[0].reichweitePersonen", "30")
                        .param("gegenleistungenListe[0].verfuegbarkeit", "Einmal pro Saison")
                        .param("gegenleistungAktion", "hinzufuegen"))
                .andExpect(status().isOk())
                .andExpect(view().name("projekt/projekt-detail"))
                .andExpect(content().string(containsString(
                        "gegenleistungenListe[1].typCode")));
    }

    @Test
    @WithMockUser
    void paketWirdMitGegenleistungErstellt() throws Exception {
        Organisation org = testOrg();
        Projekt projekt = testProjekt(org);
        when(accessControl.kannOrgEditierenNachSlug(eq("fc-test"), any())).thenReturn(true);
        when(orgService.findeViewNachSlug("fc-test"))
                .thenReturn(Optional.of(ch.sponsorplatz.organisation.OrganisationView.von(org)));
        when(projektService.findeViewNachSlugOderWirf("sommerfest-2026"))
                .thenReturn(ProjektView.von(projekt));

        mockMvc.perform(post("/organisationen/fc-test/projekte/sommerfest-2026/pakete/speichern")
                        .with(csrf())
                        .param("name", "Gold")
                        .param("gegenleistungenListe[0].typCode", "stand")
                        .param("gegenleistungenListe[0].reichweitePersonen", "30")
                        .param("gegenleistungenListe[0].verfuegbarkeit", "Einmal pro Saison"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/organisationen/fc-test/projekte/sommerfest-2026"));

        verify(paketService).erstelleNachProjektSlug(eq("sommerfest-2026"), eq("Gold"), eq(null), eq(null), any());
    }

    @Test
    @WithMockUser
    void vorschauWirdOhneJavascriptMitDemSponsorfragmentGerendert() throws Exception {
        Organisation org = testOrg();
        Projekt projekt = testProjekt(org);
        SponsoringPaketView vorschau = new SponsoringPaketView(
                null, "Beispielpaket", "Beschreibung", null, true,
                List.of(new GegenleistungView(
                        "stand", "pilot.gegenleistung.stand", true, 30, null, "Einmal pro Saison", 0)),
                1, 0, true);
        when(accessControl.kannOrgEditierenNachSlug(eq("fc-test"), any())).thenReturn(true);
        when(orgService.findeViewNachSlug("fc-test"))
                .thenReturn(Optional.of(ch.sponsorplatz.organisation.OrganisationView.von(org)));
        when(projektService.findeViewNachSlugOderWirf("sommerfest-2026"))
                .thenReturn(ProjektView.von(projekt));
        when(paketService.vorschau(any(SponsoringPaketFormDto.class))).thenReturn(vorschau);
        when(paketService.katalog()).thenReturn(List.of(
                new GegenleistungTypView("stand", "pilot.gegenleistung.stand", true, 0)));

        mockMvc.perform(post("/organisationen/fc-test/projekte/sommerfest-2026/pakete/speichern")
                        .with(csrf())
                        .param("name", "Beispielpaket")
                        .param("gegenleistungAktion", "vorschau"))
                .andExpect(status().isOk())
                .andExpect(view().name("projekt/projekt-detail"))
                .andExpect(content().string(containsString("So sieht ein Sponsor das Paket")))
                .andExpect(content().string(containsString("Beispielpaket")))
                .andExpect(content().string(containsString("Aktivierbar")));

        verify(paketService, never())
                .erstelleNachProjektSlug(any(), any(), any(), any(), any());
    }

    @Test
    @WithMockUser
    void paketentwurfFuelltDasFormularVorOhneSchonEinPaketAnzulegen() throws Exception {
        Organisation org = testOrg();
        Projekt projekt = testProjekt(org);
        UUID entwurfId = UUID.randomUUID();
        when(accessControl.kannOrgEditierenNachSlug(eq("fc-test"), any())).thenReturn(true);
        when(orgService.findeViewNachSlug("fc-test"))
                .thenReturn(Optional.of(ch.sponsorplatz.organisation.OrganisationView.von(org)));
        when(projektService.findeViewNachSlugOderWirf("sommerfest-2026"))
                .thenReturn(ProjektView.von(projekt));
        when(paketEntwurfService.findeBereitenFuerBearbeitung(org.getId(), entwurfId, "user"))
                .thenReturn(new PaketEntwurfView(entwurfId, "Probepaket", "stand, trikot"));
        when(paketService.katalog()).thenReturn(List.of(
                new GegenleistungTypView("stand", "pilot.gegenleistung.stand", true, 0),
                new GegenleistungTypView("trikot", "pilot.gegenleistung.trikot", false, 6)));

        mockMvc.perform(post(
                        "/organisationen/fc-test/projekte/sommerfest-2026/paket-entwuerfe/{id}/uebernehmen",
                        entwurfId)
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(view().name("projekt/projekt-detail"))
                .andExpect(content().string(containsString("value=\"Probepaket\"")))
                .andExpect(content().string(containsString("value=\"" + entwurfId + "\"")));

        verify(paketService, never())
                .erstelleNachProjektSlug(any(), any(), any(), any(), any());
        verify(paketEntwurfService, never())
                .markiereUebernommen(any(), any(), any());
    }

    @Test
    @WithMockUser
    void paketentwurfWirdErstBeimSpeichernAlsUebernommenMarkiert() throws Exception {
        Organisation org = testOrg();
        Projekt projekt = testProjekt(org);
        UUID entwurfId = UUID.randomUUID();
        when(accessControl.kannOrgEditierenNachSlug(eq("fc-test"), any())).thenReturn(true);
        when(orgService.findeViewNachSlug("fc-test"))
                .thenReturn(Optional.of(ch.sponsorplatz.organisation.OrganisationView.von(org)));
        when(projektService.findeViewNachSlugOderWirf("sommerfest-2026"))
                .thenReturn(ProjektView.von(projekt));

        mockMvc.perform(post("/organisationen/fc-test/projekte/sommerfest-2026/pakete/speichern")
                        .with(csrf())
                        .param("entwurfId", entwurfId.toString())
                        .param("name", "Beispielpaket")
                        .param("gegenleistungenListe[0].typCode", "stand")
                        .param("gegenleistungenListe[0].reichweitePersonen", "30")
                        .param("gegenleistungenListe[0].verfuegbarkeit", "Einmal pro Saison"))
                .andExpect(status().is3xxRedirection());

        verify(paketService).erstelleNachProjektSlug(
                eq("sommerfest-2026"), eq("Beispielpaket"), eq(null), eq(null), any());
        verify(paketEntwurfService).markiereUebernommen(org.getId(), entwurfId, "user");
    }

    @Test
    @WithMockUser
    void paketentwurfKannOhneBearbeitungsrechtNichtVerworfenWerden() throws Exception {
        when(accessControl.kannOrgEditierenNachSlug(eq("fc-test"), any())).thenReturn(false);

        mockMvc.perform(post("/organisationen/fc-test/projekte/sommerfest-2026/paket-entwuerfe/{id}/verwerfen",
                        UUID.randomUUID())
                        .with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser
    void paketWirdUeberIdImPfadAktualisiert() throws Exception {
        Organisation org = testOrg();
        Projekt projekt = testProjekt(org);
        UUID paketId = UUID.randomUUID();
        when(accessControl.kannOrgEditierenNachSlug(eq("fc-test"), any())).thenReturn(true);
        when(orgService.findeViewNachSlug("fc-test"))
                .thenReturn(Optional.of(ch.sponsorplatz.organisation.OrganisationView.von(org)));
        when(projektService.findeViewNachSlugOderWirf("sommerfest-2026"))
                .thenReturn(ProjektView.von(projekt));

        mockMvc.perform(post("/organisationen/fc-test/projekte/sommerfest-2026/pakete/{paketId}/speichern", paketId)
                        .with(csrf())
                        .param("name", "Gold")
                        .param("gegenleistungenListe[0].typCode", "stand")
                        .param("gegenleistungenListe[0].reichweitePersonen", "30")
                        .param("gegenleistungenListe[0].verfuegbarkeit", "Einmal pro Saison"))
                .andExpect(status().is3xxRedirection());

        verify(paketService).aktualisiereNachProjektSlug(eq("sommerfest-2026"), eq(paketId), eq("Gold"),
                eq(null), eq(null), any());
    }

    @Test
    @WithMockUser
    void projektseiteZeigtTypUndAktivitaet() throws Exception {
        Organisation org = testOrg();
        Projekt projekt = testProjekt(org);
        SponsoringPaket paket = new SponsoringPaket();
        paket.setId(UUID.randomUUID());
        paket.setName("Gold");
        paket.setAktiv(true);
        List<GegenleistungView> gegenleistungen = List.of(
                new GegenleistungView("stand", "pilot.gegenleistung.stand", true, 30, null, "Einmal pro Saison", 0),
                new GegenleistungView(
                        "trikot", "pilot.gegenleistung.trikot", false, 200, "Mitglieder", "Während der Saison", 1));
        when(accessControl.kannOrgEditierenNachSlug(eq("fc-test"), any())).thenReturn(true);
        when(orgService.findeViewNachSlug("fc-test"))
                .thenReturn(Optional.of(ch.sponsorplatz.organisation.OrganisationView.von(org)));
        when(projektService.findeViewNachSlugOderWirf("sommerfest-2026"))
                .thenReturn(ProjektView.von(projekt));
        when(paketService.findeViewsNachProjekt(projekt.getId()))
                .thenReturn(List.of(SponsoringPaketView.von(paket, gegenleistungen)));
        when(paketService.katalog()).thenReturn(List.of());
        when(medienAssetService.findeBilderUndAnhaengeViews(EntityTyp.PROJEKT, projekt.getId()))
                .thenReturn(new MedienAssetService.BilderUndAnhaenge(List.of(), List.of()));

        mockMvc.perform(get("/organisationen/fc-test/projekte/sommerfest-2026"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Standaktion am Turnier oder Anlass")))
                .andExpect(content().string(containsString("Logo auf dem Trikot")))
                .andExpect(content().string(containsString("passiv")));
    }

    /** PCTRL-05: Speichern mit leerem Namen zeigt Formular erneut. */
    @Test
    @WithMockUser
    void speichernMitFehlerZeigtFormular() throws Exception {
        Organisation org = testOrg();
        when(accessControl.kannOrgEditierenNachSlug(eq("fc-test"), any())).thenReturn(true);
        when(orgService.findeViewNachSlug("fc-test")).thenReturn(Optional.of(ch.sponsorplatz.organisation.OrganisationView.von(org)));

        mockMvc.perform(post("/organisationen/fc-test/projekte/speichern")
                        .with(csrf())
                        .param("name", ""))
                .andExpect(status().isOk())
                .andExpect(view().name("projekt/projekt-form"));
    }

    /** PCTRL-06: POST .../speichern ohne Edit-Recht → 403. */
    @Test
    @WithMockUser
    void speichernOhneEditRechtIst403() throws Exception {
        when(accessControl.kannOrgEditierenNachSlug(eq("fc-test"), any())).thenReturn(false);

        mockMvc.perform(post("/organisationen/fc-test/projekte/speichern")
                        .with(csrf())
                        .param("name", "Sommerfest 2026"))
                .andExpect(status().isForbidden());
    }

    /** PCTRL-07: POST .../{projektSlug}/veroeffentlichen ohne Edit-Recht → 403. */
    @Test
    @WithMockUser
    void veroeffentlichenOhneEditRechtIst403() throws Exception {
        when(accessControl.kannOrgEditierenNachSlug(eq("fc-test"), any())).thenReturn(false);

        mockMvc.perform(post("/organisationen/fc-test/projekte/sommerfest-2026/veroeffentlichen")
                        .with(csrf()))
                .andExpect(status().isForbidden());
    }

    /** PCTRL-08: POST .../{projektSlug}/pakete/speichern ohne Edit-Recht → 403. */
    @Test
    @WithMockUser
    void paketSpeichernOhneEditRechtIst403() throws Exception {
        when(accessControl.kannOrgEditierenNachSlug(eq("fc-test"), any())).thenReturn(false);

        mockMvc.perform(post("/organisationen/fc-test/projekte/sommerfest-2026/pakete/speichern")
                        .with(csrf())
                        .param("name", "Gold")
                        .param("preisChf", "1000"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser
    void paketAendernOhneEditRechtIst403() throws Exception {
        when(accessControl.kannOrgEditierenNachSlug(eq("fc-test"), any())).thenReturn(false);

        mockMvc.perform(post("/organisationen/fc-test/projekte/sommerfest-2026/pakete/{paketId}/speichern",
                        UUID.randomUUID())
                        .with(csrf())
                        .param("name", "Gold"))
                .andExpect(status().isForbidden());
    }
}

