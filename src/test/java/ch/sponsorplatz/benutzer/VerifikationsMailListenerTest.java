package ch.sponsorplatz.benutzer;

import ch.sponsorplatz.shared.mail.MailVersand;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mail.MailSendException;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

@ExtendWith(OutputCaptureExtension.class)
class VerifikationsMailListenerTest {

    @Test
    void versendetDieMailNachDemEreignis() {
        MailVersand mailVersand = mock(MailVersand.class);
        VerifikationsMailListener listener = new VerifikationsMailListener(mailVersand);
        VerifikationsMailEvent event = new VerifikationsMailEvent(
                UUID.randomUUID(), "test@example.test", "Betreff", "<p>Text</p>");

        listener.nachCommit(event);

        verify(mailVersand).sendeHtml(event.empfaengerEmail(), event.betreff(), event.htmlInhalt());
    }

    @Test
    void versandfehlerVeraendertDenAufrufNicht(CapturedOutput ausgabe) {
        MailVersand mailVersand = mock(MailVersand.class);
        doThrow(new MailSendException("SMTP down for private@example.test"))
                .when(mailVersand).sendeHtml(any(), any(), any());
        VerifikationsMailListener listener = new VerifikationsMailListener(mailVersand);

        assertThatCode(() -> listener.nachCommit(new VerifikationsMailEvent(
                UUID.randomUUID(), "private@example.test", "Betreff", "<p>Text</p>")))
                .doesNotThrowAnyException();
        assertThat(ausgabe.getOut() + ausgabe.getErr()).doesNotContain("private@example.test");
    }
}
