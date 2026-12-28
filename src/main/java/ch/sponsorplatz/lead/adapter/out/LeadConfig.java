package ch.sponsorplatz.lead.adapter.out;

import ch.sponsorplatz.lead.application.LeadAufbewahrungsfrist;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.Period;

@Configuration
public class LeadConfig {

    @Bean
    Clock leadClock() {
        return Clock.systemUTC();
    }

    @Bean
    LeadAufbewahrungsfrist leadAufbewahrungsfrist(
            @Value("${sponsorplatz.aufbewahrung.lead:P12M}") String frist) {
        return new LeadAufbewahrungsfrist(Period.parse(frist));
    }
}
