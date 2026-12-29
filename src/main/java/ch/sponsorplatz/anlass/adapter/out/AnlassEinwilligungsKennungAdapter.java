package ch.sponsorplatz.anlass.adapter.out;

import ch.sponsorplatz.anlass.application.AnlassEinwilligungsKennungPort;
import ch.sponsorplatz.shared.crypto.EinwilligungsKennung;
import org.springframework.stereotype.Component;

@Component
public class AnlassEinwilligungsKennungAdapter implements AnlassEinwilligungsKennungPort {

    @Override
    public String berechne(String... werte) {
        return EinwilligungsKennung.berechne(werte);
    }
}
