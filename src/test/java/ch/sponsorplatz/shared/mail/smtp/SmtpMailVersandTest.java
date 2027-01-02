package ch.sponsorplatz.shared.mail.smtp;

import ch.sponsorplatz.shared.einstellungen.PlattformEinstellungen;
import ch.sponsorplatz.shared.einstellungen.PlattformEinstellungenService;
import ch.sponsorplatz.shared.mail.MailAnhang;
import ch.sponsorplatz.shared.mail.MailNachricht;
import jakarta.mail.Multipart;
import jakarta.mail.Part;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.mail.javamail.JavaMailSender;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.ResourceBundle;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SmtpMailVersandTest {

    private static final Pattern NACHRICHT_ARGUMENT = Pattern.compile("\\{(\\d+)(?:,([^}]+))?}");
    private static final String TESTWERT = "Beispiel <b> & \"Zitat\"\r\nInjected";

    @Test
    void versendetMultipartMitSichererResponsiverThymeleafAusgabe() throws Exception {
        String dynamisch = "Verein <b> & \"Beispiel\"\r\nInjected";
        MailNachricht nachricht = MailNachricht.mitArgumenten(
                "mail.einladung.betreff",
                List.of(dynamisch),
                "mail.einladung.text",
                List.of("Kontakt <b> & \"Name\"", dynamisch),
                Locale.forLanguageTag("de-CH"))
                .mitAktion("mail.action.einladung",
                        "https://example.test/einladung?token=<b>&name=\"Test\"");
        VersandFixture fixture = versand(true, "", "<Betreiber> & \"Name\"", "Adresse <b> & \"1\"");

        fixture.versand().sende("person@example.test", nachricht);
        MimeMessage message = fixture.letzteNachricht();
        String plain = teil(message, "text/plain");
        String html = teil(message, "text/html");

        assertThat(enthaeltAlternative(message)).isTrue();
        assertThat(message.getAllRecipients()).extracting(Object::toString).containsExactly("person@example.test");
        assertThat(message.getSubject()).doesNotContain("\r", "\n");
        assertThat(plain).contains("Kontakt <b> & \"Name\"", dynamisch,
                "https://example.test/einladung?token=<b>&name=\"Test\"");
        assertThat(html).contains("Verein &lt;b&gt; &amp; &quot;Beispiel&quot;",
                "Kontakt &lt;b&gt; &amp; &quot;Name&quot;",
                "Adresse &lt;b&gt; &amp; &quot;1&quot;",
                "max-width:600px", "#0A7A5C", ".mail-flaeche h1", "#E8F0EB", "#45C99C",
                "Barlow,Arial,Helvetica,sans-serif")
                .doesNotContain("<b>", "src=", "url(", "th:utext", "https://example.test/einladung?token=<b>");
        assertThat(html).contains("https://example.test/einladung?token=&lt;b&gt;&amp;name=&quot;Test&quot;");
    }

    @Test
    void behaltLiveSchalterTestEmpfaengerUndTestBetreffBei() throws Exception {
        VersandFixture fixture = versand(false, "test@example.ch", "", "");
        MailNachricht nachricht = MailNachricht.deutsch(
                "mail.verifikation.betreff", "mail.verifikation.text", "Beispiel");

        fixture.versand().sende("person@example.test", nachricht);
        MimeMessage message = fixture.letzteNachricht();

        assertThat(message.getAllRecipients()).extracting(Object::toString).containsExactly("test@example.ch");
        assertThat(message.getSubject()).startsWith("[TEST → person@example.test] ");
        assertThat(teil(message, "text/html")).doesNotContain("Betreiber", "Adresse <b>");
    }

    @Test
    void rechnungsanhangBleibtBeiHtmlUndTextErhalten() throws Exception {
        VersandFixture fixture = versand(true, "", "", "");
        MailNachricht nachricht = MailNachricht.mitArgumenten(
                "mail.rechnung.betreff",
                List.of("R-1", "Beispielverein"),
                "mail.rechnung.text",
                List.of("R-1", "100.00", "Beispielverein", "02.01.2027", "CH00", "R-1"),
                Locale.forLanguageTag("de-CH"));

        fixture.versand().sendeMitAnhang(
                "person@example.test", nachricht, new MailAnhang("rechnung.pdf", new byte[]{1, 2, 3}, "application/pdf"));

        MimeMessage message = fixture.letzteNachricht();
        assertThat(teil(message, "text/plain")).contains("R-1");
        assertThat(teil(message, "text/html")).contains("R-1");
        assertThat(anhaenge(message)).contains("rechnung.pdf");
    }

    @Test
    void alleMailinhalteMaskierenDynamischeWerteUndBereinigenBetreffzeilen() throws Exception {
        ResourceBundle nachrichten = ResourceBundle.getBundle("messages", Locale.forLanguageTag("de-CH"));
        List<String> textSchluessel = nachrichten.keySet().stream()
                .filter(schluessel -> (schluessel.startsWith("mail.") || schluessel.contains(".mail."))
                        && schluessel.endsWith(".text"))
                .sorted()
                .toList();
        VersandFixture fixture = versand(true, "", "<b> & \"Zitat\"", "Adresse <b> & \"Zitat\"");

        assertThat(textSchluessel).hasSizeGreaterThan(15);
        for (String textSchluesselEintrag : textSchluessel) {
            String betreffSchluessel = textSchluesselEintrag.startsWith("mail.org.pruefung.")
                    ? "mail.org.pruefung.betreff"
                    : textSchluesselEintrag.substring(0, textSchluesselEintrag.length() - ".text".length())
                            + ".betreff";
            MailNachricht nachricht = MailNachricht.mitArgumenten(
                    betreffSchluessel, argumente(nachrichten.getString(betreffSchluessel)),
                    textSchluesselEintrag, argumente(nachrichten.getString(textSchluesselEintrag)),
                    Locale.forLanguageTag("de-CH"))
                    .mitAktion("mail.action.einladung",
                            "https://example.test/beispiel?wert=<b>&name=\"Zitat\"\r\nInjected");

            fixture.versand().sende("person@example.test", nachricht);
            MimeMessage message = fixture.letzteNachricht();

            assertThat(message.getSubject())
                    .as("Betreff von %s enthält keine Zeilenumbrüche", textSchluesselEintrag)
                    .doesNotContain("\r", "\n");
            assertThat(teil(message, "text/html"))
                    .as("HTML von %s maskiert alle dynamischen Werte", textSchluesselEintrag)
                    .contains("&lt;b&gt; &amp; &quot;Zitat&quot;")
                    .doesNotContain("<b>");
        }
    }

    private static VersandFixture versand(
            boolean live, String testEmpfaenger, String betreiberName, String betreiberAnschrift) throws Exception {
        PlattformEinstellungenService einstellungen = mock(PlattformEinstellungenService.class);
        when(einstellungen.lade()).thenReturn(new PlattformEinstellungen());
        JavaMailSender sender = mock(JavaMailSender.class);
        AtomicReference<MimeMessage> letzteNachricht = new AtomicReference<>();
        when(sender.createMimeMessage()).thenAnswer(ignored ->
                new MimeMessage(Session.getInstance(new Properties())));
        doAnswer(aufruf -> {
            letzteNachricht.set(aufruf.getArgument(0));
            return null;
        }).when(sender).send(any(MimeMessage.class));

        SpringTemplateEngine templateEngine = new SpringTemplateEngine();
        ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/");
        resolver.setSuffix(".html");
        resolver.setTemplateMode(TemplateMode.HTML);
        resolver.setCharacterEncoding("UTF-8");
        templateEngine.setTemplateResolver(resolver);
        ResourceBundleMessageSource nachrichten = new ResourceBundleMessageSource();
        nachrichten.setBasename("messages");
        nachrichten.setDefaultEncoding("UTF-8");
        SmtpMailVersand versand = new SmtpMailVersand(
                sender, einstellungen, templateEngine, nachrichten, "https://example.test",
                betreiberName, betreiberAnschrift, "", 587, "", "", true, true,
                "noreply@example.test", testEmpfaenger, live);
        return new VersandFixture(versand, letzteNachricht);
    }

    private static String teil(Part part, String contentType) throws Exception {
        if (part.isMimeType(contentType)) {
            return part.getContent().toString();
        }
        if (part.isMimeType("multipart/*")) {
            Multipart multipart = (Multipart) part.getContent();
            for (int index = 0; index < multipart.getCount(); index++) {
                String inhalt = teil(multipart.getBodyPart(index), contentType);
                if (inhalt != null) {
                    return inhalt;
                }
            }
        }
        return null;
    }

    private static List<String> anhaenge(Part part) throws Exception {
        List<String> dateinamen = new ArrayList<>();
        sammleAnhaenge(part, dateinamen);
        return dateinamen;
    }

    private static List<Object> argumente(String muster) {
        Matcher matcher = NACHRICHT_ARGUMENT.matcher(muster);
        List<Object> argumente = new ArrayList<>();
        while (matcher.find()) {
            int index = Integer.parseInt(matcher.group(1));
            while (argumente.size() <= index) {
                argumente.add("");
            }
            String format = matcher.group(2);
            argumente.set(index, format != null && format.startsWith("number") ? 92.5 : TESTWERT);
        }
        return argumente;
    }

    private static boolean enthaeltAlternative(Part part) throws Exception {
        if (part.isMimeType("multipart/alternative")) {
            return true;
        }
        if (!part.isMimeType("multipart/*")) {
            return false;
        }
        Multipart multipart = (Multipart) part.getContent();
        for (int index = 0; index < multipart.getCount(); index++) {
            if (enthaeltAlternative(multipart.getBodyPart(index))) {
                return true;
            }
        }
        return false;
    }

    private static void sammleAnhaenge(Part part, List<String> dateinamen) throws Exception {
        if (part.isMimeType("multipart/*")) {
            Multipart multipart = (Multipart) part.getContent();
            for (int index = 0; index < multipart.getCount(); index++) {
                sammleAnhaenge(multipart.getBodyPart(index), dateinamen);
            }
        } else if (Part.ATTACHMENT.equalsIgnoreCase(part.getDisposition())) {
            dateinamen.add(part.getFileName());
        }
    }

    private record VersandFixture(SmtpMailVersand versand, AtomicReference<MimeMessage> referenz) {
        private MimeMessage letzteNachricht() throws Exception {
            MimeMessage message = referenz.get();
            message.saveChanges();
            return message;
        }
    }
}
