package ch.sponsorplatz.kontakt;

import ch.sponsorplatz.benutzer.AppUserService;
import ch.sponsorplatz.shared.mail.MailVersand;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.MessageSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(OutputCaptureExtension.class)
class KontaktServiceTest {

    @Test
    void kontaktformularProtokolliertBeiMailfehlerKeineFormulardaten(CapturedOutput ausgabe) {
        AppUserService benutzer = mock(AppUserService.class);
        MailVersand mail = mock(MailVersand.class);
        KontaktService service = new KontaktService(benutzer, mail, mock(MessageSource.class));
        KontaktFormDto form = new KontaktFormDto();
        form.setName("Beispielperson");
        form.setEmail("kontaktperson@example.test");
        form.setBetreff("Beispielbetreff");
        form.setNachricht("Beispielnachricht mit vertraulichem Inhalt");
        when(benutzer.findeAdminEmails()).thenReturn(List.of("admin@example.test"));
        doThrow(new IllegalStateException("Mailversand fehlgeschlagen"))
                .when(mail).sende(eq("admin@example.test"), any());

        service.verarbeite(form);

        assertThat(ausgabe.getOut() + ausgabe.getErr())
                .doesNotContain("kontaktperson@example.test", "Beispielperson",
                        "Beispielbetreff", "Beispielnachricht mit vertraulichem Inhalt");
    }
}
