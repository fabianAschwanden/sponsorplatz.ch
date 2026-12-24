package ch.sponsorplatz.benutzer.application;

import java.util.List;

public class KontoLoeschungLetzteEigentuemerschaftException extends IllegalStateException {

    private final List<OrganisationHinweis> organisationen;

    public KontoLoeschungLetzteEigentuemerschaftException(List<OrganisationHinweis> organisationen) {
        super("Übertrage zuerst die Eigentümerschaft oder verlange die Löschung der Organisation.");
        this.organisationen = List.copyOf(organisationen);
    }

    public List<OrganisationHinweis> organisationen() {
        return organisationen;
    }

    public record OrganisationHinweis(String name, String slug) {
    }
}
