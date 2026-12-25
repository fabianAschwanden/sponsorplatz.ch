package ch.sponsorplatz.engagement.adapter.out;

import ch.sponsorplatz.engagement.application.EngagementBeteiligungGegenleistungEingabe;
import ch.sponsorplatz.engagement.application.EngagementBeteiligungGegenleistungTyp;
import ch.sponsorplatz.engagement.application.EngagementBeteiligungKatalogPort;
import ch.sponsorplatz.engagement.domain.EngagementGegenleistung;
import ch.sponsorplatz.gegenleistung.application.GegenleistungPaketAnwendung;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class EngagementBeteiligungKatalogAdapter implements EngagementBeteiligungKatalogPort {

    private final GegenleistungPaketAnwendung katalog;

    public EngagementBeteiligungKatalogAdapter(GegenleistungPaketAnwendung katalog) {
        this.katalog = katalog;
    }

    @Override
    public List<EngagementBeteiligungGegenleistungTyp> katalog() {
        return katalog.katalog().stream()
                .filter(gegenleistung -> gegenleistung.aktiv())
                .map(gegenleistung -> new EngagementBeteiligungGegenleistungTyp(
                        gegenleistung.code(), gegenleistung.namensSchluessel()))
                .toList();
    }

    @Override
    public List<EngagementGegenleistung> kopiereAusKatalog(
            List<EngagementBeteiligungGegenleistungEingabe> eingaben) {
        if (eingaben == null || eingaben.isEmpty()) {
            return List.of();
        }
        Map<String, Boolean> aktiv = katalog.katalog().stream()
                .collect(Collectors.toMap(
                        gegenleistung -> gegenleistung.code(),
                        gegenleistung -> gegenleistung.aktiv(),
                        Boolean::logicalOr));
        HashSet<String> ausgewaehlt = new HashSet<>();
        return java.util.stream.IntStream.range(0, eingaben.size())
                .mapToObj(position -> {
                    EngagementBeteiligungGegenleistungEingabe eingabe = eingaben.get(position);
                    if (eingabe == null || !Boolean.TRUE.equals(aktiv.get(eingabe.typCode()))) {
                        throw new IllegalArgumentException("Eine ausgewählte Gegenleistung ist nicht verfügbar.");
                    }
                    if (!ausgewaehlt.add(eingabe.typCode())) {
                        throw new IllegalArgumentException("Eine Gegenleistung darf nur einmal ausgewählt werden.");
                    }
                    if (eingabe.reichweitePersonen() == null) {
                        throw new IllegalArgumentException("Die Reichweite muss angegeben werden.");
                    }
                    return new EngagementGegenleistung(
                            eingabe.typCode(), true, eingabe.reichweitePersonen(),
                            eingabe.reichweiteText(), eingabe.verfuegbarkeit(), position);
                })
                .toList();
    }
}
