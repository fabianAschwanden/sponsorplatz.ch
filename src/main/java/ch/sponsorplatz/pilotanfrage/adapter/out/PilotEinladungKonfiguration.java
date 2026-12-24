package ch.sponsorplatz.pilotanfrage.adapter.out;

import ch.sponsorplatz.pilotanfrage.application.PilotEinladungEinstellungen;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class PilotEinladungKonfiguration {

    @Bean
    PilotEinladungEinstellungen pilotEinladungEinstellungen(
            @Value("${sponsorplatz.pilot.einladungen.tageslimit:20}") int tageslimit) {
        return new PilotEinladungEinstellungen(tageslimit);
    }
}
