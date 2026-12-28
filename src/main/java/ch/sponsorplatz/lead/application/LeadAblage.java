package ch.sponsorplatz.lead.application;

import ch.sponsorplatz.lead.domain.Lead;
import ch.sponsorplatz.lead.domain.LeadStatusAenderung;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LeadAblage {

    UUID speichere(Lead lead);

    List<LeadUebersicht> findeFuerOrganisation(UUID organisationId);

    Optional<LeadWiderrufDaten> findeUndSperreNachWiderrufsTokenHash(String tokenHash);

    Optional<LeadStatusAenderung> findeUndSperreStatus(UUID organisationId, UUID leadId);

    void speichereStatus(UUID leadId, LeadStatusAenderung status);

    int loescheAbgelaufeneKontakteVor(Instant stichtag, int stapelgroesse);

    void loesche(LeadWiderrufDaten lead);
}
