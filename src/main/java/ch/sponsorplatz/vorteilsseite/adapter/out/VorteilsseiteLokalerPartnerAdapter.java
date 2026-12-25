package ch.sponsorplatz.vorteilsseite.adapter.out;

import ch.sponsorplatz.sponsorart.application.SponsorArtSpeicherPort;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteLokalerPartnerPort;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
public class VorteilsseiteLokalerPartnerAdapter implements VorteilsseiteLokalerPartnerPort {

    private final SponsorArtSpeicherPort sponsorArten;

    public VorteilsseiteLokalerPartnerAdapter(SponsorArtSpeicherPort sponsorArten) {
        this.sponsorArten = sponsorArten;
    }

    @Override
    public List<PartnerView> findeGeprueftePartner() {
        return sponsorArten.findeGepruefteLokalePartner().stream()
                .map(partner -> new PartnerView(partner.id(), partner.slug(), partner.name()))
                .toList();
    }

    @Override
    public Optional<PartnerView> findeGeprueftenPartner(UUID organisationId) {
        return sponsorArten.findeGeprueftenLokalenPartner(organisationId)
                .map(partner -> new PartnerView(partner.id(), partner.slug(), partner.name()));
    }
}
