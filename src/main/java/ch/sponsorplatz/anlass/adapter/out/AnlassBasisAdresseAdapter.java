package ch.sponsorplatz.anlass.adapter.out;

import ch.sponsorplatz.anlass.application.AnlassBasisAdressePort;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteBasisAdressePort;
import org.springframework.stereotype.Component;

@Component
public class AnlassBasisAdresseAdapter implements AnlassBasisAdressePort {

    private final VorteilsseiteBasisAdressePort adresse;

    public AnlassBasisAdresseAdapter(VorteilsseiteBasisAdressePort adresse) {
        this.adresse = adresse;
    }

    @Override
    public String basisAdresse() {
        return adresse.basisAdresse();
    }
}
