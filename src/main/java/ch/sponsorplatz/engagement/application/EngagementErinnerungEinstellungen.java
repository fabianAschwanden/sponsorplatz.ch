package ch.sponsorplatz.engagement.application;

public record EngagementErinnerungEinstellungen(int vorlaufTage, String basisUrl) {

    public EngagementErinnerungEinstellungen {
        if (vorlaufTage < 0) {
            throw new IllegalArgumentException("Die Vorlaufzeit darf nicht negativ sein.");
        }
    }
}
