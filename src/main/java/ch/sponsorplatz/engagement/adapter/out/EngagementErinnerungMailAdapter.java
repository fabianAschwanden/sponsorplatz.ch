package ch.sponsorplatz.engagement.adapter.out;

import ch.sponsorplatz.engagement.application.EngagementErinnerung;
import ch.sponsorplatz.engagement.application.EngagementErinnerungMailPort;
import ch.sponsorplatz.engagement.application.ErinnerungEmpfaenger;
import ch.sponsorplatz.shared.mail.MailVersand;
import org.springframework.context.MessageSource;
import org.springframework.stereotype.Component;

import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Set;

@Component
public class EngagementErinnerungMailAdapter implements EngagementErinnerungMailPort {

    private static final DateTimeFormatter DATUM_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final MailVersand mailVersand;
    private final MessageSource messageSource;

    public EngagementErinnerungMailAdapter(MailVersand mailVersand, MessageSource messageSource) {
        this.mailVersand = mailVersand;
        this.messageSource = messageSource;
    }

    @Override
    public void sendeErinnerung(
            EngagementErinnerung engagement, ErinnerungEmpfaenger empfaenger, String link) {
        Locale locale = locale(empfaenger.sprache());
        String betreff = messageSource.getMessage("engagement.erinnerung.mail.betreff", null, locale);
        String text = messageSource.getMessage(
                "engagement.erinnerung.mail.text",
                new Object[]{
                        engagement.sponsorName(),
                        engagement.vereinName(),
                        engagement.laufzeitBis().format(DATUM_FORMAT),
                        link
                },
                locale);
        mailVersand.sendePlain(empfaenger.email(), betreff, text);
    }

    private static Locale locale(String sprache) {
        if (sprache == null || sprache.isBlank()) {
            return Locale.forLanguageTag("de-CH");
        }
        Locale locale = Locale.forLanguageTag(sprache.replace('_', '-'));
        return Set.of("de", "fr", "it", "en").contains(locale.getLanguage())
                ? locale : Locale.forLanguageTag("de-CH");
    }
}
