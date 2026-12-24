package ch.sponsorplatz.organisation;

public class OrganisationsLoeschauftragBereitsBearbeitetException extends IllegalStateException {

    public OrganisationsLoeschauftragBereitsBearbeitetException() {
        super("Dieser Löschauftrag wurde bereits bearbeitet.");
    }
}
