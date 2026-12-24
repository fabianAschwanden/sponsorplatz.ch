package ch.sponsorplatz.engagement.adapter.out;

import ch.sponsorplatz.engagement.application.EngagementGegenleistungQuelle;
import ch.sponsorplatz.engagement.domain.EngagementGegenleistung;
import ch.sponsorplatz.gegenleistung.application.GegenleistungPaketAnwendung;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
public class GegenleistungSnapshotAdapter implements EngagementGegenleistungQuelle {

    private final GegenleistungPaketAnwendung gegenleistungPaketAnwendung;

    public GegenleistungSnapshotAdapter(GegenleistungPaketAnwendung gegenleistungPaketAnwendung) {
        this.gegenleistungPaketAnwendung = gegenleistungPaketAnwendung;
    }

    @Override
    public List<EngagementGegenleistung> kopiereFuerPaket(UUID paketId) {
        return gegenleistungPaketAnwendung.findeNachPaket(paketId).stream()
                .map(g -> new EngagementGegenleistung(
                        g.typCode(), g.aktiv(), g.reichweitePersonen(), g.reichweiteText(),
                        g.verfuegbarkeit(), g.position()))
                .toList();
    }
}
