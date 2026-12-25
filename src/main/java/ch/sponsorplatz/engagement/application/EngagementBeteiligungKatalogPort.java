package ch.sponsorplatz.engagement.application;

import ch.sponsorplatz.engagement.domain.EngagementGegenleistung;

import java.util.List;

public interface EngagementBeteiligungKatalogPort {

    List<EngagementBeteiligungGegenleistungTyp> katalog();

    List<EngagementGegenleistung> kopiereAusKatalog(
            List<EngagementBeteiligungGegenleistungEingabe> eingaben);
}
