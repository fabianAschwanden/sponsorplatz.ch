package ch.sponsorplatz.lead.adapter.out;

import ch.sponsorplatz.lead.application.LeadDrosselungPort;
import ch.sponsorplatz.shared.config.Formular;
import ch.sponsorplatz.shared.config.FormularDrosselungService;
import org.springframework.stereotype.Component;

@Component
public class LeadDrosselungAdapter implements LeadDrosselungPort {

    private final FormularDrosselungService drosselung;

    public LeadDrosselungAdapter(FormularDrosselungService drosselung) {
        this.drosselung = drosselung;
    }

    @Override
    public boolean erlaubeWiderruf(String clientAdresse) {
        return drosselung.erfasseEingabe(Formular.KONTAKT, clientAdresse);
    }
}
