package ch.sponsorplatz.vorteilsseite.adapter.out;

import ch.sponsorplatz.shared.crypto.EinwilligungsKennung;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteEinwilligungsKennungPort;
import org.springframework.stereotype.Component;

@Component
public class VorteilsseiteEinwilligungsKennungAdapter implements VorteilsseiteEinwilligungsKennungPort {

    @Override
    public String berechne(String... werte) {
        return EinwilligungsKennung.berechne(werte);
    }
}
