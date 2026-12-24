package ch.sponsorplatz.engagement.application;

import java.util.List;
import java.util.UUID;

public interface EngagementErinnerungEmpfaengerPort {

    List<ErinnerungEmpfaenger> findeBearbeitungsberechtigte(UUID sponsorId);
}
