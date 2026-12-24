package ch.sponsorplatz.pilotanfrage.adapter.out;

import ch.sponsorplatz.pilotanfrage.application.PilotEinladungMailEvent;
import ch.sponsorplatz.pilotanfrage.application.PilotEinladungMailPort;
import ch.sponsorplatz.shared.mail.MailVersand;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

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
        String text = """
                Guten Tag

                %s lädt den Verein %s ein, eine Pilot-Anfrage auf Sponsorplatz auszufüllen.

                Pilot-Anfrage: %s

                Der Link ist 30 Tage gültig. Im Formular sind der Vereinsname und die Kontakt-E-Mail bereits eingetragen.
                Die Einladung überspringt die Prüfung nicht.
                """.formatted(ereignis.sponsorName(), ereignis.vereinsName(), link);
        mailVersand.sendePlain(ereignis.empfaengerEmail(), "Einladung zur Pilot-Anfrage", text);
    }
}
