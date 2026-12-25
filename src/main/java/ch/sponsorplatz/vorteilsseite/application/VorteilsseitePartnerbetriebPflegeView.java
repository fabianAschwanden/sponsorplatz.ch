package ch.sponsorplatz.vorteilsseite.application;

import java.util.List;

public record VorteilsseitePartnerbetriebPflegeView(
        List<PartnerbetriebView> partnerbetriebe,
        List<VorteilsseiteLokalerPartnerPort.PartnerView> lokalePartner) {

    public VorteilsseitePartnerbetriebPflegeView {
        partnerbetriebe = List.copyOf(partnerbetriebe);
        lokalePartner = List.copyOf(lokalePartner);
    }
}
