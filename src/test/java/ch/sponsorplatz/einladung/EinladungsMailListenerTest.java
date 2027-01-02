package ch.sponsorplatz.einladung;
import ch.sponsorplatz.shared.mail.MailVersand;
import ch.sponsorplatz.shared.mail.MailNachricht;

import ch.sponsorplatz.organisation.Rolle;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailSendException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

/**
 * Tests für den {@code @TransactionalEventListener(AFTER_COMMIT)}-basierten
 * Mail-Versand. H4-Fix: Mail wird erst nach erfolgreichem DB-Commit versendet,
 * eine Mail-Failure korrumpiert nicht den DB-State.
 */
@ExtendWith(MockitoExtension.class)
class EinladungsMailListenerTest {

    @Mock
    private MailVersand mailService;

    private EinladungsMailListener listener;

    @BeforeEach
    void setUp() {
        listener = new EinladungsMailListener(mailService, "http://localhost:8090");
    }

    /** EINL-12a: Listener sendet Mail beim Event. */
    @Test
    void eventLoestMailAus() {
        EinladungErstelltEvent event = neuerEvent();

        listener.aufEinladungErstellt(event);

        verify(mailService).sende(eq("neu@example.ch"), any(MailNachricht.class));
    }

    @Test
    void einladungMaskiertNamenUndOrganisationsnamenImHtml() {
        listener.aufEinladungErstellt(new EinladungErstelltEvent(
                java.util.UUID.randomUUID(),
                "fc-token-1234567890abcdef1234567890abcdef1234567890abcdef1234567890",
                "neu@example.ch",
                "<Organisation & Partner>",
                "<Admin>",
                Rolle.ORG_EDITOR));

        org.mockito.ArgumentCaptor<MailNachricht> inhalt = org.mockito.ArgumentCaptor.forClass(MailNachricht.class);
        verify(mailService).sende(eq("neu@example.ch"), inhalt.capture());
        assertThat(inhalt.getValue().textArgumente())
                .contains("<Admin>", "<Organisation & Partner>");
        assertThat(inhalt.getValue().aktion()).get().extracting(MailNachricht.Aktion::url)
                .asString().contains("/einladung/annehmen?token=");
    }

    /** EINL-12b: Mail-Failure führt nicht zur Exception nach oben — DB-Commit ist schon durch. */
    @Test
    void mailFailureWirdGeschluckt() {
        doThrow(new MailSendException("SMTP down"))
                .when(mailService).sende(any(), any());

        EinladungErstelltEvent event = neuerEvent();

        // Wichtig: Listener darf KEINE Exception werfen — sonst rollt Spring nichts mehr
        // zurück (Tx schon committed), und der Aufrufer (Service) bekommt einen Fehler
        // obwohl die Einladung erfolgreich gespeichert wurde.
        assertThatCode(() -> listener.aufEinladungErstellt(event))
                .doesNotThrowAnyException();
    }

    private EinladungErstelltEvent neuerEvent() {
        return new EinladungErstelltEvent(
                java.util.UUID.randomUUID(),
                "fc-token-1234567890abcdef1234567890abcdef1234567890abcdef1234567890",
                "neu@example.ch",
                "FC Beispiel",
                "Admin User",
                Rolle.ORG_EDITOR);
    }
}
