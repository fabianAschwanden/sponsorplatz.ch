package ch.sponsorplatz.lead.adapter.out;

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
    Period leadAufbewahrungsfrist(@Value("${sponsorplatz.lead.aufbewahrung:P12M}") String frist) {
        return Period.parse(frist);
    }
}
