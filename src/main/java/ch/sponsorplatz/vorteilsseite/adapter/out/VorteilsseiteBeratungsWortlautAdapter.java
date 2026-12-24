package ch.sponsorplatz.vorteilsseite.adapter.out;

import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteBeratungsWortlautPort;
import org.springframework.context.MessageSource;
import org.springframework.stereotype.Component;

import java.util.Locale;

@Component
public class VorteilsseiteBeratungsWortlautAdapter implements VorteilsseiteBeratungsWortlautPort {

    private final MessageSource nachrichten;

    public VorteilsseiteBeratungsWortlautAdapter(MessageSource nachrichten) {
        this.nachrichten = nachrichten;
    }

    @Override
    public String einwilligungsWortlaut(String vereinName) {
        return nachrichten.getMessage(
                "vorteilsseite.beratung.einwilligungsWortlaut",
                new Object[]{vereinName},
                Locale.forLanguageTag("de-CH"));
    }
}
