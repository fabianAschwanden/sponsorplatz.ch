package ch.sponsorplatz.anfrage;
import ch.sponsorplatz.shared.mail.MailVersand;
import ch.sponsorplatz.shared.mail.MailNachricht;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class BenachrichtigungsServiceTest {

    private MailVersand mailService;
    private BenachrichtigungsService service;

    @BeforeEach
    void setUp() {
        mailService = mock(MailVersand.class);
        service = new BenachrichtigungsService(mailService, "https://sponsorplatz.example");
    }

    /** BEN-01: Neue Anfrage sendet E-Mail an Kontakt-E-Mail der Anfrage. */
    @Test
    void neueAnfrageSendetMail() {
        SponsoringAnfrage anfrage = new SponsoringAnfrage();
        anfrage.setKontaktEmail("verein@example.com");
        anfrage.setKontaktName("Max Muster");
        anfrage.setNachricht("Interesse am Gold-Paket");

        service.benachrichtigeUeberNeueAnfrage(anfrage, "verein@example.com");

        verify(mailService).sende(eq("verein@example.com"), any(MailNachricht.class));
    }

    /** BEN-02: Ohne Empfänger-E-Mail wird keine Mail gesendet. */
    @Test
    void ohneEmpfaengerKeineMail() {
        SponsoringAnfrage anfrage = new SponsoringAnfrage();
        anfrage.setNachricht("Interesse");

        service.benachrichtigeUeberNeueAnfrage(anfrage, null);

        verify(mailService, never()).sende(any(), any());
    }

    /** BEN-03: Anfrage angenommen sendet E-Mail an Anfragenden. */
    @Test
    void anfrageAngenommenSendetMail() {
        SponsoringAnfrage anfrage = new SponsoringAnfrage();
        anfrage.setId(java.util.UUID.randomUUID());
        anfrage.setKontaktEmail("sponsor@example.com");
        anfrage.setStatus(AnfrageStatus.ANGENOMMEN);
        anfrage.setAntwort("Vertraulicher Antworttext");

        service.benachrichtigeUeberAntwort(anfrage, "sponsor@example.com");

        ArgumentCaptor<MailNachricht> inhalt = ArgumentCaptor.forClass(MailNachricht.class);
        verify(mailService).sende(eq("sponsor@example.com"), inhalt.capture());
        assertThat(inhalt.getValue().textArgumente()).contains("ANGENOMMEN");
        assertThat(inhalt.getValue().aktion()).get().extracting(MailNachricht.Aktion::url)
                .isEqualTo("https://sponsorplatz.example/anfragen");
        assertThat(inhalt.getValue().textArgumente()).doesNotContain("Vertraulicher Antworttext");
    }
}
