package ch.sponsorplatz.organisation;

public class OrganisationsLoeschauftragBereitsOffenException extends IllegalStateException {

    public OrganisationsLoeschauftragBereitsOffenException() {
        super("Für diese Organisation liegt bereits ein offener Löschauftrag vor.");
    }
}
