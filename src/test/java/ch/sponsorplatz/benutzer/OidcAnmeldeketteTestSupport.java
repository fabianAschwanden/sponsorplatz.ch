package ch.sponsorplatz.benutzer;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import ch.sponsorplatz.shared.config.LoginBruteForceSchutz;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
abstract class OidcAnmeldeketteTestSupport {

    private static final String CLIENT_ID = "test-client";
    private static final LokalerOidcAnbieter ANBIETER = new LokalerOidcAnbieter();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AppUserRepository benutzer;

    @Autowired
    private FederierteIdentitaetRepository identitaeten;

    @Autowired
    private PasswordEncoder passwortEncoder;

    @Autowired
    private AppUserService appUserService;

    @Autowired
    private TotpService totpService;

    @Autowired
    private LoginBruteForceSchutz bruteForceSchutz;

    @Autowired
    private SessionRegistry sessionRegistry;

    private final List<AppUser> angelegteKonten = new ArrayList<>();
    private final List<MockHttpSession> sitzungen = new ArrayList<>();

    @DynamicPropertySource
    static void oidcAnbieterProperties(DynamicPropertyRegistry eigenschaften) {
        String issuer = ANBIETER.starten();
        String registration = "spring.security.oauth2.client.registration.entra.";
        String provider = "spring.security.oauth2.client.provider.entra.";
        eigenschaften.add(registration + "client-id", () -> CLIENT_ID);
        eigenschaften.add(registration + "client-secret", () -> "test-secret");
        eigenschaften.add(registration + "client-name", () -> "Test-Anbieter");
        eigenschaften.add(registration + "scope", () -> "openid,email");
        eigenschaften.add(registration + "authorization-grant-type", () -> "authorization_code");
        eigenschaften.add(registration + "redirect-uri",
                () -> "{baseUrl}/login/oauth2/code/{registrationId}");
        eigenschaften.add(provider + "issuer-uri", () -> issuer);
    }

    @AfterAll
    static void beendeLokalenOidcAnbieter() {
        ANBIETER.beenden();
    }

    @AfterEach
    void raeumeTestdatenAuf() {
        for (MockHttpSession sitzung : sitzungen) {
            if (!sitzung.isInvalid()) {
                sitzung.invalidate();
            }
        }
        for (AppUser konto : angelegteKonten) {
            sessionRegistry.getAllPrincipals().stream()
                    .filter(principal -> principal instanceof OidcUser oidcUser
                            && oidcUser.getName().equals(konto.getEmail())
                            || principal instanceof UserDetails details
                            && details.getUsername().equals(konto.getEmail()))
                    .toList()
                    .forEach(principal -> sessionRegistry.getAllSessions(principal, false)
                            .forEach(information ->
                                    sessionRegistry.removeSessionInformation(information.getSessionId())));
            identitaeten.deleteAll(identitaeten.findByUserId(konto.getId()));
            identitaeten.flush();
            benutzer.delete(konto);
        }
        benutzer.flush();
        sitzungen.clear();
        angelegteKonten.clear();
    }

    @Test
    @DisplayName("SSO-35: Anbieteradresse geändert, anders geschrieben oder fremd bleibt dem Konto zugeordnet")
    void geaenderteSchreibweiseUndFremdeAdresseVerlangenDenZweitenFaktor() throws Exception {
        for (String variante : List.of("geaendert", "gross-klein", "fremdes-konto")) {
            AppUser konto = neuesKonto(true, PlatformRolle.PLATFORM_ADMIN);
            AppUser fremdesKonto = neuesKonto(false, PlatformRolle.PLATFORM_SUPPORT);
            String subject = UUID.randomUUID().toString();

            MockHttpSession ersteSitzung = neueSitzung();
            MvcResult ersteAnmeldung = oidcAnmeldung(ersteSitzung, subject, konto.getEmail());
            assertThat(ersteAnmeldung.getResponse().getRedirectedUrl())
                    .as("erste Verknüpfung (%s)", variante)
                    .isEqualTo("/login/2fa");

            String providerAdresse = switch (variante) {
                case "geaendert" -> "neu-" + subject + "@example.ch";
                case "gross-klein" -> konto.getEmail().toUpperCase(java.util.Locale.ROOT);
                default -> fremdesKonto.getEmail();
            };
            MockHttpSession sitzung = neueSitzung();
            MvcResult antwort = oidcAnmeldung(sitzung, subject, providerAdresse);
            assertThat(antwort.getResponse().getRedirectedUrl())
                    .as("zweiter Faktor (%s)", variante)
                    .isEqualTo("/login/2fa");
            assertThat(sitzung.getAttribute(
                    HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY)).isNull();

            mockMvc.perform(get("/dashboard").secure(true).session(sitzung))
                    .andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrlPattern("**/login"));

            String code = totpService.generateCodeFor(
                    konto.getTotpSecret(), Instant.now().getEpochSecond());
            mockMvc.perform(post("/login/2fa")
                            .secure(true)
                            .session(sitzung)
                            .param("code", code)
                            .with(csrf()))
                    .andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrl("/dashboard"));

            Authentication angemeldet = sicherheitskontext(sitzung).getAuthentication();
            assertThat(angemeldet.getName()).isEqualTo(konto.getEmail());
            assertThat(angemeldet.getAuthorities())
                    .extracting("authority")
                    .contains("ROLE_PLATFORM_ADMIN")
                    .doesNotContain("ROLE_PLATFORM_SUPPORT");
            assertThat(benutzer.findById(konto.getId()).orElseThrow().getEmail())
                    .isEqualTo(konto.getEmail());

            FederierteIdentitaet verknuepfung = identitaeten
                    .findByProviderAndSubject(IdentityProvider.ENTRA_ID, subject)
                    .orElseThrow();
            assertThat(verknuepfung.getUser().getId()).isEqualTo(konto.getId());
            assertThat(verknuepfung.getEmailAtProvider()).isEqualTo(providerAdresse);
        }
    }

    @Test
    @DisplayName("SSO-35: Erstverknüpfung gleicht die gespeicherte Adresse ohne Beachtung der Schreibweise ab")
    void ersteAnmeldungMitAbweichenderSchreibweiseVerknuepftDasBestehendeKonto() throws Exception {
        String lokaleAdresse = "vorname.name-" + UUID.randomUUID() + "@example.ch";
        AppUser konto = neuesKonto(lokaleAdresse, false, PlatformRolle.PLATFORM_ADMIN);
        long kontenVorher = benutzer.count();
        String subject = UUID.randomUUID().toString();
        MockHttpSession sitzung = neueSitzung();

        MvcResult antwort = oidcAnmeldung(
                sitzung, subject, lokaleAdresse.toUpperCase(java.util.Locale.ROOT));

        assertThat(antwort.getResponse().getRedirectedUrl()).isEqualTo("/dashboard");
        assertThat(benutzer.count()).isEqualTo(kontenVorher);
        assertThat(sicherheitskontext(sitzung).getAuthentication().getName()).isEqualTo(lokaleAdresse);
        assertThat(identitaeten.findByProviderAndSubject(IdentityProvider.ENTRA_ID, subject))
                .get()
                .extracting(identitaet -> identitaet.getUser().getId())
                .isEqualTo(konto.getId());
    }

    @Test
    @DisplayName("SSO-35: Neue Kontoadresse wird normalisiert gespeichert")
    void jitAnmeldungSpeichertNormalisierteAdresse() throws Exception {
        String subject = UUID.randomUUID().toString();
        String providerAdresse = "Neu-" + subject + "@Example.CH";
        String gespeicherteAdresse = providerAdresse.toLowerCase(java.util.Locale.ROOT);
        MockHttpSession sitzung = neueSitzung();

        MvcResult antwort = oidcAnmeldung(sitzung, subject, providerAdresse);

        assertThat(antwort.getResponse().getRedirectedUrl()).isEqualTo("/dashboard");
        AppUser konto = benutzer.findByEmail(gespeicherteAdresse)
                .orElseThrow(() -> new AssertionError("JIT-Konto wurde nicht gespeichert."));
        angelegteKonten.add(konto);
        assertThat(sicherheitskontext(sitzung).getAuthentication().getName())
                .isEqualTo(gespeicherteAdresse);
        assertThat(identitaeten.findByProviderAndSubject(IdentityProvider.ENTRA_ID, subject))
                .get()
                .extracting(identitaet -> identitaet.getUser().getId())
                .isEqualTo(konto.getId());
    }

    @Test
    @DisplayName("SSO-35: Fehlende Anbieteradresse ist nur für eine bekannte Verknüpfung zulässig")
    void fehlendeAdresseErlaubtBekannteVerknuepfungUndLehntUnbekannteAb() throws Exception {
        AppUser konto = neuesKonto(false, PlatformRolle.PLATFORM_ADMIN);
        String bekannterSubject = UUID.randomUUID().toString();
        MvcResult ersteAnmeldung = oidcAnmeldung(neueSitzung(), bekannterSubject, konto.getEmail());
        assertThat(ersteAnmeldung.getResponse().getRedirectedUrl()).isEqualTo("/dashboard");
        long kontenVorher = benutzer.count();

        MockHttpSession bekannteSitzung = neueSitzung();
        MvcResult bekannteAntwort = oidcAnmeldung(bekannteSitzung, bekannterSubject, null);
        assertThat(bekannteAntwort.getResponse().getRedirectedUrl()).isEqualTo("/dashboard");
        assertThat(sicherheitskontext(bekannteSitzung).getAuthentication().getName())
                .isEqualTo(konto.getEmail());

        MockHttpSession unbekannteSitzung = neueSitzung();
        MvcResult unbekannteAntwort = oidcAnmeldung(
                unbekannteSitzung, UUID.randomUUID().toString(), null);
        assertThat(unbekannteAntwort.getResponse().getRedirectedUrl()).isEqualTo("/login?error");
        assertThat(unbekannteSitzung.getAttribute(
                HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY)).isNull();
        assertThat(benutzer.count()).isEqualTo(kontenVorher);
    }

    @Test
    @DisplayName("SSO-36: Nicht bestätigte ID-Token-Adresse verhindert jede Kontozuordnung")
    void unbestaetigteIdTokenAdresseLehntUnbekannteUndBestehendeKontozuordnungAb() throws Exception {
        String unbekannteAdresse = "unbekannt-" + UUID.randomUUID() + "@example.ch";
        long kontenVorher = benutzer.count();
        long verknuepfungenVorher = identitaeten.count();
        MockHttpSession unbekannteSitzung = neueSitzung();
        abgelehnteAnmeldung(unbekannteSitzung,
                UUID.randomUUID().toString(), unbekannteAdresse, Boolean.FALSE, null);
        assertThat(benutzer.count()).isEqualTo(kontenVorher);
        assertThat(identitaeten.count()).isEqualTo(verknuepfungenVorher);
        assertThat(benutzer.findByEmail(unbekannteAdresse)).isEmpty();

        AppUser konto = neuesKonto(false, PlatformRolle.PLATFORM_SUPPORT);
        String neuerSubject = UUID.randomUUID().toString();
        kontenVorher = benutzer.count();
        verknuepfungenVorher = identitaeten.count();
        abgelehnteAnmeldung(neueSitzung(), neuerSubject, konto.getEmail(), Boolean.FALSE, null);
        assertThat(benutzer.count()).isEqualTo(kontenVorher);
        assertThat(identitaeten.count()).isEqualTo(verknuepfungenVorher);
        assertThat(identitaeten.findByProviderAndSubject(IdentityProvider.ENTRA_ID, neuerSubject)).isEmpty();

        String bekannterSubject = UUID.randomUUID().toString();
        MvcResult ersteAnmeldung = oidcAnmeldung(neueSitzung(), bekannterSubject, konto.getEmail());
        assertThat(ersteAnmeldung.getResponse().getRedirectedUrl()).isEqualTo("/dashboard");
        FederierteIdentitaet verknuepfung = identitaeten
                .findByProviderAndSubject(IdentityProvider.ENTRA_ID, bekannterSubject)
                .orElseThrow();
        Instant letzterLoginVorher = verknuepfung.getLetzterLoginAm();
        String emailAnbieterVorher = verknuepfung.getEmailAtProvider();
        String andereAdresse = "geaendert-" + UUID.randomUUID() + "@example.ch";
        kontenVorher = benutzer.count();
        verknuepfungenVorher = identitaeten.count();

        abgelehnteAnmeldung(neueSitzung(), bekannterSubject, andereAdresse, "false", null);

        assertThat(benutzer.count()).isEqualTo(kontenVorher);
        assertThat(identitaeten.count()).isEqualTo(verknuepfungenVorher);
        FederierteIdentitaet unveraendert = identitaeten
                .findByProviderAndSubject(IdentityProvider.ENTRA_ID, bekannterSubject)
                .orElseThrow();
        assertThat(unveraendert.getLetzterLoginAm()).isEqualTo(letzterLoginVorher);
        assertThat(unveraendert.getEmailAtProvider()).isEqualTo(emailAnbieterVorher);
    }

    @Test
    @DisplayName("SSO-36: Nicht bestätigte User-Info-Adresse verhindert jede Kontozuordnung")
    void unbestaetigteUserInfoAdresseLehntUnbekannteUndBestehendeKontozuordnungAb() throws Exception {
        String unbekannteAdresse = "unbekannt-" + UUID.randomUUID() + "@example.ch";
        long kontenVorher = benutzer.count();
        long verknuepfungenVorher = identitaeten.count();
        abgelehnteAnmeldung(neueSitzung(), UUID.randomUUID().toString(),
                unbekannteAdresse, Boolean.TRUE, Boolean.FALSE);
        assertThat(benutzer.count()).isEqualTo(kontenVorher);
        assertThat(identitaeten.count()).isEqualTo(verknuepfungenVorher);
        assertThat(benutzer.findByEmail(unbekannteAdresse)).isEmpty();

        AppUser konto = neuesKonto(false, PlatformRolle.PLATFORM_SUPPORT);
        String neuerSubject = UUID.randomUUID().toString();
        kontenVorher = benutzer.count();
        verknuepfungenVorher = identitaeten.count();
        abgelehnteAnmeldung(neueSitzung(), neuerSubject,
                konto.getEmail(), Boolean.TRUE, "false");
        assertThat(benutzer.count()).isEqualTo(kontenVorher);
        assertThat(identitaeten.count()).isEqualTo(verknuepfungenVorher);
        assertThat(identitaeten.findByProviderAndSubject(IdentityProvider.ENTRA_ID, neuerSubject)).isEmpty();

        String bekannterSubject = UUID.randomUUID().toString();
        MvcResult ersteAnmeldung = oidcAnmeldung(neueSitzung(), bekannterSubject, konto.getEmail());
        assertThat(ersteAnmeldung.getResponse().getRedirectedUrl()).isEqualTo("/dashboard");
        FederierteIdentitaet verknuepfung = identitaeten
                .findByProviderAndSubject(IdentityProvider.ENTRA_ID, bekannterSubject)
                .orElseThrow();
        Instant letzterLoginVorher = verknuepfung.getLetzterLoginAm();
        String emailAnbieterVorher = verknuepfung.getEmailAtProvider();
        String andereAdresse = "geaendert-" + UUID.randomUUID() + "@example.ch";
        kontenVorher = benutzer.count();
        verknuepfungenVorher = identitaeten.count();

        abgelehnteAnmeldung(neueSitzung(), bekannterSubject,
                andereAdresse, Boolean.TRUE, Boolean.FALSE);

        assertThat(benutzer.count()).isEqualTo(kontenVorher);
        assertThat(identitaeten.count()).isEqualTo(verknuepfungenVorher);
        FederierteIdentitaet unveraendert = identitaeten
                .findByProviderAndSubject(IdentityProvider.ENTRA_ID, bekannterSubject)
                .orElseThrow();
        assertThat(unveraendert.getLetzterLoginAm()).isEqualTo(letzterLoginVorher);
        assertThat(unveraendert.getEmailAtProvider()).isEqualTo(emailAnbieterVorher);
    }

    @Test
    @DisplayName("SSO-36: Fehlende email_verified-Angabe in beiden Quellen bleibt zulässig")
    void fehlendeEmailVerifiziertAngabenBleibenZulaessig() throws Exception {
        String subject = UUID.randomUUID().toString();
        String email = "ohne-angabe-" + subject + "@example.ch";
        MvcResult antwort = oidcAnmeldung(neueSitzung(), subject, email, null, null);

        assertThat(antwort.getResponse().getRedirectedUrl()).isEqualTo("/dashboard");
        AppUser konto = benutzer.findByEmail(email)
                .orElseThrow(() -> new AssertionError("JIT-Konto wurde nicht gespeichert."));
        angelegteKonten.add(konto);
        assertThat(konto.isEmailVerifiziert()).isTrue();
        assertThat(identitaeten.findByProviderAndSubject(IdentityProvider.ENTRA_ID, subject))
                .get()
                .extracting(identitaet -> identitaet.getUser().getId())
                .isEqualTo(konto.getId());
    }

    @Test
    @DisplayName("SSO-37: Gesperrtes Konto wird auch mit zweitem Faktor abgelehnt und nach Entsperrung zugelassen")
    void gesperrtesKontoVerhindertAnmeldungOhneUndMitZweitemFaktor() throws Exception {
        AppUser nurPerAdresse = neuesKonto(false, PlatformRolle.PLATFORM_SUPPORT);
        nurPerAdresse.setAktiv(false);
        benutzer.saveAndFlush(nurPerAdresse);
        long kontenVorher = benutzer.count();
        long verknuepfungenVorher = identitaeten.count();
        String unbekannterSubject = UUID.randomUUID().toString();
        abgelehnteAnmeldung(neueSitzung(), unbekannterSubject,
                nurPerAdresse.getEmail(), Boolean.TRUE, null);
        assertThat(benutzer.count()).isEqualTo(kontenVorher);
        assertThat(identitaeten.count()).isEqualTo(verknuepfungenVorher);
        assertThat(identitaeten.findByProviderAndSubject(
                IdentityProvider.ENTRA_ID, unbekannterSubject)).isEmpty();

        for (boolean mitZweitemFaktor : List.of(false, true)) {
            AppUser konto = neuesKonto(mitZweitemFaktor, PlatformRolle.PLATFORM_ADMIN);
            String subject = UUID.randomUUID().toString();

            MockHttpSession ersteSitzung = neueSitzung();
            MvcResult ersteAnmeldung = oidcAnmeldung(ersteSitzung, subject, konto.getEmail());
            assertThat(ersteAnmeldung.getResponse().getRedirectedUrl())
                    .isEqualTo(mitZweitemFaktor ? "/login/2fa" : "/dashboard");
            FederierteIdentitaet verknuepfungVorher = identitaeten
                    .findByProviderAndSubject(IdentityProvider.ENTRA_ID, subject)
                    .orElseThrow();
            Instant letzterLoginVorher = verknuepfungVorher.getLetzterLoginAm();
            String emailAnbieterVorher = verknuepfungVorher.getEmailAtProvider();
            konto.setAktiv(false);
            benutzer.saveAndFlush(konto);

            MockHttpSession gesperrteSitzung = mitZweitemFaktor ? ersteSitzung : neueSitzung();
            if (mitZweitemFaktor) {
                assertThat(gesperrteSitzung.getAttribute(
                        TwoFaAuthenticationSuccessHandler.SESSION_PENDING_AUTH)).isNotNull();
                abgelehnteAnmeldungMitZwischenstand(
                        gesperrteSitzung, subject, konto.getEmail(), Boolean.TRUE, null);
            } else {
                abgelehnteAnmeldung(gesperrteSitzung, subject, konto.getEmail(), Boolean.TRUE, null);
            }
            FederierteIdentitaet unveraendert = identitaeten
                    .findByProviderAndSubject(IdentityProvider.ENTRA_ID, subject)
                    .orElseThrow();
            assertThat(unveraendert.getLetzterLoginAm()).isEqualTo(letzterLoginVorher);
            assertThat(unveraendert.getEmailAtProvider()).isEqualTo(emailAnbieterVorher);

            konto.setAktiv(true);
            benutzer.saveAndFlush(konto);
            MockHttpSession entsperrteSitzung = neueSitzung();
            MvcResult erneuteAnmeldung = oidcAnmeldung(entsperrteSitzung, subject, konto.getEmail());
            if (mitZweitemFaktor) {
                assertThat(erneuteAnmeldung.getResponse().getRedirectedUrl()).isEqualTo("/login/2fa");
                String code = totpService.generateCodeFor(
                        konto.getTotpSecret(), Instant.now().getEpochSecond());
                mockMvc.perform(post("/login/2fa")
                                .secure(true)
                                .session(entsperrteSitzung)
                                .param("code", code)
                                .with(csrf()))
                        .andExpect(status().is3xxRedirection())
                        .andExpect(redirectedUrl("/dashboard"));
            } else {
                assertThat(erneuteAnmeldung.getResponse().getRedirectedUrl()).isEqualTo("/dashboard");
            }
            assertThat(identitaeten.findByProviderAndSubject(IdentityProvider.ENTRA_ID, subject))
                    .get()
                    .extracting(identitaet -> identitaet.getUser().getId())
                    .isEqualTo(konto.getId());
        }
    }

    @Test
    @DisplayName("SSO-38: Konto mit unbestätigter gespeicherter Adresse wird vor jeder Zuordnung abgelehnt")
    void unbestaetigteGespeicherteAdresseWirdErstNachBestaetigungZugelassen() throws Exception {
        AppUser konto = neuesKonto(false, PlatformRolle.PLATFORM_SUPPORT);
        konto.setEmailVerifiziert(false);
        String verifikationsToken = UUID.randomUUID().toString();
        konto.setVerifikationsToken(verifikationsToken);
        konto.setTokenGueltigBis(Instant.now().plusSeconds(3600));
        benutzer.saveAndFlush(konto);
        long kontenVorher = benutzer.count();
        long verknuepfungenVorher = identitaeten.count();

        String bekannterSubject = UUID.randomUUID().toString();
        abgelehnteAnmeldung(neueSitzung(), bekannterSubject, konto.getEmail(), Boolean.TRUE, null);
        assertThat(benutzer.count()).isEqualTo(kontenVorher);
        assertThat(identitaeten.count()).isEqualTo(verknuepfungenVorher);
        assertThat(identitaeten.findByProviderAndSubject(
                IdentityProvider.ENTRA_ID, bekannterSubject)).isEmpty();

        FederierteIdentitaet verknuepfung = new FederierteIdentitaet();
        verknuepfung.setUser(konto);
        verknuepfung.setProvider(IdentityProvider.ENTRA_ID);
        verknuepfung.setSubject("subject-" + UUID.randomUUID());
        verknuepfung.setEmailAtProvider("bisher@example.ch");
        verknuepfung.setLetzterLoginAm(Instant.parse("2026-12-01T10:00:00Z"));
        identitaeten.saveAndFlush(verknuepfung);
        String verknuepfterSubject = verknuepfung.getSubject();
        Instant letzterLoginVorher = verknuepfung.getLetzterLoginAm();
        String emailAnbieterVorher = verknuepfung.getEmailAtProvider();
        kontenVorher = benutzer.count();
        verknuepfungenVorher = identitaeten.count();

        abgelehnteAnmeldung(neueSitzung(), verknuepfterSubject,
                "geaendert@example.ch", Boolean.TRUE, null);

        assertThat(benutzer.count()).isEqualTo(kontenVorher);
        assertThat(identitaeten.count()).isEqualTo(verknuepfungenVorher);
        assertThat(konto.getPlatformRolle()).isEqualTo(PlatformRolle.PLATFORM_SUPPORT);
        assertThat(verknuepfung.getLetzterLoginAm()).isEqualTo(letzterLoginVorher);
        assertThat(verknuepfung.getEmailAtProvider()).isEqualTo(emailAnbieterVorher);

        mockMvc.perform(get("/verifizieren").secure(true).param("token", verifikationsToken))
                .andExpect(status().isOk());
        assertThat(benutzer.findById(konto.getId()).orElseThrow().isEmailVerifiziert()).isTrue();

        MockHttpSession bestaetigteSitzung = neueSitzung();
        MvcResult bestaetigteAnmeldung = oidcAnmeldung(
                bestaetigteSitzung, verknuepfterSubject, konto.getEmail());
        assertThat(bestaetigteAnmeldung.getResponse().getRedirectedUrl()).isEqualTo("/dashboard");
        assertThat(sicherheitskontext(bestaetigteSitzung).getAuthentication().getName())
                .isEqualTo(konto.getEmail());
    }

    @Test
    @DisplayName("SSO-39: Zweitfaktor-Sperre gilt über Sitzungen und Anmeldearten")
    void zweitfaktorSperreGiltUeberSitzungenUndAnmeldearten() throws Exception {
        AppUser konto = neuesKonto(true, PlatformRolle.PLATFORM_ADMIN);
        konto.setPasswortHash(passwortEncoder.encode("Test-Passwort-2026!"));
        benutzer.saveAndFlush(konto);
        String subject = UUID.randomUUID().toString();
        String falscherCode = falscherCode(konto);

        for (int versuch = 1; versuch <= 2; versuch++) {
            MockHttpSession sitzung = neueSitzung();
            assertThat(oidcAnmeldung(sitzung, subject, konto.getEmail())
                    .getResponse().getRedirectedUrl()).isEqualTo("/login/2fa");
            mockMvc.perform(post("/login/2fa").secure(true).session(sitzung)
                            .param("code", falscherCode).with(csrf()))
                    .andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrl("/login/2fa?error"));
        }
        assertThat(bruteForceSchutz.verbleibendeZweiterFaktorVersuche(konto.getEmail())).isEqualTo(3);

        MockHttpSession passwortSitzung = neueSitzung();
        mockMvc.perform(post("/login").secure(true).session(passwortSitzung)
                        .param("username", konto.getEmail())
                        .param("password", "Test-Passwort-2026!").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login/2fa"));
        assertThat(bruteForceSchutz.verbleibendeZweiterFaktorVersuche(konto.getEmail())).isEqualTo(3);

        String richtigerCode = totpService.generateCodeFor(
                konto.getTotpSecret(), Instant.now().getEpochSecond());
        mockMvc.perform(post("/login/2fa").secure(true).session(passwortSitzung)
                        .param("code", richtigerCode).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/dashboard"));
        assertThat(bruteForceSchutz.verbleibendeZweiterFaktorVersuche(konto.getEmail())).isEqualTo(5);

        for (int versuch = 1; versuch <= 5; versuch++) {
            MockHttpSession sitzung = neueSitzung();
            assertThat(oidcAnmeldung(sitzung, subject, konto.getEmail())
                    .getResponse().getRedirectedUrl()).isEqualTo("/login/2fa");
            MvcResult antwort = mockMvc.perform(post("/login/2fa").secure(true).session(sitzung)
                            .param("code", falscherCode).with(csrf()))
                    .andExpect(status().is3xxRedirection())
                    .andReturn();
            if (versuch < 5) {
                assertThat(antwort.getResponse().getRedirectedUrl()).isEqualTo("/login/2fa?error");
            } else {
                assertThat(antwort.getResponse().getRedirectedUrl()).isEqualTo("/login?error=2fa_locked");
                assertThat(sitzung.isInvalid()).isTrue();
            }
        }
        assertThat(bruteForceSchutz.istZweiterFaktorGesperrt(konto.getEmail())).isGreaterThan(0);

        MockHttpSession korrekteAnmeldung = neueSitzung();
        assertThat(oidcAnmeldung(korrekteAnmeldung, subject, konto.getEmail())
                .getResponse().getRedirectedUrl()).isEqualTo("/login/2fa");
        mockMvc.perform(post("/login/2fa").secure(true).session(korrekteAnmeldung)
                        .param("code", richtigerCode).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?error=2fa_locked"));

        AppUser anderesKonto = neuesKonto(true, PlatformRolle.PLATFORM_SUPPORT);
        MockHttpSession andereSitzung = neueSitzung();
        assertThat(oidcAnmeldung(andereSitzung, UUID.randomUUID().toString(), anderesKonto.getEmail())
                .getResponse().getRedirectedUrl()).isEqualTo("/login/2fa");
        String codeDesAnderenKontos = totpService.generateCodeFor(
                anderesKonto.getTotpSecret(), Instant.now().getEpochSecond());
        mockMvc.perform(post("/login/2fa").secure(true).session(andereSitzung)
                        .param("code", codeDesAnderenKontos).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/dashboard"));
    }

    @Test
    @DisplayName("SSO-41: Admin-Sperre beendet Sitzungen aus der Firmenanmeldung")
    void adminSperreBeendetFirmensitzungenUndVerwirftAngefangeneAnmeldung() throws Exception {
        AppUser angemeldetesKonto = neuesKonto(false, PlatformRolle.PLATFORM_SUPPORT);
        MockHttpSession angemeldeteSitzung = neueSitzung();
        assertThat(oidcAnmeldung(angemeldeteSitzung, UUID.randomUUID().toString(),
                angemeldetesKonto.getEmail()).getResponse().getRedirectedUrl()).isEqualTo("/dashboard");
        String angemeldeteSitzungsId = angemeldeteSitzung.getId();

        AppUser zweiterFaktorKonto = neuesKonto(true, PlatformRolle.PLATFORM_SUPPORT);
        MockHttpSession angefangeneSitzung = neueSitzung();
        assertThat(oidcAnmeldung(angefangeneSitzung, UUID.randomUUID().toString(),
                zweiterFaktorKonto.getEmail()).getResponse().getRedirectedUrl()).isEqualTo("/login/2fa");

        AppUser anderesKonto = neuesKonto(false, PlatformRolle.PLATFORM_SUPPORT);
        MockHttpSession andereSitzung = neueSitzung();
        assertThat(oidcAnmeldung(andereSitzung, UUID.randomUUID().toString(),
                anderesKonto.getEmail()).getResponse().getRedirectedUrl()).isEqualTo("/dashboard");
        String andereSitzungsId = andereSitzung.getId();

        appUserService.setzeAktiv(angemeldetesKonto.getId(), false);
        appUserService.setzeAktiv(zweiterFaktorKonto.getId(), false);

        assertThat(sessionRegistry.getSessionInformation(angemeldeteSitzungsId).isExpired()).isTrue();
        assertThat(sessionRegistry.getSessionInformation(andereSitzungsId).isExpired()).isFalse();
        mockMvc.perform(get("/dashboard").secure(true).session(angemeldeteSitzung));
        assertThat(angemeldeteSitzung.isInvalid()).isTrue();
        mockMvc.perform(get("/login/2fa").secure(true).session(angefangeneSitzung))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?error"));
        assertThat(angefangeneSitzung.isInvalid()).isTrue();
        assertThat(andereSitzung.isInvalid()).isFalse();
        assertThat(sessionRegistry.getSessionInformation(andereSitzungsId).isExpired()).isFalse();
    }

    @Test
    @DisplayName("SSO-35: Abmeldung übergibt das ID-Token an den OIDC-Anbieter")
    void abmeldungVerwendetWeiterhinDasIdTokenDesAnbieters() throws Exception {
        AppUser konto = neuesKonto(false, PlatformRolle.PLATFORM_ADMIN);
        MockHttpSession sitzung = neueSitzung();
        MvcResult anmeldungsAntwort = oidcAnmeldung(
                sitzung, UUID.randomUUID().toString(), konto.getEmail());
        assertThat(anmeldungsAntwort.getResponse().getRedirectedUrl()).isEqualTo("/dashboard");

        OidcUser principal = (OidcUser) sicherheitskontext(sitzung).getAuthentication().getPrincipal();
        String idToken = principal.getIdToken().getTokenValue();
        assertThat(idToken).isNotBlank();

        MvcResult abmeldung = mockMvc.perform(post("/logout")
                        .secure(true)
                        .session(sitzung)
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andReturn();

        String weiterleitung = abmeldung.getResponse().getRedirectedUrl();
        assertThat(weiterleitung).startsWith(ANBIETER.issuer() + "/end-session?");
        var parameter = org.springframework.web.util.UriComponentsBuilder
                .fromUriString(weiterleitung).build(true).getQueryParams();
        assertThat(parameter.getFirst("id_token_hint")).isEqualTo(idToken);
        assertThat(parameter.getFirst("post_logout_redirect_uri")).isEqualTo("http://localhost/");
        assertThat(sitzung.isInvalid()).isTrue();
    }

    private AppUser neuesKonto(boolean mitZweitemFaktor, PlatformRolle rolle) {
        return neuesKonto("oidc-" + UUID.randomUUID() + "@example.ch", mitZweitemFaktor, rolle);
    }

    private AppUser neuesKonto(String email, boolean mitZweitemFaktor, PlatformRolle rolle) {
        AppUser konto = new AppUser();
        konto.setEmail(email);
        konto.setAnzeigename("Beispielkonto");
        konto.setPasswortHash("test-passwort-hash");
        konto.setEmailVerifiziert(true);
        konto.setPlatformRolle(rolle);
        if (mitZweitemFaktor) {
            konto.setTotpSecret(totpService.generateSecret());
            konto.setTotpAktiviertAm(Instant.now());
            konto.setTotpBackupCodesHashed("[]");
        }
        AppUser gespeichert = benutzer.saveAndFlush(konto);
        angelegteKonten.add(gespeichert);
        return gespeichert;
    }

    private MockHttpSession neueSitzung() {
        MockHttpSession sitzung = new MockHttpSession();
        sitzungen.add(sitzung);
        return sitzung;
    }

    private MvcResult oidcAnmeldung(MockHttpSession sitzung, String subject, String email)
            throws Exception {
        return oidcAnmeldung(sitzung, subject, email, Boolean.TRUE, null);
    }

    private MvcResult oidcAnmeldung(MockHttpSession sitzung, String subject, String email,
                                    Object idTokenEmailVerified, Object userInfoEmailVerified)
            throws Exception {
        MvcResult start = mockMvc.perform(get("/oauth2/authorization/entra")
                        .secure(true)
                        .session(sitzung))
                .andExpect(status().is3xxRedirection())
                .andReturn();

        String weiterleitung = start.getResponse().getRedirectedUrl();
        var parameter = org.springframework.web.util.UriComponentsBuilder
                .fromUriString(weiterleitung).build(true).getQueryParams();
        String state = dekodiere(parameter.getFirst("state"));
        String nonce = dekodiere(parameter.getFirst("nonce"));
        ANBIETER.setzeTokenDaten(subject, email, nonce,
                idTokenEmailVerified, userInfoEmailVerified);

        return mockMvc.perform(get("/login/oauth2/code/entra")
                        .secure(true)
                        .session(sitzung)
                        .param("code", "test-code")
                        .param("state", state))
                .andReturn();
    }

    private void abgelehnteAnmeldung(MockHttpSession sitzung, String subject, String email,
                                     Object idTokenEmailVerified, Object userInfoEmailVerified)
            throws Exception {
        MvcResult antwort = oidcAnmeldung(
                sitzung, subject, email, idTokenEmailVerified, userInfoEmailVerified);
        assertThat(antwort.getResponse().getRedirectedUrl()).isEqualTo("/login?error");
        assertThat(sitzung.getAttribute(
                HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY)).isNull();
        assertThat(sitzung.getAttribute(TwoFaAuthenticationSuccessHandler.SESSION_PENDING_AUTH)).isNull();
        mockMvc.perform(get("/dashboard").secure(true).session(sitzung))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
        mockMvc.perform(get("/login/2fa").secure(true).session(sitzung))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
        mockMvc.perform(post("/login/2fa").secure(true)
                        .session(sitzung).param("code", "000000").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    private void abgelehnteAnmeldungMitZwischenstand(
            MockHttpSession sitzung, String subject, String email,
            Object idTokenEmailVerified, Object userInfoEmailVerified) throws Exception {
        MvcResult antwort = oidcAnmeldung(
                sitzung, subject, email, idTokenEmailVerified, userInfoEmailVerified);
        assertThat(antwort.getResponse().getRedirectedUrl()).isEqualTo("/login?error");
        assertThat(sitzung.getAttribute(TwoFaAuthenticationSuccessHandler.SESSION_PENDING_AUTH)).isNull();
        mockMvc.perform(get("/login/2fa").secure(true).session(sitzung))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
        mockMvc.perform(post("/login/2fa").secure(true)
                        .session(sitzung).param("code", "000000").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    private String dekodiere(String wert) {
        return URLDecoder.decode(wert, StandardCharsets.UTF_8);
    }

    private String falscherCode(AppUser konto) {
        for (int code = 0; code < 1_000_000; code++) {
            String kandidat = "%06d".formatted(code);
            if (!totpService.verifyCode(konto.getTotpSecret(), kandidat)) {
                return kandidat;
            }
        }
        throw new AssertionError("Es konnte kein ungültiger Prüfcode ermittelt werden.");
    }

    private SecurityContext sicherheitskontext(MockHttpSession sitzung) {
        Object wert = sitzung.getAttribute(
                HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
        assertThat(wert).isInstanceOf(SecurityContext.class);
        return (SecurityContext) wert;
    }

    private static final class LokalerOidcAnbieter {

        private HttpServer server;
        private RSAKey signaturschluessel;
        private volatile TokenDaten tokenDaten;

        synchronized String starten() {
            if (server != null) {
                return issuer();
            }
            try {
                signaturschluessel = new RSAKeyGenerator(2048)
                        .keyID("test-key")
                        .generate();
                server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
                server.createContext("/.well-known/openid-configuration", this::openIdKonfiguration);
                server.createContext("/jwks", this::schluesselAntwort);
                server.createContext("/token", this::tokenAntwort);
                server.createContext("/userinfo", this::userInfoAntwort);
                server.start();
                return issuer();
            } catch (IOException | JOSEException exception) {
                throw new IllegalStateException("Lokaler OIDC-Testanbieter konnte nicht starten.", exception);
            }
        }

        synchronized void beenden() {
            if (server != null) {
                server.stop(0);
                server = null;
                signaturschluessel = null;
                tokenDaten = null;
            }
        }

        synchronized String issuer() {
            if (server == null) {
                throw new IllegalStateException("Lokaler OIDC-Testanbieter ist nicht gestartet.");
            }
            return "http://127.0.0.1:" + server.getAddress().getPort();
        }

        void setzeTokenDaten(String subject, String email, String nonce,
                             Object idTokenEmailVerified, Object userInfoEmailVerified) {
            tokenDaten = new TokenDaten(
                    subject, email, nonce, idTokenEmailVerified, userInfoEmailVerified);
        }

        private void openIdKonfiguration(HttpExchange anfrage) throws IOException {
            String basis = issuer();
            String dokument = """
                    {"issuer":"%s","authorization_endpoint":"%s/authorize",
                    "token_endpoint":"%s/token","userinfo_endpoint":"%s/userinfo",
                    "jwks_uri":"%s/jwks","end_session_endpoint":"%s/end-session",
                    "response_types_supported":["code"],"subject_types_supported":["public"],
                    "id_token_signing_alg_values_supported":["RS256"],
                    "grant_types_supported":["authorization_code"],
                    "token_endpoint_auth_methods_supported":["client_secret_basic"]}
                    """.formatted(basis, basis, basis, basis, basis, basis);
            antwort(anfrage, 200, dokument);
        }

        private void schluesselAntwort(HttpExchange anfrage) throws IOException {
            antwort(anfrage, 200, new JWKSet(signaturschluessel.toPublicJWK()).toString());
        }

        private void tokenAntwort(HttpExchange anfrage) throws IOException {
            TokenDaten daten = tokenDaten;
            if (daten == null) {
                antwort(anfrage, 500, "{}");
                return;
            }
            try {
                Instant jetzt = Instant.now();
                JWTClaimsSet.Builder claims = new JWTClaimsSet.Builder()
                        .issuer(issuer())
                        .subject(daten.subject())
                        .audience(CLIENT_ID)
                        .issueTime(Date.from(jetzt))
                        .expirationTime(Date.from(jetzt.plusSeconds(300)))
                        .claim("nonce", daten.nonce());
                if (daten.email() != null) {
                    claims.claim("email", daten.email());
                }
                if (daten.idTokenEmailVerified() != null) {
                    claims.claim("email_verified", daten.idTokenEmailVerified());
                }
                SignedJWT idToken = new SignedJWT(
                        new JWSHeader.Builder(JWSAlgorithm.RS256)
                                .keyID(signaturschluessel.getKeyID())
                                .build(),
                        claims.build());
                idToken.sign(new RSASSASigner(signaturschluessel));
                antwort(anfrage, 200, """
                        {"access_token":"test-access-token","token_type":"Bearer",
                        "expires_in":300,"id_token":"%s"}
                        """.formatted(idToken.serialize()));
            } catch (JOSEException exception) {
                antwort(anfrage, 500, "{}");
            }
        }

        private void userInfoAntwort(HttpExchange anfrage) throws IOException {
            TokenDaten daten = tokenDaten;
            if (daten == null) {
                antwort(anfrage, 500, "{}");
                return;
            }
            String emailClaim = daten.email() == null ? "" : ",\"email\":\"" + daten.email() + "\"";
            String emailVerifiedClaim = switch (daten.userInfoEmailVerified()) {
                case Boolean bestaetigt -> ",\"email_verified\":" + bestaetigt;
                case String bestaetigt -> ",\"email_verified\":\"" + bestaetigt + "\"";
                case null -> "";
                default -> throw new IllegalStateException("Ungültiger Testwert für email_verified.");
            };
            antwort(anfrage, 200, "{\"sub\":\"" + daten.subject() + "\""
                    + emailClaim + emailVerifiedClaim + "}");
        }

        private void antwort(HttpExchange anfrage, int status, String inhalt) throws IOException {
            byte[] daten = inhalt.getBytes(StandardCharsets.UTF_8);
            anfrage.getResponseHeaders().set("Content-Type", "application/json");
            anfrage.sendResponseHeaders(status, daten.length);
            try (var ausgabe = anfrage.getResponseBody()) {
                ausgabe.write(daten);
            }
        }
    }

    private record TokenDaten(String subject, String email, String nonce,
                              Object idTokenEmailVerified, Object userInfoEmailVerified) {
    }
}
