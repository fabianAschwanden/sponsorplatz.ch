package ch.sponsorplatz.engagement.application;

public interface EngagementErinnerungMailPort {

    void sendeErinnerung(EngagementErinnerung engagement, ErinnerungEmpfaenger empfaenger, String link);
}
