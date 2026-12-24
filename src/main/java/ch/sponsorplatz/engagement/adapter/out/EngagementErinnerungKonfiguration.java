package ch.sponsorplatz.engagement.adapter.out;

import ch.sponsorplatz.engagement.application.EngagementErinnerungEinstellungen;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class EngagementErinnerungKonfiguration {

    @Bean
    EngagementErinnerungEinstellungen engagementErinnerungEinstellungen(
            @Value("${sponsorplatz.engagement.erinnerung.tage:90}") int vorlaufTage,
            @Value("${sponsorplatz.basis-url:http://localhost:8080}") String basisUrl) {
        return new EngagementErinnerungEinstellungen(vorlaufTage, basisUrl);
    }
}
