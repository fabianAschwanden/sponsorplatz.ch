package ch.sponsorplatz.pilotanfrage.adapter.out;

import ch.sponsorplatz.audit.AuditAktion;
import ch.sponsorplatz.audit.AuditService;
import ch.sponsorplatz.pilotanfrage.application.PilotAnfrageProtokollPort;
import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrageStatus;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class PilotAnfrageProtokollAdapter implements PilotAnfrageProtokollPort {

    private final AuditService auditService;

    public PilotAnfrageProtokollAdapter(AuditService auditService) {
        this.auditService = auditService;
    }

    @Override
    public void protokolliere(
            UUID benutzerId, UUID anfrageId, PilotAnfrageStatus status,
            UUID organisationId, boolean bestehendeMarke) {
        String aktion = switch (status) {
            case ZUGESAGT -> AuditAktion.PILOT_ANFRAGE_ZUGESAGT;
            case ABGELEHNT -> AuditAktion.PILOT_ANFRAGE_ABGELEHNT;
            default -> throw new IllegalArgumentException("Dieser Pilot-Status ist kein Entscheid.");
        };
        String details = status == PilotAnfrageStatus.ZUGESAGT
                ? (bestehendeMarke ? "Zuordnung bestehende Marke organisation_id="
                        : "Organisation organisation_id=") + organisationId
                : status.name();
        auditService.protokolliereInLaufenderTransaktion(
                aktion, "PILOT_ANFRAGE", benutzerId, anfrageId, "PilotAnfrage", details);
    }
}
