package ch.sponsorplatz.organisation;

import ch.sponsorplatz.shared.mail.MailVersand;
import ch.sponsorplatz.shared.mail.MailNachricht;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailSendException;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class OrganisationPruefentscheidMailListenerTest {

    @Mock
    private MailVersand mailVersand;

    @Test
    void ablehnungsmailEnthaeltGrund() {
        OrganisationPruefentscheidMailListener listener = new OrganisationPruefentscheidMailListener(mailVersand);
        OrganisationPruefentscheidEvent event = new OrganisationPruefentscheidEvent(
                UUID.randomUUID(), "Beispielverein", "kontakt@example.ch", false, "Angaben nicht plausibel");

        listener.aufPruefentscheid(event);

        ArgumentCaptor<MailNachricht> inhalt = ArgumentCaptor.forClass(MailNachricht.class);
        verify(mailVersand).sende(org.mockito.ArgumentMatchers.eq("kontakt@example.ch"), inhalt.capture());
        assertThat(inhalt.getValue().textSchluessel()).isEqualTo("mail.org.pruefung.abgelehnt.text");
        assertThat(inhalt.getValue().textArgumente()).containsExactly("Beispielverein", "Angaben nicht plausibel");
    }

    @Test
    void freigabemailNenntErgebnis() {
        OrganisationPruefentscheidMailListener listener = new OrganisationPruefentscheidMailListener(mailVersand);
        OrganisationPruefentscheidEvent event = new OrganisationPruefentscheidEvent(
                UUID.randomUUID(), "Beispielverein", "kontakt@example.ch", true, null);

        listener.aufPruefentscheid(event);

        ArgumentCaptor<MailNachricht> inhalt = ArgumentCaptor.forClass(MailNachricht.class);
        verify(mailVersand).sende(org.mockito.ArgumentMatchers.eq("kontakt@example.ch"), inhalt.capture());
        assertThat(inhalt.getValue().textSchluessel()).isEqualTo("mail.org.pruefung.angenommen.text");
        assertThat(inhalt.getValue().textArgumente()).containsExactly("Beispielverein");
    }

    @Test
    void versandfehlerVerhindertKeinenAbgeschlossenenEntscheid() {
        doThrow(new MailSendException("SMTP down"))
                .when(mailVersand).sende(anyString(), any());
        OrganisationPruefentscheidMailListener listener = new OrganisationPruefentscheidMailListener(mailVersand);

        assertThatCode(() -> listener.aufPruefentscheid(new OrganisationPruefentscheidEvent(
                UUID.randomUUID(), "Beispielverein", "kontakt@example.ch", true, null)))
                .doesNotThrowAnyException();
    }
}
