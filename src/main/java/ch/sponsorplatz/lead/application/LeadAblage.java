package ch.sponsorplatz.lead.application;

import ch.sponsorplatz.lead.domain.Lead;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LeadAblage {

    UUID speichere(Lead lead);

    List<LeadUebersicht> findeFuerOrganisation(UUID organisationId);

    Optional<LeadWiderrufDaten> findeUndSperreNachWiderrufsTokenHash(String tokenHash);

    void loesche(LeadWiderrufDaten lead);
}
