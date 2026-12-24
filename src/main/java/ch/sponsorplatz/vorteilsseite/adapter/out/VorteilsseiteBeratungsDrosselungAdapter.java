package ch.sponsorplatz.vorteilsseite.adapter.out;

import ch.sponsorplatz.shared.config.Formular;
import ch.sponsorplatz.shared.config.FormularDrosselungService;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteBeratungsDrosselungPort;
import org.springframework.stereotype.Component;

@Component
public class VorteilsseiteBeratungsDrosselungAdapter implements VorteilsseiteBeratungsDrosselungPort {

    private final FormularDrosselungService drosselung;

    public VorteilsseiteBeratungsDrosselungAdapter(FormularDrosselungService drosselung) {
        this.drosselung = drosselung;
    }

    @Override
    public boolean erfasseEingabe(String clientAdresse) {
        return drosselung.erfasseEingabe(Formular.BERATUNG, clientAdresse);
    }
}
