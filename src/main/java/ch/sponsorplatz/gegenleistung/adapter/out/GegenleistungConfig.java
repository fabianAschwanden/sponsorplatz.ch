package ch.sponsorplatz.gegenleistung.adapter.out;

import ch.sponsorplatz.gegenleistung.application.GegenleistungAblage;
import ch.sponsorplatz.gegenleistung.application.GegenleistungPaketAnwendung;
import ch.sponsorplatz.gegenleistung.application.GegenleistungService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class GegenleistungConfig {

    @Bean
    GegenleistungPaketAnwendung gegenleistungPaketAnwendung(GegenleistungAblage ablage) {
        return new GegenleistungService(ablage);
    }
}
