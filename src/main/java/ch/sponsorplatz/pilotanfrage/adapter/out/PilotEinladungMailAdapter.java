package ch.sponsorplatz.pilotanfrage.adapter.out;

import ch.sponsorplatz.pilotanfrage.application.PilotEinladungMailEvent;
import ch.sponsorplatz.pilotanfrage.application.PilotEinladungMailPort;
import ch.sponsorplatz.shared.mail.MailVersand;
import ch.sponsorplatz.shared.mail.MailNachricht;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;

@Component
public class PilotEinladungMailAdapter implements PilotEinladungMailPort {

    private final MailVersand mailVersand;
    private final String basisUrl;

    public PilotEinladungMailAdapter(
            MailVersand mailVersand,
            @Value("${sponsorplatz.basis-url:http://localhost:8080}") String basisUrl) {
        this.mailVersand = mailVersand;
        this.basisUrl = basisUrl;
    }

    @Override
    public void sendeEinladung(PilotEinladungMailEvent ereignis) {
        String link = basisUrl + "/pilot?einladung=" + ereignis.token();
        MailNachricht nachricht = MailNachricht.mitArgumenten(
                "mail.pilot.einladung.betreff",
                List.of(),
                "mail.pilot.einladung.text",
                List.of(ereignis.sponsorName(), ereignis.vereinsName()),
                Locale.forLanguageTag("de-CH"))
                .mitAktion("mail.action.pilot", link);
        mailVersand.sende(ereignis.empfaengerEmail(), nachricht);
    }
}
