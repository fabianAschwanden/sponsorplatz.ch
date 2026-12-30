package ch.sponsorplatz.projekt;

import ch.sponsorplatz.anfrage.VertragService;
import ch.sponsorplatz.anfrage.VertragView;
import ch.sponsorplatz.anfrage.VertragsStatus;
import ch.sponsorplatz.benutzer.AppUserService;
import ch.sponsorplatz.organisation.AccessControl;
import ch.sponsorplatz.organisation.OrganisationService;
import ch.sponsorplatz.shared.pdf.PdfGeneratorService;
import ch.sponsorplatz.shared.storage.StorageService;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.context.annotation.Bean;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:medien-auslieferung;DB_CLOSE_DELAY=-1;MODE=PostgreSQL")
@ActiveProfiles({"dev", "funktionen-an"})
class MedienVertragAuslieferungRandomPortTest {

    private static final String SLUG = "beispielverein";

    @Autowired
    private TestRestTemplate rest;

    @MockitoBean
    private MedienAssetService medienAssetService;
    @MockitoBean
    private StorageService storageService;
    @MockitoBean
    private ProjektService projektService;
    @MockitoBean
    private EventService eventService;
    @MockitoBean
    private OrganisationService organisationService;
    @MockitoBean
    private AccessControl accessControl;
    @MockitoBean
    private AppUserService appUserService;
    @MockitoBean
    private VertragService vertragService;
    @MockitoBean
    private PdfGeneratorService pdfGeneratorService;

    @Test
    void medienAntwortenKodierenUnicodeDateinamenUndSichernSvg() {
        for (String contentType : new String[] {"image/svg+xml", "application/pdf"}) {
            for (String basis : new String[] {"euro€", "emoji😀", "zerlegt-e\u0308", "zitat\""}) {
                String dateiendung = "image/svg+xml".equals(contentType) ? ".svg" : ".pdf";
                String dateiname = basis + dateiendung;
                UUID id = UUID.randomUUID();
                when(medienAssetService.findeAuslieferungsSnapshot(id))
                        .thenReturn(new MedienAssetService.AuslieferungsSnapshot(
                                "user/" + id + "/datei", contentType, dateiname,
                                EntityTyp.USER, UUID.randomUUID()));
                when(storageService.ladeAlsResource("user/" + id + "/datei"))
                        .thenReturn(new ByteArrayResource(new byte[] {1, 2, 3}));

                ResponseEntity<byte[]> response = rest.getForEntity("/medien/{id}", byte[].class, id);

                assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
                assertThat(response.getBody()).containsExactly(1, 2, 3);
                String dispositionHeader = response.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION);
                assertThat(dispositionHeader).isNotNull();
                ContentDisposition disposition = ContentDisposition.parse(dispositionHeader);
                assertThat(disposition.getType()).isEqualTo("attachment");
                assertThat(disposition.getFilename()).isEqualTo(dateiname);
                if ("image/svg+xml".equals(contentType)) {
                    assertThat(response.getHeaders().getFirst("Content-Security-Policy"))
                            .isEqualTo("default-src 'none'; style-src 'unsafe-inline'; sandbox");
                }
            }
        }
    }

    @Test
    void vertragsantwortKodiertUnicodeDateinamen() {
        UUID id = UUID.randomUUID();
        String dateiname = "Vertrag €😀 zerlegt-e\u0308 \"Beilage.pdf";
        when(accessControl.kannOrgEditierenNachSlug(eq(SLUG), any())).thenReturn(true);
        when(vertragService.findeViewNachId(id)).thenReturn(vertragMitDokument(id, dateiname));
        when(vertragService.findeDokumentSnapshot(id)).thenReturn(
                new VertragService.DokumentSnapshot("vertraege/" + id + "/dokument.pdf",
                        "application/pdf", dateiname));
        when(storageService.ladeAlsResource("vertraege/" + id + "/dokument.pdf"))
                .thenReturn(new ByteArrayResource(new byte[] {4, 5, 6}));

        ResponseEntity<byte[]> response = rest.getForEntity(
                "/organisationen/{slug}/vertraege/{id}/pdf", byte[].class, SLUG, id);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).containsExactly(4, 5, 6);
        String dispositionHeader = response.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION);
        assertThat(dispositionHeader).isNotNull();
        ContentDisposition disposition = ContentDisposition.parse(dispositionHeader);
        assertThat(disposition.getType()).isEqualTo("attachment");
        assertThat(disposition.getFilename()).isEqualTo(dateiname);
    }

    private static VertragView vertragMitDokument(UUID id, String dateiname) {
        return new VertragView(
                id, UUID.randomUUID(), VertragsStatus.ENTWURF,
                "Beispielverein", SLUG, "Beispielkontakt", "kontakt@example.test", "Beispielbetrieb",
                "Beispielpaket", "Beschreibung", BigDecimal.valueOf(5000),
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31),
                "Logo", "CHF 5'000.00", Instant.now(), "admin@example.test", null, null,
                true, dateiname, 3L, Instant.now(), "admin@example.test");
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class TestSecurityConfiguration {
        @Bean
        @Order(0)
        SecurityFilterChain endpointTestSecurity(HttpSecurity http) throws Exception {
            return http.securityMatcher("/medien/**", "/organisationen/*/vertraege/**")
                    .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
                    .csrf(csrf -> csrf.disable())
                    .build();
        }
    }
}
