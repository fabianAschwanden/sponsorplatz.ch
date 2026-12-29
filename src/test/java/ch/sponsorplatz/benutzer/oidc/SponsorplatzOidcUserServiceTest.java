package ch.sponsorplatz.benutzer.oidc;

import ch.sponsorplatz.benutzer.AppUser;
import ch.sponsorplatz.benutzer.AppUserRepository;
import ch.sponsorplatz.benutzer.FederierteIdentitaet;
import ch.sponsorplatz.benutzer.FederierteIdentitaetRepository;
import ch.sponsorplatz.benutzer.IdentityProvider;
import ch.sponsorplatz.benutzer.PlatformRolle;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.OAuth2AccessToken.TokenType;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests für die drei Lookup-Stufen + Group-Mapping (Spec §6.1, §7.2).
 *
 * <p>Wir testen die {@code identifizierenOderAnlegen}-Methode direkt — der
 * {@code loadUser(OidcUserRequest)}-Override ruft sie via {@code super.loadUser}
 * + Adapter auf, hat aber Network-Calls drin (UserInfo-Endpoint), die im
 * Unit-Test schwer zu mocken wären. Der Integrations-Test
 * {@code OidcLoginFlowIT} (SSO-01/08/09) deckt den vollen Flow ab.
 */
@ExtendWith(MockitoExtension.class)
class SponsorplatzOidcUserServiceTest {

    @Mock private AppUserRepository appUserRepository;
    @Mock private FederierteIdentitaetRepository identitaetRepository;
    @Mock private EntityManager entityManager;

    private SponsorplatzOidcUserService service;

    @BeforeEach
    void setUp() {
        service = new SponsorplatzOidcUserService(
                appUserRepository,
                identitaetRepository,
                entityManager,
                Map.of(PlatformRolle.PLATFORM_ADMIN, "sponsorplatz-admins"),
                Set.of()); // leere Whitelist → alle Domains erlaubt (Backward-Compat)
    }

    @Test
    @DisplayName("SSO-02: Email-Match auf bestehenden AppUser → Verknüpfung erstellt")
    void emailMatchVerknuepftBestehenden() {
        AppUser bestehend = appUser("max@muster.example", "Max Muster");
        when(identitaetRepository.findByProviderAndSubject(IdentityProvider.ENTRA_ID, "subject-1"))
                .thenReturn(Optional.empty());
        when(appUserRepository.findByEmail("max@muster.example")).thenReturn(Optional.of(bestehend));
        when(appUserRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        AppUser ergebnis = service.identifizierenOderAnlegen(
                "subject-1", "max@muster.example", "Max Muster", List.of(),
                IdentityProvider.ENTRA_ID);

        assertThat(ergebnis).isEqualTo(bestehend);
        // Neue federierte_identitaet wurde gespeichert (Verknüpfung)
        ArgumentCaptor<FederierteIdentitaet> cap = ArgumentCaptor.forClass(FederierteIdentitaet.class);
        verify(identitaetRepository).save(cap.capture());
        assertThat(cap.getValue().getUser()).isEqualTo(bestehend);
        assertThat(cap.getValue().getSubject()).isEqualTo("subject-1");
        assertThat(cap.getValue().getProvider()).isEqualTo(IdentityProvider.ENTRA_ID);
    }

    @Test
    @DisplayName("SSO-03: Neuer User wird JIT erstellt mit emailVerifiziert=true, passwortHash leer")
    void neuerUserViaJit() {
        when(identitaetRepository.findByProviderAndSubject(IdentityProvider.ENTRA_ID, "subject-neu"))
                .thenReturn(Optional.empty());
        when(appUserRepository.findByEmail("neu@muster.example")).thenReturn(Optional.empty());
        when(appUserRepository.save(any())).thenAnswer(inv -> {
            AppUser u = inv.getArgument(0);
            u.setId(UUID.randomUUID());
            return u;
        });

        AppUser ergebnis = service.identifizierenOderAnlegen(
                "subject-neu", "neu@muster.example", "Neu User", List.of(),
                IdentityProvider.ENTRA_ID);

        assertThat(ergebnis.getEmail()).isEqualTo("neu@muster.example");
        assertThat(ergebnis.getAnzeigename()).isEqualTo("Neu User");
        assertThat(ergebnis.isEmailVerifiziert()).isTrue();
        assertThat(ergebnis.isAktiv()).isTrue();
        // passwortHash auf OIDC-Marker — verhindert Form-Login
        assertThat(ergebnis.getPasswortHash()).isEqualTo("OIDC-ONLY");
        verify(identitaetRepository).save(any());
    }

    @Test
    @DisplayName("SSO-04: Subsequent Login findet via (provider, subject), aktualisiert letzterLoginAm")
    void subsequentLoginAktualisiertTimestamp() {
        AppUser user = appUser("max@muster.example", "Max");
        FederierteIdentitaet identitaet = new FederierteIdentitaet();
        identitaet.setUser(user);
        identitaet.setProvider(IdentityProvider.ENTRA_ID);
        identitaet.setSubject("subject-1");
        when(identitaetRepository.findByProviderAndSubject(IdentityProvider.ENTRA_ID, "subject-1"))
                .thenReturn(Optional.of(identitaet));
        when(appUserRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        AppUser ergebnis = service.identifizierenOderAnlegen(
                "subject-1", "max@muster.example", "Max", List.of(),
                IdentityProvider.ENTRA_ID);

        assertThat(ergebnis).isEqualTo(user);
        assertThat(identitaet.getLetzterLoginAm()).isNotNull();
        // Email-Match-Pfad wird NICHT betreten
        verify(appUserRepository, never()).findByEmail(any());
    }

    @Test
    @DisplayName("SSO-36: Explizit unbestätigte User-Info-Adresse wird vor jeder Zuordnung abgelehnt")
    void loadUserLehntExplizitUnbestaetigteUserInfoAdresseAb() {
        String subject = "subject-unbestaetigt";
        String email = "neu@muster.example";
        service.setOauth2UserService(request -> new org.springframework.security.oauth2.core.user.DefaultOAuth2User(
                List.of(new SimpleGrantedAuthority("ROLE_USER")),
                Map.of("sub", subject, "email", email, "email_verified", "false"),
                "sub"));
        assertThatThrownBy(() -> service.loadUser(oidcUserRequest(subject, email, Boolean.TRUE)))
                .isInstanceOfSatisfying(OAuth2AuthenticationException.class, exception ->
                        assertThat(exception.getError().getErrorCode()).isEqualTo("access_denied"));

        verify(identitaetRepository, never()).findByProviderAndSubject(any(), any());
        verify(identitaetRepository, never()).save(any());
        verify(appUserRepository, never()).findByEmail(any());
        verify(appUserRepository, never()).save(any());
    }

    @Test
    @DisplayName("SSO-37: Gesperrte bekannte Verknüpfung verändert weder Anmeldung noch Kontodaten")
    void gesperrtesKontoMitBekannterVerknuepfungWirdOhneSeiteneffektAbgelehnt() {
        AppUser user = appUser("konto@muster.example", "Beispiel");
        user.setAktiv(false);
        user.setPlatformRolle(PlatformRolle.PLATFORM_SUPPORT);
        FederierteIdentitaet identitaet = identitaet(user, "subject-gesperrt");
        identitaet.setEmailAtProvider("alt@muster.example");
        identitaet.setLetzterLoginAm(Instant.parse("2026-12-01T10:00:00Z"));
        Instant letzterLoginVorher = identitaet.getLetzterLoginAm();
        when(identitaetRepository.findByProviderAndSubject(IdentityProvider.ENTRA_ID, "subject-gesperrt"))
                .thenReturn(Optional.of(identitaet));

        assertThatThrownBy(() -> service.identifizierenOderAnlegen(
                "subject-gesperrt", "neu@muster.example", "Beispiel",
                List.of("sponsorplatz-admins"), IdentityProvider.ENTRA_ID))
                .isInstanceOfSatisfying(OAuth2AuthenticationException.class, exception ->
                        assertThat(exception.getError().getErrorCode()).isEqualTo("access_denied"));

        assertThat(user.getPlatformRolle()).isEqualTo(PlatformRolle.PLATFORM_SUPPORT);
        assertThat(identitaet.getEmailAtProvider()).isEqualTo("alt@muster.example");
        assertThat(identitaet.getLetzterLoginAm()).isEqualTo(letzterLoginVorher);
        verify(identitaetRepository, never()).save(any());
        verify(appUserRepository, never()).save(any());
        verify(appUserRepository, never()).findByEmail(any());
    }

    @Test
    @DisplayName("SSO-37: Gesperrtes Konto beim Adressabgleich wird vor Verknüpfung abgelehnt")
    void gesperrtesKontoBeimEmailMatchWirdNichtVerknuepft() {
        AppUser user = appUser("konto@muster.example", "Beispiel");
        user.setAktiv(false);
        user.setPlatformRolle(PlatformRolle.PLATFORM_SUPPORT);
        when(identitaetRepository.findByProviderAndSubject(IdentityProvider.ENTRA_ID, "subject-email-match"))
                .thenReturn(Optional.empty());
        when(appUserRepository.findByEmail("konto@muster.example")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> service.identifizierenOderAnlegen(
                "subject-email-match", "konto@muster.example", "Beispiel",
                List.of("sponsorplatz-admins"), IdentityProvider.ENTRA_ID))
                .isInstanceOfSatisfying(OAuth2AuthenticationException.class, exception ->
                        assertThat(exception.getError().getErrorCode()).isEqualTo("access_denied"));

        assertThat(user.getPlatformRolle()).isEqualTo(PlatformRolle.PLATFORM_SUPPORT);
        verify(identitaetRepository, never()).save(any());
        verify(appUserRepository, never()).save(any());
    }

    @Test
    @DisplayName("SSO-38: Nicht bestätigte gespeicherte Adresse verhindert beide Zuordnungswege")
    void unbestaetigteGespeicherteAdresseWirdVorJederAenderungAbgelehnt() {
        AppUser bekannt = appUser("bekannt@muster.example", "Bekannt");
        bekannt.setEmailVerifiziert(false);
        bekannt.setPlatformRolle(PlatformRolle.PLATFORM_SUPPORT);
        FederierteIdentitaet verknuepfung = identitaet(bekannt, "subject-bekannt");
        verknuepfung.setEmailAtProvider("alt@muster.example");
        verknuepfung.setLetzterLoginAm(Instant.parse("2026-12-01T10:00:00Z"));
        Instant letzterLoginVorher = verknuepfung.getLetzterLoginAm();
        when(identitaetRepository.findByProviderAndSubject(IdentityProvider.ENTRA_ID, "subject-bekannt"))
                .thenReturn(Optional.of(verknuepfung));

        assertThatThrownBy(() -> service.identifizierenOderAnlegen(
                "subject-bekannt", "neu@muster.example", "Bekannt",
                List.of("sponsorplatz-admins"), IdentityProvider.ENTRA_ID))
                .isInstanceOfSatisfying(OAuth2AuthenticationException.class, exception ->
                        assertThat(exception.getError().getErrorCode()).isEqualTo("access_denied"));

        AppUser nurAdresse = appUser("adresse@muster.example", "Adresse");
        nurAdresse.setEmailVerifiziert(false);
        when(identitaetRepository.findByProviderAndSubject(IdentityProvider.ENTRA_ID, "subject-adresse"))
                .thenReturn(Optional.empty());
        when(appUserRepository.findByEmail("adresse@muster.example")).thenReturn(Optional.of(nurAdresse));

        assertThatThrownBy(() -> service.identifizierenOderAnlegen(
                "subject-adresse", "adresse@muster.example", "Adresse",
                List.of(), IdentityProvider.ENTRA_ID))
                .isInstanceOfSatisfying(OAuth2AuthenticationException.class, exception ->
                        assertThat(exception.getError().getErrorCode()).isEqualTo("access_denied"));

        assertThat(bekannt.getPlatformRolle()).isEqualTo(PlatformRolle.PLATFORM_SUPPORT);
        assertThat(verknuepfung.getEmailAtProvider()).isEqualTo("alt@muster.example");
        assertThat(verknuepfung.getLetzterLoginAm()).isEqualTo(letzterLoginVorher);
        verify(identitaetRepository, never()).save(any());
        verify(appUserRepository, never()).save(any());
    }

    @Test
    @DisplayName("SSO-25: Bekannte Verknüpfung gewinnt bei Provider-Adresse eines anderen Kontos")
    void bekannteVerknuepfungHatVorrangVorEmailTreffer() {
        AppUser verknuepft = appUser("verbunden@muster.example", "Verknüpft");
        FederierteIdentitaet identitaet = identitaet(verknuepft, "subject-1");
        when(identitaetRepository.findByProviderAndSubject(IdentityProvider.ENTRA_ID, "subject-1"))
                .thenReturn(Optional.of(identitaet));
        when(appUserRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        AppUser ergebnis = service.identifizierenOderAnlegen(
                "subject-1", "anderes-konto@example.ch", "Anbietername", List.of(),
                IdentityProvider.ENTRA_ID);

        assertThat(ergebnis).isSameAs(verknuepft);
        assertThat(ergebnis.getEmail()).isEqualTo("verbunden@muster.example");
        assertThat(identitaet.getEmailAtProvider()).isEqualTo("anderes-konto@example.ch");
        verify(appUserRepository, never()).findByEmail(any());
    }

    @Test
    @DisplayName("SSO-26: Stufe 2 normalisiert Gross-/Kleinschreibung und Rand-Leerzeichen")
    void emailMatchNormalisiertProviderAdresse() {
        AppUser bestehend = appUser("vorname.name@example.ch", "Beispiel");
        when(identitaetRepository.findByProviderAndSubject(IdentityProvider.ENTRA_ID, "subject-normalisiert"))
                .thenReturn(Optional.empty());
        when(appUserRepository.findByEmail("vorname.name@example.ch")).thenReturn(Optional.of(bestehend));
        when(appUserRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        AppUser ergebnis = service.identifizierenOderAnlegen(
                "subject-normalisiert", " Vorname.Name@Example.ch ", "Beispiel", List.of(),
                IdentityProvider.ENTRA_ID);

        assertThat(ergebnis).isSameAs(bestehend);
        verify(appUserRepository).findByEmail("vorname.name@example.ch");
    }

    @Test
    @DisplayName("SSO-27: JIT speichert Provider-Adresse normalisiert")
    void jitSpeichertNormalisierteEmail() {
        when(identitaetRepository.findByProviderAndSubject(IdentityProvider.ENTRA_ID, "subject-jit"))
                .thenReturn(Optional.empty());
        when(appUserRepository.findByEmail("vorname.name@example.ch")).thenReturn(Optional.empty());
        when(appUserRepository.save(any())).thenAnswer(inv -> {
            AppUser user = inv.getArgument(0);
            if (user.getId() == null) {
                user.setId(UUID.randomUUID());
            }
            return user;
        });

        AppUser ergebnis = service.identifizierenOderAnlegen(
                "subject-jit", " Vorname.Name@Example.ch ", "Beispiel", List.of(),
                IdentityProvider.ENTRA_ID);

        assertThat(ergebnis.getEmail()).isEqualTo("vorname.name@example.ch");
    }

    @Test
    @DisplayName("SSO-28: Bekannte Verknüpfung erlaubt fehlende Provider-Adresse ohne Domain-Liste")
    void bekannteVerknuepfungErlaubtFehlendeEmail() {
        AppUser verknuepft = appUser("verbunden@muster.example", "Verknüpft");
        FederierteIdentitaet identitaet = identitaet(verknuepft, "subject-ohne-email");
        identitaet.setEmailAtProvider("alt@example.ch");
        when(identitaetRepository.findByProviderAndSubject(IdentityProvider.ENTRA_ID, "subject-ohne-email"))
                .thenReturn(Optional.of(identitaet));
        when(appUserRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        AppUser ergebnis = service.identifizierenOderAnlegen(
                "subject-ohne-email", "  ", "Beispiel", List.of(), IdentityProvider.ENTRA_ID);

        assertThat(ergebnis).isSameAs(verknuepft);
        assertThat(identitaet.getEmailAtProvider()).isEqualTo("alt@example.ch");
        verify(appUserRepository, never()).findByEmail(any());
    }

    @Test
    @DisplayName("SSO-29: Unbekannte Verknüpfung ohne Provider-Adresse wird sauber abgelehnt")
    void unbekannteVerknuepfungOhneEmailWirdAbgelehnt() {
        when(identitaetRepository.findByProviderAndSubject(IdentityProvider.ENTRA_ID, "subject-ohne-email"))
                .thenReturn(Optional.empty());

        for (String email : new String[]{null, ""}) {
            assertThatThrownBy(() -> service.identifizierenOderAnlegen(
                    "subject-ohne-email", email, "Beispiel", List.of(), IdentityProvider.ENTRA_ID))
                    .isInstanceOf(OAuth2AuthenticationException.class)
                    .hasMessageContaining("OIDC-Login ohne E-Mail-Adresse");
        }
        verify(appUserRepository, never()).save(any());
        verify(identitaetRepository, never()).save(any());
    }

    @Test
    @DisplayName("SSO-30: Domain-Liste lehnt fehlende Adresse auch bei bekannter Verknüpfung ab")
    void domainListeLehntFehlendeEmailBeiBekannterVerknuepfungAb() {
        SponsorplatzOidcUserService whitelisted = new SponsorplatzOidcUserService(
                appUserRepository, identitaetRepository, entityManager,
                Map.of(), Set.of("muster.example"));

        assertThatThrownBy(() -> whitelisted.identifizierenOderAnlegen(
                "subject-ohne-email", null, "Beispiel", List.of(), IdentityProvider.ENTRA_ID))
                .isInstanceOf(OAuth2AuthenticationException.class);
        verify(identitaetRepository, never()).findByProviderAndSubject(any(), any());
    }

    @Test
    @DisplayName("SSO-31: loadUser setzt gespeicherte Adresse als Name und bewahrt ID-Token")
    void loadUserVerwendetGespeicherteAdresseAlsPrincipalName() throws Exception {
        AppUser verknuepft = appUser("gespeichert@muster.example", "Beispiel");
        verknuepft.setPlatformRolle(PlatformRolle.PLATFORM_ADMIN);
        AppUser anderesKonto = appUser("anderes-konto@example.ch", "Anderes Konto");
        FederierteIdentitaet identitaet = identitaet(verknuepft, "subject-load-user");
        when(identitaetRepository.findByProviderAndSubject(IdentityProvider.ENTRA_ID, "subject-load-user"))
                .thenReturn(Optional.of(identitaet));
        lenient().when(appUserRepository.findByEmail("anderes-konto@example.ch"))
                .thenReturn(Optional.of(anderesKonto));
        when(appUserRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        service.setOauth2UserService(request -> new org.springframework.security.oauth2.core.user.DefaultOAuth2User(
                List.of(new SimpleGrantedAuthority("ROLE_USER")),
                Map.of("sub", "subject-load-user",
                        "email", "anderes-konto@example.ch",
                        "name", "Providername",
                        "groups", List.of("sponsorplatz-admins")),
                "sub"));

        OidcUser providerUser = service.loadUser(oidcUserRequest(
                "subject-load-user", "anderes-konto@example.ch"));

        assertThat(providerUser).isInstanceOf(SponsorplatzOidcUser.class);
        assertThat(providerUser.getName()).isEqualTo("gespeichert@muster.example");
        assertThat(providerUser.getEmail()).isEqualTo("anderes-konto@example.ch");
        assertThat(providerUser.getIdToken().getTokenValue()).isEqualTo("test-id-token");
        assertThat(providerUser.getAuthorities())
                .extracting(GrantedAuthority::getAuthority)
                .containsExactlyInAnyOrder("ROLE_USER", "ROLE_PLATFORM_ADMIN");
        verify(appUserRepository, never()).findByEmail(any());

        byte[] serialisiert;
        try (ByteArrayOutputStream bytes = new ByteArrayOutputStream();
             ObjectOutputStream output = new ObjectOutputStream(bytes)) {
            output.writeObject(providerUser);
            serialisiert = bytes.toByteArray();
        }
        OidcUser kopie;
        try (ObjectInputStream input = new ObjectInputStream(new ByteArrayInputStream(serialisiert))) {
            kopie = (OidcUser) input.readObject();
        }
        assertThat(kopie).isEqualTo(providerUser);
        assertThat(kopie.hashCode()).isEqualTo(providerUser.hashCode());
        assertThat(new SponsorplatzOidcUser(providerUser.getAuthorities(), providerUser,
                "anderes@muster.example")).isNotEqualTo(providerUser);
    }

    @Test
    @DisplayName("SSO-06: groups-Claim mit konfigurierter Group → PLATFORM_ADMIN gesetzt")
    void groupMappingSetztPlatformAdmin() {
        AppUser user = appUser("admin@muster.example", "Admin");
        user.setPlatformRolle(null);
        FederierteIdentitaet identitaet = new FederierteIdentitaet();
        identitaet.setUser(user);
        identitaet.setProvider(IdentityProvider.ENTRA_ID);
        identitaet.setSubject("admin-sub");
        when(identitaetRepository.findByProviderAndSubject(IdentityProvider.ENTRA_ID, "admin-sub"))
                .thenReturn(Optional.of(identitaet));
        when(appUserRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        AppUser ergebnis = service.identifizierenOderAnlegen(
                "admin-sub", "admin@muster.example", "Admin",
                List.of("sponsorplatz-admins", "another-group"),
                IdentityProvider.ENTRA_ID);

        assertThat(ergebnis.getPlatformRolle()).isEqualTo(PlatformRolle.PLATFORM_ADMIN);
    }

    @Test
    @DisplayName("SSO-07: groups-Claim ohne konfigurierte Group → PLATFORM_ADMIN entzogen (Re-Sync)")
    void groupMappingEntziehtRolle() {
        AppUser user = appUser("admin@muster.example", "Admin");
        user.setPlatformRolle(PlatformRolle.PLATFORM_ADMIN); // war früher Admin
        FederierteIdentitaet identitaet = new FederierteIdentitaet();
        identitaet.setUser(user);
        identitaet.setProvider(IdentityProvider.ENTRA_ID);
        identitaet.setSubject("admin-sub");
        when(identitaetRepository.findByProviderAndSubject(IdentityProvider.ENTRA_ID, "admin-sub"))
                .thenReturn(Optional.of(identitaet));
        when(appUserRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        AppUser ergebnis = service.identifizierenOderAnlegen(
                "admin-sub", "admin@muster.example", "Admin",
                List.of("only-irrelevant-groups"),
                IdentityProvider.ENTRA_ID);

        assertThat(ergebnis.getPlatformRolle()).isNull();
    }

    // ── Domain-Whitelist (Slice A, Spec §6.2/§6.3) ───────────────────────

    @Test
    @DisplayName("SSO-20: Leere Whitelist → JIT für jede Domain erlaubt (Backward-Compat)")
    void leereWhitelistErlaubtAlles() {
        // Default-setUp() liefert leere Whitelist — Verhalten identisch zu SSO-03
        when(identitaetRepository.findByProviderAndSubject(IdentityProvider.ENTRA_ID, "subject-new"))
                .thenReturn(Optional.empty());
        when(appUserRepository.findByEmail("any@beliebig.com")).thenReturn(Optional.empty());
        when(appUserRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        AppUser ergebnis = service.identifizierenOderAnlegen(
                "subject-new", "any@beliebig.com", "Any User", List.of(),
                IdentityProvider.ENTRA_ID);

        assertThat(ergebnis.getEmail()).isEqualTo("any@beliebig.com");
    }

    @Test
    @DisplayName("SSO-21: Whitelist gesetzt + Email in Whitelist → JIT erlaubt")
    void whitelistMitMatchErlaubtJit() {
        SponsorplatzOidcUserService whitelisted = new SponsorplatzOidcUserService(
                appUserRepository, identitaetRepository, entityManager,
                Map.of(), Set.of("muster.example", "sponsorplatz.ch"));
        when(identitaetRepository.findByProviderAndSubject(IdentityProvider.ENTRA_ID, "subject-1"))
                .thenReturn(Optional.empty());
        when(appUserRepository.findByEmail("neu@muster.example")).thenReturn(Optional.empty());
        when(appUserRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        AppUser ergebnis = whitelisted.identifizierenOderAnlegen(
                "subject-1", "neu@muster.example", "Neu Muster", List.of(),
                IdentityProvider.ENTRA_ID);

        assertThat(ergebnis.getEmail()).isEqualTo("neu@muster.example");
    }

    @Test
    @DisplayName("SSO-22: Whitelist gesetzt + Email NICHT in Whitelist → OAuth2AuthenticationException, kein DB-Side-Effect")
    void whitelistOhneMatchWirftException() {
        SponsorplatzOidcUserService whitelisted = new SponsorplatzOidcUserService(
                appUserRepository, identitaetRepository, entityManager,
                Map.of(), Set.of("muster.example"));

        assertThatThrownBy(() -> whitelisted.identifizierenOderAnlegen(
                "subject-evil", "attacker@evil.ch", "Eve", List.of(),
                IdentityProvider.ENTRA_ID))
                .isInstanceOf(OAuth2AuthenticationException.class)
                .hasMessageContaining("OIDC-E-Mail-Domain ist für diese Plattform nicht freigeschaltet.")
                .hasMessageNotContaining("evil.ch");
        verify(appUserRepository, never()).save(any());
        verify(identitaetRepository, never()).save(any());
    }

    @Test
    @DisplayName("SSO-23: Whitelist greift auch bei Email-Match auf bestehenden AppUser (Account-Takeover-Schutz)")
    void whitelistGiltAuchBeiEmailMatch() {
        SponsorplatzOidcUserService whitelisted = new SponsorplatzOidcUserService(
                appUserRepository, identitaetRepository, entityManager,
                Map.of(), Set.of("muster.example"));

        assertThatThrownBy(() -> whitelisted.identifizierenOderAnlegen(
                "subject-evil", "victim@beliebig.com", "Victim", List.of(),
                IdentityProvider.ENTRA_ID))
                .isInstanceOf(OAuth2AuthenticationException.class);
        // Whitelist greift VOR allen Lookups — also weder findBy noch save
        verify(identitaetRepository, never()).findByProviderAndSubject(any(), any());
        verify(appUserRepository, never()).findByEmail(any());
    }

    @Test
    @DisplayName("SSO-24: Whitelist-Check ist case-insensitive (RFC 5321 — Domain-Teil)")
    void whitelistIstCaseInsensitive() {
        SponsorplatzOidcUserService whitelisted = new SponsorplatzOidcUserService(
                appUserRepository, identitaetRepository, entityManager,
                Map.of(), Set.of("muster.example"));
        when(identitaetRepository.findByProviderAndSubject(IdentityProvider.ENTRA_ID, "subject-x"))
                .thenReturn(Optional.empty());
        when(appUserRepository.findByEmail("anna@muster.example")).thenReturn(Optional.empty());
        when(appUserRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        AppUser ergebnis = whitelisted.identifizierenOderAnlegen(
                "subject-x", "Anna@MUSTER.EXAMPLE", "Anna", List.of(),
                IdentityProvider.ENTRA_ID);

        assertThat(ergebnis.getEmail()).isEqualTo("anna@muster.example");
    }

    private FederierteIdentitaet identitaet(AppUser user, String subject) {
        FederierteIdentitaet identitaet = new FederierteIdentitaet();
        identitaet.setUser(user);
        identitaet.setProvider(IdentityProvider.ENTRA_ID);
        identitaet.setSubject(subject);
        return identitaet;
    }

    private OidcUserRequest oidcUserRequest(String subject, String email) {
        return oidcUserRequest(subject, email, null);
    }

    private OidcUserRequest oidcUserRequest(String subject, String email, Object emailVerified) {
        Instant jetzt = Instant.now();
        ClientRegistration registration = ClientRegistration.withRegistrationId("entra")
                .clientId("test-client")
                .clientSecret("test-secret")
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .redirectUri("http://localhost/login/oauth2/code/entra")
                .scope("openid", "profile", "email")
                .authorizationUri("http://localhost/authorize")
                .tokenUri("http://localhost/token")
                .userInfoUri("http://localhost/userinfo")
                .userNameAttributeName("sub")
                .clientName("Test-Anbieter")
                .build();
        Map<String, Object> claims = new HashMap<>(Map.of(
                "iss", "http://localhost", "sub", subject,
                "aud", List.of("test-client"), "iat", jetzt.getEpochSecond(),
                "exp", jetzt.plusSeconds(300).getEpochSecond(),
                "email", email, "name", "Providername"));
        if (emailVerified != null) {
            claims.put("email_verified", emailVerified);
        }
        OidcIdToken idToken = new OidcIdToken("test-id-token", jetzt, jetzt.plusSeconds(300), claims);
        OAuth2AccessToken accessToken = new OAuth2AccessToken(TokenType.BEARER, "test-access-token",
                jetzt, jetzt.plusSeconds(300), Set.of("openid", "profile", "email"));
        return new OidcUserRequest(registration, accessToken, idToken);
    }

    private AppUser appUser(String email, String anzeigename) {
        AppUser u = new AppUser();
        u.setId(UUID.randomUUID());
        u.setEmail(email);
        u.setAnzeigename(anzeigename);
        u.setPasswortHash("$2a$test");
        u.setEmailVerifiziert(true);
        return u;
    }
}
