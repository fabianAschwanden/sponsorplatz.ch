package ch.sponsorplatz.lead.adapter.out;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
public class LeadConfig {

    @Bean
    Clock leadClock() {
        return Clock.systemUTC();
    }
}
