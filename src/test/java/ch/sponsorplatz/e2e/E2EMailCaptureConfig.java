package ch.sponsorplatz.e2e;

import ch.sponsorplatz.shared.mail.MailAnhang;
import ch.sponsorplatz.shared.mail.MailNachricht;
import ch.sponsorplatz.shared.mail.MailVersand;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.mail.MailSendException;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.CopyOnWriteArrayList;

@TestConfiguration
public class E2EMailCaptureConfig {

    @Bean
    @Primary
    CapturingMailVersand e2eMailVersand(MessageSource messageSource) {
        return new CapturingMailVersand(messageSource);
    }

    public static class CapturingMailVersand implements MailVersand {
        private final List<Nachricht> nachrichten = new CopyOnWriteArrayList<>();
        private final AtomicBoolean plainMailFehlerAktiv = new AtomicBoolean();
        private final MessageSource messageSource;

        public CapturingMailVersand(MessageSource messageSource) {
            this.messageSource = messageSource;
        }

        @Override
        public void sende(String to, MailNachricht mail) {
            if (plainMailFehlerAktiv.get()) {
                throw new MailSendException("Testversand fehlgeschlagen.");
            }
            nachrichten.add(renderiere(to, mail));
        }

        @Override
        public void sendeMitAnhang(String to, MailNachricht mail, MailAnhang anhang) {
            if (plainMailFehlerAktiv.get()) {
                throw new MailSendException("Testversand fehlgeschlagen.");
            }
            nachrichten.add(renderiere(to, mail));
        }

        @Override
        public boolean istKonfiguriert() {
            return false;
        }

        @Override
        public boolean istLiveMode() {
            return false;
        }

        @Override
        public String effektiverHost() {
            return "";
        }

        @Override
        public String effektiverTestEmpfaenger() {
            return "";
        }

        @Override
        public String effektiverAbsender() {
            return "";
        }

        @Override
        public void sendeTestMail() {
        }

        private Nachricht renderiere(String empfaenger, MailNachricht mail) {
            String betreff = messageSource.getMessage(
                    mail.betreffSchluessel(), mail.betreffArgumente().toArray(), mail.sprache());
            String text = messageSource.getMessage(
                    mail.textSchluessel(), mail.textArgumente().toArray(), mail.sprache());
            if (mail.aktion().isPresent()) {
                MailNachricht.Aktion aktion = mail.aktion().orElseThrow();
                text += "\n\n" + messageSource.getMessage(aktion.textSchluessel(), null, mail.sprache())
                        + "\n" + aktion.url();
            }
            return new Nachricht(empfaenger, betreff, text);
        }

        public void leere() {
            nachrichten.clear();
        }

        public void aktivierePlainMailFehler() {
            plainMailFehlerAktiv.set(true);
        }

        public void deaktivierePlainMailFehler() {
            plainMailFehlerAktiv.set(false);
        }

        public List<Nachricht> nachrichten() {
            return List.copyOf(nachrichten);
        }
    }

    public record Nachricht(String empfaenger, String betreff, String inhalt) {
    }
}
