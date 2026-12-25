package ch.sponsorplatz.engagement.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class EngagementSchaufensterDienst {

    private static final int MAX_TEXTLAENGE = 280;

    private final EngagementSchaufensterAblage ablage;
    private final EngagementSchaufensterRegionPort regionen;

    public EngagementSchaufensterDienst(
            EngagementSchaufensterAblage ablage,
            EngagementSchaufensterRegionPort regionen) {
        this.ablage = ablage;
        this.regionen = regionen;
    }

    public Optional<EngagementSchaufensterAnsicht> findeRegion(String code) {
        return regionen.findeFreigeschalteteRegion(code).map(region ->
                new EngagementSchaufensterAnsicht(
                        region.name(),
                        ablage.findeFreigegebeneEngagements().stream()
                                .filter(engagement -> region.umfasst(engagement.vereinPostleitzahl()))
                                .toList()));
    }

    public Optional<EngagementSchaufensterPflegeAnsicht> findePflegeAnsicht(UUID engagementId) {
        return ablage.findePflegeAnsicht(engagementId);
    }

    @Transactional
    public boolean speichere(
            UUID engagementId,
            boolean freigegeben,
            String bringtVerein,
            String bringtSponsor,
            String bringtMitglieder) {
        pruefeTextlaenge(bringtVerein);
        pruefeTextlaenge(bringtSponsor);
        pruefeTextlaenge(bringtMitglieder);
        return ablage.speichere(
                engagementId, freigegeben, bringtVerein, bringtSponsor, bringtMitglieder);
    }

    private void pruefeTextlaenge(String text) {
        if (text != null && text.length() > MAX_TEXTLAENGE) {
            throw new IllegalArgumentException("Ein Schaufenster-Text darf höchstens 280 Zeichen enthalten.");
        }
    }
}
