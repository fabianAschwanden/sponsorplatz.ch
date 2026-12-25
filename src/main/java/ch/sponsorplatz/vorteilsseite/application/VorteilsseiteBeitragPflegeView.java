package ch.sponsorplatz.vorteilsseite.application;

import java.util.List;

public record VorteilsseiteBeitragPflegeView(
        List<BeitragPflegeView> beitraege,
        List<BeitragFotoView> fotos) {

    public VorteilsseiteBeitragPflegeView {
        beitraege = List.copyOf(beitraege);
        fotos = List.copyOf(fotos);
    }
}
