package ch.sponsorplatz.lead.application;

import java.util.UUID;

public interface LeadProtokollPort {

    void kontaktWiderrufen(UUID leadId);

    void kontaktStatusGeaendert(UUID leadId);

    void abgelaufeneKontakteGeloescht(int anzahl);
}
