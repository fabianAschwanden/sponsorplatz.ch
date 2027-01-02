package ch.sponsorplatz.shared.mail.smtp;
import ch.sponsorplatz.shared.einstellungen.PlattformEinstellungenService;

import ch.sponsorplatz.shared.einstellungen.PlattformEinstellungen;
import ch.sponsorplatz.shared.mail.MailAnhang;
import ch.sponsorplatz.shared.mail.MailNachricht;
import ch.sponsorplatz.shared.mail.MailVersand;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.util.ByteArrayDataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.lang.NonNull;
import org.springframework.lang.Nullable;
import org.springframework.mail.MailSendException;
import org.springframework.context.MessageSource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;

import java.nio.charset.StandardCharsets;
import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.Properties;

/**
 * SMTP-Adapter des {@link MailVersand}-Ports (Ports-&-Adapter). Kapselt die
 * Spring-/Jakarta-Mail-Details (JavaMailSender, MimeMessageHelper) — Aufrufer
 * kennen nur den Port.
 *
 * <h2>Effektive Konfiguration</h2>
 * Priorität pro Setting: <strong>DB ({@link PlattformEinstellungen}) &gt;
 * ENV/Property &gt; leer</strong>. Settings sind im Admin-UI unter
 * {@code /admin/mail-einstellungen} editierbar; Änderungen greifen ohne
 * Container-Restart, weil pro {@code send}-Call ein neuer
 * {@link JavaMailSenderImpl} aus den effektiven Werten gebaut wird.
 *
 * <h2>Live-Schalter (NUR via ENV)</h2>
 * <ul>
 *   <li>{@code MAIL_LIVE=true} — Mails gehen an echte Empfänger.</li>
 *   <li>{@code MAIL_LIVE=false} + Test-Empfänger (DB &gt; ENV) gesetzt →
 *       Umleitung auf Test-Adresse, Subject mit {@code [TEST → original]}-Prefix.</li>
 *   <li>{@code MAIL_LIVE=false} + Test-Empfänger leer → Versand wird
 *       übersprungen, WARN-Log mit Empfänger + Subject.</li>
 * </ul>
 *
 * <p>{@code MAIL_LIVE} ist <strong>bewusst nur ENV</strong> — kein UI-Toggle,
 * damit ein versehentlicher Klick nie zu echten Mails führen kann.
 */
@Service
public class SmtpMailVersand implements MailVersand {

    private static final Logger log = LoggerFactory.getLogger(SmtpMailVersand.class);

    private final JavaMailSender fallbackSender;
    private final PlattformEinstellungenService einstellungenService;
    private final SpringTemplateEngine templateEngine;
    private final MessageSource messageSource;
    private final String basisUrl;
    private final String betreiberName;
    private final String betreiberAnschrift;

    private final String envHost;
    private final int envPort;
    private final String envUser;
    private final String envPassword;
    private final boolean envSmtpAuth;
    private final boolean envSmtpStarttls;
    private final String envAbsender;
    private final String envTestEmpfaenger;
    private final boolean liveMode;

    public SmtpMailVersand(JavaMailSender fallbackSender,
                       PlattformEinstellungenService einstellungenService,
                       SpringTemplateEngine templateEngine,
                       MessageSource messageSource,
                       @Value("${sponsorplatz.basis-url:http://localhost:8080}") String basisUrl,
                       @Value("${sponsorplatz.betreiber.name:}") String betreiberName,
                       @Value("${sponsorplatz.betreiber.anschrift:}") String betreiberAnschrift,
                       @Value("${spring.mail.host:}") String envHost,
                       @Value("${spring.mail.port:587}") int envPort,
                       @Value("${spring.mail.username:}") String envUser,
                       @Value("${spring.mail.password:}") String envPassword,
                       @Value("${spring.mail.properties.mail.smtp.auth:true}") boolean envSmtpAuth,
                       @Value("${spring.mail.properties.mail.smtp.starttls.enable:true}") boolean envSmtpStarttls,
                       @Value("${sponsorplatz.mail.absender:noreply@sponsorplatz.ch}") String envAbsender,
                       @Value("${sponsorplatz.mail.test-empfaenger:}") String envTestEmpfaenger,
                       @Value("${sponsorplatz.mail.live:false}") boolean liveMode) {
        this.fallbackSender = fallbackSender;
        this.einstellungenService = einstellungenService;
        this.templateEngine = templateEngine;
        this.messageSource = messageSource;
        this.basisUrl = basisUrl;
        this.betreiberName = betreiberName;
        this.betreiberAnschrift = betreiberAnschrift;
        this.envHost = nvl(envHost);
        this.envPort = envPort;
        this.envUser = nvl(envUser);
        this.envPassword = nvl(envPassword);
        this.envSmtpAuth = envSmtpAuth;
        this.envSmtpStarttls = envSmtpStarttls;
        this.envAbsender = nvl(envAbsender);
        this.envTestEmpfaenger = nvl(envTestEmpfaenger).trim();
        this.liveMode = liveMode;

        if (liveMode) {
            log.warn("Mail-LIVE-MODUS AKTIV — Mails gehen an echte Empfänger-Adressen!");
        } else {
            log.info("Mail-Live-Modus AUS — Mails werden an Test-Empfänger umgeleitet oder übersprungen");
        }
    }

    /** True, wenn ein SMTP-Host effektiv konfiguriert ist (DB oder ENV). */
    @Override
    public boolean istKonfiguriert() {
        return !effektiverHost().isBlank();
    }

    @Override
    public boolean istLiveMode() {
        return liveMode;
    }

    @Override
    public String effektiverHost() {
        String dbVal = nvl(einstellungen().getSmtpHost()).trim();
        return !dbVal.isBlank() ? dbVal : envHost;
    }

    @Override
    public String effektiverTestEmpfaenger() {
        String dbVal = nvl(einstellungen().getMailTestEmpfaenger()).trim();
        return !dbVal.isBlank() ? dbVal : envTestEmpfaenger;
    }

    @Override
    public String effektiverAbsender() {
        String dbVal = nvl(einstellungen().getMailAbsender()).trim();
        return !dbVal.isBlank() ? dbVal : envAbsender;
    }

    @Override
    public void sende(String to, MailNachricht nachricht) {
        sendeIntern(to, nachricht, null, false);
    }

    @Override
    public void sendeMitAnhang(String to, MailNachricht nachricht, MailAnhang anhang) {
        sendeIntern(to, nachricht, anhang, false);
    }

    private void sendeIntern(String to, MailNachricht nachricht, MailAnhang anhang, boolean direkt) {
        String betreff = nachricht(nachricht.betreffSchluessel(), nachricht.betreffArgumente(), nachricht.sprache());
        Routing routing = direkt
                ? new Routing(to, betreff, false)
                : wendeLiveModusAn(to, betreff);
        if (routing.skip()) return;

        JavaMailSender s = sender();
        MimeMessage mime = s.createMimeMessage();
        String saubererBetreff = bereinigeBetreff(routing.subject());
        try {
            MimeMessageHelper helper = new MimeMessageHelper(mime, true, StandardCharsets.UTF_8.name());
            helper.setTo(routing.to());
            helper.setFrom(effektiverAbsender());
            helper.setSubject(saubererBetreff);
            helper.setText(textFassung(nachricht), htmlFassung(nachricht, saubererBetreff));
            if (anhang != null) {
                helper.addAttachment(anhang.dateiname(),
                        new ByteArrayDataSource(anhang.inhalt(), anhang.contentTyp()));
            }
        } catch (MessagingException e) {
            throw new MailSendException("Mail konnte nicht aufgebaut werden", e);
        }
        s.send(mime);
    }

    /**
     * Sendet eine Test-Mail an die im UI hinterlegte Test-Empfänger-Adresse.
     * Geht direkt — kein Live-Mode-Routing —, damit der Admin-Klick auf
     * "Test-Mail senden" auch im AUS-Modus funktioniert.
     *
     * @throws IllegalStateException wenn kein Test-Empfänger konfiguriert ist
     */
    @Override
    public void sendeTestMail() {
        String empfaenger = effektiverTestEmpfaenger();
        if (empfaenger.isBlank()) {
            throw new IllegalStateException(
                    "Kein Test-Empfänger konfiguriert — bitte unter Mail-Einstellungen setzen");
        }

        MailNachricht nachricht = MailNachricht.deutsch(
                "mail.test.betreff",
                "mail.test.text",
                effektiverHost(),
                effektiverAbsender(),
                liveMode ? "AN — Mails gehen an echte Empfänger" : "AUS — Mails werden umgeleitet",
                java.time.LocalDateTime.now());
        sendeIntern(empfaenger, nachricht, null, true);
    }

    private String textFassung(MailNachricht nachricht) {
        String text = nachricht(nachricht.textSchluessel(), nachricht.textArgumente(), nachricht.sprache());
        if (nachricht.aktion().isEmpty()) {
            return text;
        }
        MailNachricht.Aktion aktion = nachricht.aktion().orElseThrow();
        return text + "\n\n" + nachricht(aktion.textSchluessel(), List.of(), nachricht.sprache())
                + "\n" + aktion.url();
    }

    private String htmlFassung(MailNachricht nachricht, String betreff) {
        Context context = new Context(nachricht.sprache());
        context.setVariable("sprache", nachricht.sprache().toLanguageTag());
        context.setVariable("betreff", betreff);
        context.setVariable("text", nachricht(nachricht.textSchluessel(),
                nachricht.textArgumente(), nachricht.sprache()));
        context.setVariable("aktionVorhanden", nachricht.aktion().isPresent());
        if (nachricht.aktion().isPresent()) {
            MailNachricht.Aktion aktion = nachricht.aktion().orElseThrow();
            context.setVariable("aktionText",
                    nachricht(aktion.textSchluessel(), List.of(), nachricht.sprache()));
            context.setVariable("aktionUrl", aktion.url());
        }
        context.setVariable("betreiberName", betreiberName);
        context.setVariable("betreiberAnschrift", betreiberAnschrift);
        context.setVariable("datenschutzUrl",
                URI.create(basisUrl).resolve("/datenschutz").toASCIIString());
        context.setVariable("datenschutzText", nachricht(
                "mail.fuss.datenschutz", List.of(), nachricht.sprache()));
        return templateEngine.process("shared/mail/email", context);
    }

    private String nachricht(String schluessel, List<?> argumente, Locale sprache) {
        return messageSource.getMessage(schluessel, argumente.toArray(), sprache);
    }

    private static String bereinigeBetreff(String betreff) {
        return betreff.replaceAll("[\\r\\n\\u0000-\\u001F\\u007F]+", " ").trim();
    }

    // ── Effective-Settings (DB > ENV) ─────────────────────────────────────

    private PlattformEinstellungen einstellungen() {
        return einstellungenService.lade();
    }

    private int effektivePort() {
        Integer dbVal = einstellungen().getSmtpPort();
        return dbVal != null && dbVal > 0 ? dbVal : envPort;
    }

    private String effektiverUser() {
        String dbVal = nvl(einstellungen().getSmtpUser()).trim();
        return !dbVal.isBlank() ? dbVal : envUser;
    }

    private String effektivesPassword() {
        String dbVal = nvl(einstellungen().getSmtpPassword());
        return !dbVal.isBlank() ? dbVal : envPassword;
    }

    private boolean effektiveAuth() {
        return !nvl(einstellungen().getSmtpHost()).isBlank() ? einstellungen().isSmtpAuth() : envSmtpAuth;
    }

    private boolean effektiveStarttls() {
        return !nvl(einstellungen().getSmtpHost()).isBlank() ? einstellungen().isSmtpStarttls() : envSmtpStarttls;
    }

    /**
     * Liefert einen JavaMailSender mit den effektiven Settings. Wenn die DB
     * keinen Host konfiguriert, wird der Spring-injected Fallback-Sender
     * (aus ENV-Properties) verwendet. Sonst pro Call ein neuer Sender mit
     * den aktuellen DB-Werten — Settings-Änderungen greifen ohne Restart.
     */
    private JavaMailSender sender() {
        String dbHost = nvl(einstellungen().getSmtpHost()).trim();
        if (dbHost.isBlank()) {
            return fallbackSender;
        }
        JavaMailSenderImpl s = new JavaMailSenderImpl();
        s.setHost(dbHost);
        s.setPort(effektivePort());
        s.setUsername(effektiverUser());
        s.setPassword(effektivesPassword());
        Properties props = new Properties();
        props.put("mail.smtp.auth", String.valueOf(effektiveAuth()));
        props.put("mail.smtp.starttls.enable", String.valueOf(effektiveStarttls()));
        props.put("mail.smtp.connectiontimeout", "10000");
        props.put("mail.smtp.timeout", "10000");
        props.put("mail.smtp.writetimeout", "10000");
        s.setJavaMailProperties(props);
        return s;
    }

    // ── Live-Mode-Routing ─────────────────────────────────────────────────

    private Routing wendeLiveModusAn(@NonNull String originalTo, @NonNull String originalSubject) {
        if (liveMode) {
            return new Routing(originalTo, originalSubject, false);
        }
        String testRcpt = effektiverTestEmpfaenger();
        if (!testRcpt.isBlank()) {
            String markedSubject = "[TEST → " + originalTo + "] " + originalSubject;
            log.info("Live-Modus AUS — Mail wird an Test-Empfänger umgeleitet");
            return new Routing(testRcpt, markedSubject, false);
        }
        log.warn("Live-Modus AUS — Mailversand wurde übersprungen. "
                        + "Setze MAIL_LIVE=true oder Mail-Test-Empfänger unter /admin/mail-einstellungen.");
        return new Routing("", "", true);
    }

    private record Routing(String to, String subject, boolean skip) {}

    private static @NonNull String nvl(@Nullable String s) {
        return s == null ? "" : s;
    }
}
