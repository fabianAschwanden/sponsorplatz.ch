package ch.sponsorplatz.engagement.adapter.out;

import ch.sponsorplatz.engagement.application.EngagementErinnerung;
import ch.sponsorplatz.engagement.application.EngagementErinnerungMailPort;
import ch.sponsorplatz.engagement.application.ErinnerungEmpfaenger;
import ch.sponsorplatz.shared.mail.MailVersand;
import ch.sponsorplatz.shared.mail.MailNachricht;
import org.springframework.context.MessageSource;
import org.springframework.stereotype.Component;

import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.List;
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
        MailNachricht nachricht = MailNachricht.mitArgumenten(
                "engagement.erinnerung.mail.betreff",
                List.of(),
                "engagement.erinnerung.mail.text",
                List.of(engagement.sponsorName(), engagement.vereinName(),
                        engagement.laufzeitBis().format(DATUM_FORMAT)),
                locale)
                .mitAktion("mail.action.engagement", link);
        mailVersand.sende(empfaenger.email(), nachricht);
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
