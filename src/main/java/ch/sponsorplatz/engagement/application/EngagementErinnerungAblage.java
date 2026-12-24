package ch.sponsorplatz.engagement.application;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EngagementErinnerungAblage {

    List<EngagementErinnerung> findeFaellige(LocalDate heute, LocalDate spaetestens);

    boolean benachrichtigeEinmal(EngagementErinnerung engagement, String link, Instant zeitpunkt);

    Optional<UUID> reserviereMailVersand(UUID engagementId, UUID token, Instant jetzt, Instant reserviertBis);

    boolean markiereMailGesendet(UUID engagementId, UUID token, Instant zeitpunkt);

    void loeseMailReservierung(UUID engagementId, UUID token);
}
