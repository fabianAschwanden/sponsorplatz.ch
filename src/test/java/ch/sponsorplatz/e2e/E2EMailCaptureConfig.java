package ch.sponsorplatz.e2e;

import ch.sponsorplatz.shared.mail.MailAnhang;
import ch.sponsorplatz.shared.mail.MailVersand;
import org.springframework.boot.test.context.TestConfiguration;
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
    CapturingMailVersand e2eMailVersand() {
        return new CapturingMailVersand();
    }

    public static class CapturingMailVersand implements MailVersand {
        private final List<Nachricht> nachrichten = new CopyOnWriteArrayList<>();
        private final AtomicBoolean plainMailFehlerAktiv = new AtomicBoolean();

        @Override
        public void sendePlain(String to, String subject, String body) {
            if (plainMailFehlerAktiv.get()) {
                throw new MailSendException("Testversand fehlgeschlagen.");
            }
            nachrichten.add(new Nachricht(to, subject, body));
        }

        @Override
        public void sendeHtml(String to, String subject, String htmlBody) {
            nachrichten.add(new Nachricht(to, subject, htmlBody));
        }

        @Override
        public void sendeHtmlMitAnhang(String to, String subject, String htmlBody, MailAnhang anhang) {
            nachrichten.add(new Nachricht(to, subject, htmlBody));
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
