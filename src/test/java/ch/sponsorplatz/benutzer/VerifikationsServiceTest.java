package ch.sponsorplatz.benutzer;
import ch.sponsorplatz.shared.config.LoginBruteForceSchutz;
import ch.sponsorplatz.shared.mail.MailVersand;
import ch.sponsorplatz.shared.mail.MailNachricht;

import org.springframework.context.ApplicationEventPublisher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class VerifikationsServiceTest {

    private static final Instant JETZT = Instant.parse("2026-12-30T12:00:00Z");
    private AppUserRepository repository;
    private MailVersand mailService;
    private LoginBruteForceSchutz bruteForceSchutz;
    private ApplicationEventPublisher eventPublisher;
    private VerifikationsService service;

    @BeforeEach
    void setUp() {
        repository = mock(AppUserRepository.class);
        mailService = mock(MailVersand.class);
        bruteForceSchutz = new LoginBruteForceSchutz();
        eventPublisher = mock(ApplicationEventPublisher.class);
        service = new VerifikationsService(repository, mailService, bruteForceSchutz, eventPublisher,
                Clock.fixed(JETZT, ZoneOffset.UTC), "http://localhost:8080");
    }

    /** EV-01: sendeVerifikationsMail setzt Token + Ablaufdatum auf User. */
    @Test
    void sendeVerifikationsMailSetztToken() {
        AppUser user = new AppUser();
        user.setEmail("test@example.com");
        user.setAnzeigename("Test");
        when(repository.save(any(AppUser.class))).thenAnswer(inv -> inv.getArgument(0));

        service.sendeVerifikationsMail(user);

        assertThat(user.getVerifikationsToken()).isNotNull();
        assertThat(user.getVerifikationsToken()).hasSize(64);
        assertThat(user.getTokenGueltigBis()).isEqualTo(JETZT.plus(24, ChronoUnit.HOURS));
        verify(mailService).sende(eq("test@example.com"), any(MailNachricht.class));
    }

    @Test
    void bestaetigungsMailMaskiertDenAnzeigenamenUndVerwendetDuForm() {
        AppUser user = new AppUser();
        user.setEmail("test@example.com");
        user.setAnzeigename("<&>");
        when(repository.save(any(AppUser.class))).thenAnswer(inv -> inv.getArgument(0));

        service.sendeVerifikationsMail(user);

        org.mockito.ArgumentCaptor<MailNachricht> inhalt = org.mockito.ArgumentCaptor.forClass(MailNachricht.class);
        verify(mailService).sende(eq("test@example.com"), inhalt.capture());
        assertThat(inhalt.getValue().textArgumente()).contains("<&>");
        assertThat(inhalt.getValue().aktion()).get().extracting(MailNachricht.Aktion::url)
                .asString().contains("/verifizieren?token=");
    }

    @Test
    void fordertLinkFuerNormalisierteEmailAnUndErsetztDenAltenToken() {
        AppUser user = konto();
        user.setVerifikationsToken("alter-token");
        user.setTokenGueltigBis(JETZT.minus(1, ChronoUnit.HOURS));
        when(repository.findeNachEmailMitSperre("test@example.com")).thenReturn(Optional.of(user));
        when(repository.save(user)).thenReturn(user);

        service.fordereVerifikationslinkErneutAn(" Test@Example.com ");

        assertThat(user.getVerifikationsToken()).isNotEqualTo("alter-token").hasSize(64);
        assertThat(user.getTokenGueltigBis()).isEqualTo(JETZT.plus(24, ChronoUnit.HOURS));
        verify(repository).save(user);
        verify(eventPublisher).publishEvent(any(VerifikationsMailEvent.class));
        verify(mailService, never()).sende(any(), any());
    }

    @Test
    void ignoriertUnbekannteBestaetigteUndDeaktivierteKonten() {
        AppUser bestaetigt = konto();
        bestaetigt.setEmailVerifiziert(true);
        AppUser deaktiviert = konto();
        deaktiviert.setEmail("deaktiviert@example.com");
        deaktiviert.setAktiv(false);
        when(repository.findeNachEmailMitSperre("unbekannt@example.com")).thenReturn(Optional.empty());
        when(repository.findeNachEmailMitSperre("bestaetigt@example.com")).thenReturn(Optional.of(bestaetigt));
        when(repository.findeNachEmailMitSperre("deaktiviert@example.com")).thenReturn(Optional.of(deaktiviert));

        service.fordereVerifikationslinkErneutAn("unbekannt@example.com");
        service.fordereVerifikationslinkErneutAn("bestaetigt@example.com");
        service.fordereVerifikationslinkErneutAn("deaktiviert@example.com");

        verify(repository, never()).save(any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void zweiterLinkInnertFuenfMinutenAendertDenBisherigenNicht() {
        AppUser user = konto();
        user.setVerifikationsToken("bisherig");
        user.setTokenGueltigBis(JETZT.plus(24, ChronoUnit.HOURS).minus(4, ChronoUnit.MINUTES));
        when(repository.findeNachEmailMitSperre("test@example.com")).thenReturn(Optional.of(user));

        service.fordereVerifikationslinkErneutAn("test@example.com");

        assertThat(user.getVerifikationsToken()).isEqualTo("bisherig");
        verify(repository, never()).save(any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void nachFuenfMinutenKannEinNeuerLinkAngefordertWerden() {
        AppUser user = konto();
        user.setVerifikationsToken("bisherig");
        user.setTokenGueltigBis(JETZT.plus(24, ChronoUnit.HOURS).minus(5, ChronoUnit.MINUTES));
        when(repository.findeNachEmailMitSperre("test@example.com")).thenReturn(Optional.of(user));
        when(repository.save(user)).thenReturn(user);

        service.fordereVerifikationslinkErneutAn("test@example.com");

        assertThat(user.getVerifikationsToken()).isNotEqualTo("bisherig");
        verify(eventPublisher).publishEvent(any(VerifikationsMailEvent.class));
    }

    /** EV-02: verifiziere mit gültigem Token → emailVerifiziert = true, Token gelöscht. */
    @Test
    void verifiziereMitGueltigemToken() {
        AppUser user = new AppUser();
        user.setEmail("test@example.com");
        user.setVerifikationsToken("gueltig-token");
        user.setTokenGueltigBis(JETZT.plus(1, ChronoUnit.HOURS));
        user.setEmailVerifiziert(false);
        when(repository.findByVerifikationsToken("gueltig-token")).thenReturn(Optional.of(user));
        when(repository.save(any(AppUser.class))).thenAnswer(inv -> inv.getArgument(0));

        service.verifiziere("gueltig-token");

        assertThat(user.isEmailVerifiziert()).isTrue();
        assertThat(user.getVerifikationsToken()).isNull();
        assertThat(user.getTokenGueltigBis()).isNull();
    }

    /** EV-05: Fehlversuche vor der Bestätigung sperren das Konto danach nicht mehr. */
    @Test
    void verifiziereHebtSperreAuf() {
        AppUser user = new AppUser();
        user.setEmail("test@example.com");
        user.setVerifikationsToken("gueltig-token");
        user.setTokenGueltigBis(JETZT.plus(1, ChronoUnit.HOURS));
        when(repository.findByVerifikationsToken("gueltig-token")).thenReturn(Optional.of(user));
        while (bruteForceSchutz.istGesperrt("test@example.com") == 0) {
            bruteForceSchutz.fehlversuchRegistrieren("test@example.com");
        }

        service.verifiziere("gueltig-token");

        assertThat(bruteForceSchutz.istGesperrt("test@example.com")).isZero();
    }

    /** EV-03: verifiziere mit abgelaufenem Token → IllegalStateException. */
    @Test
    void verifiziereAbgelaufenWirft() {
        AppUser user = new AppUser();
        user.setVerifikationsToken("abgelaufen");
        user.setTokenGueltigBis(JETZT.minus(1, ChronoUnit.HOURS));
        when(repository.findByVerifikationsToken("abgelaufen")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> service.verifiziere("abgelaufen"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("abgelaufen");
    }

    /** EV-04: verifiziere mit unbekanntem Token → IllegalArgumentException. */
    @Test
    void verifiziereUnbekanntWirft() {
        when(repository.findByVerifikationsToken("unbekannt")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.verifiziere("unbekannt"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("ungültig");
    }

    private static AppUser konto() {
        AppUser user = new AppUser();
        user.setId(UUID.randomUUID());
        user.setEmail("test@example.com");
        user.setAnzeigename("Beispiel");
        user.setPasswortHash("nicht-leer");
        user.setAktiv(true);
        return user;
    }
}
