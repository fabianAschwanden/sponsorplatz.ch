package ch.sponsorplatz.anlass.adapter.out;

import ch.sponsorplatz.anlass.application.AnlassWortlautPort;
import org.springframework.context.MessageSource;
import org.springframework.stereotype.Component;

import java.util.Locale;

@Component
public class AnlassWortlautAdapter implements AnlassWortlautPort {

    private final MessageSource nachrichten;

    public AnlassWortlautAdapter(MessageSource nachrichten) {
        this.nachrichten = nachrichten;
    }

    @Override
    public String einwilligungsWortlaut(String vereinName, String empfaengerin, Locale sprache) {
        return nachrichten.getMessage(
                "vorteilsseite.beratung.einwilligungsWortlaut",
                new Object[]{vereinName, empfaengerin},
                sprache);
    }
}
