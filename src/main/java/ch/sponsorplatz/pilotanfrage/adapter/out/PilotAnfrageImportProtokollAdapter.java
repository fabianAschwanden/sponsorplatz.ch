package ch.sponsorplatz.pilotanfrage.adapter.out;

import ch.sponsorplatz.audit.AuditAktion;
import ch.sponsorplatz.audit.AuditService;
import ch.sponsorplatz.pilotanfrage.application.PilotAnfrageImportProtokollPort;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
public class PilotAnfrageImportProtokollAdapter implements PilotAnfrageImportProtokollPort {

    private final AuditService auditService;

    public PilotAnfrageImportProtokollAdapter(AuditService auditService) {
        this.auditService = auditService;
    }

    @Override
    public void protokolliere(
            UUID benutzerId,
            int uebernommen,
            int bereitsVorhanden,
            int fehlerAusgelassen,
            int quellstatusGeaendert,
            List<String> quellIds) {
        String details = "HOSTPOINT uebernommen=" + uebernommen
                + " doppelt=" + bereitsVorhanden
                + " fehlerAusgelassen=" + fehlerAusgelassen
                + " statusGeaendert=" + quellstatusGeaendert
                + " quellIds=" + quellIds;
        auditService.protokolliereInLaufenderTransaktion(
                AuditAktion.PILOT_ANFRAGEN_IMPORTIERT,
                "PILOT_ANFRAGE",
                benutzerId,
                null,
                "PilotAnfrageImport",
                details);
    }
}
