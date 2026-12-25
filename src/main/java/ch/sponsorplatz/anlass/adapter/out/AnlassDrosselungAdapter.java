package ch.sponsorplatz.anlass.adapter.out;

import ch.sponsorplatz.anlass.application.AnlassDrosselungPort;
import ch.sponsorplatz.shared.config.Formular;
import ch.sponsorplatz.shared.config.FormularDrosselungService;
import org.springframework.stereotype.Component;

@Component
public class AnlassDrosselungAdapter implements AnlassDrosselungPort {

    private final FormularDrosselungService drosselung;

    public AnlassDrosselungAdapter(FormularDrosselungService drosselung) {
        this.drosselung = drosselung;
    }

    @Override
    public boolean erlaubeEingabe(String clientAdresse) {
        return drosselung.erfasseEingabe(Formular.BERATUNG, clientAdresse);
    }
}
