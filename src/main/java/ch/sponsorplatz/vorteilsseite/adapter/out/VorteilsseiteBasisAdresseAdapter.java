package ch.sponsorplatz.vorteilsseite.adapter.out;

import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteBasisAdressePort;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class VorteilsseiteBasisAdresseAdapter implements VorteilsseiteBasisAdressePort {

    private final String basisAdresse;

    public VorteilsseiteBasisAdresseAdapter(
            @Value("${sponsorplatz.basis-url:http://localhost:8080}") String basisAdresse) {
        this.basisAdresse = basisAdresse;
    }

    @Override
    public String basisAdresse() {
        return basisAdresse;
    }
}
