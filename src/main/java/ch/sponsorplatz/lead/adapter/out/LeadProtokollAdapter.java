package ch.sponsorplatz.lead.adapter.out;

import ch.sponsorplatz.audit.AuditAktion;
import ch.sponsorplatz.audit.AuditService;
import ch.sponsorplatz.lead.application.LeadProtokollPort;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class LeadProtokollAdapter implements LeadProtokollPort {

    private final AuditService auditService;

    public LeadProtokollAdapter(AuditService auditService) {
        this.auditService = auditService;
    }

    @Override
    public void kontaktWiderrufen(UUID leadId) {
        auditService.protokolliereInLaufenderTransaktion(
                AuditAktion.KONTAKT_WIDERRUFEN, "LEAD", null, leadId, "Lead", null);
    }
}
