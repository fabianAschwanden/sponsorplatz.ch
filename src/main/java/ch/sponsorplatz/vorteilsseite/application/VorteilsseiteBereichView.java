package ch.sponsorplatz.vorteilsseite.application;

import java.util.List;

public record VorteilsseiteBereichView(
        boolean partner,
        List<VorteilsseiteUebersichtView> seiten,
        List<VorteilsseiteVereinView> verbundeneVereine) {

    public VorteilsseiteBereichView {
        seiten = List.copyOf(seiten);
        verbundeneVereine = List.copyOf(verbundeneVereine);
    }
}
