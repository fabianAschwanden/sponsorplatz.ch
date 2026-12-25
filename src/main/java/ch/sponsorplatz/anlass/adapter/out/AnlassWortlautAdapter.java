package ch.sponsorplatz.anlass.adapter.out;

import ch.sponsorplatz.anlass.application.AnlassWortlautPort;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteBeratungsWortlautPort;
import org.springframework.stereotype.Component;

@Component
public class AnlassWortlautAdapter implements AnlassWortlautPort {

    private final VorteilsseiteBeratungsWortlautPort wortlaut;

    public AnlassWortlautAdapter(VorteilsseiteBeratungsWortlautPort wortlaut) {
        this.wortlaut = wortlaut;
    }

    @Override
    public String einwilligungsWortlaut(String vereinName) {
        return wortlaut.einwilligungsWortlaut(vereinName);
    }
}
