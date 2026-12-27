package ch.sponsorplatz.pilotanfrage.adapter.out;

import ch.sponsorplatz.pilotanfrage.application.PilotAnfrageAufbewahrungsfrist;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.beans.factory.annotation.Value;

import java.time.Clock;
import java.time.Period;

@Configuration
public class PilotAnfrageConfig {

    @Bean
    Clock pilotAnfrageClock() {
        return Clock.systemUTC();
    }

    @Bean
    PilotAnfrageAufbewahrungsfrist pilotAufbewahrungsfrist(
            @Value("${sponsorplatz.aufbewahrung.pilot-anfrage:P12M}") String frist) {
        return new PilotAnfrageAufbewahrungsfrist(Period.parse(frist));
    }
}
