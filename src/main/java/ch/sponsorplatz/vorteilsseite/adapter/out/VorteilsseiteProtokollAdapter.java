package ch.sponsorplatz.vorteilsseite.adapter.out;

import ch.sponsorplatz.audit.AuditService;
import ch.sponsorplatz.audit.AuditAktion;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteProtokollAktion;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteProtokollPort;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class VorteilsseiteProtokollAdapter implements VorteilsseiteProtokollPort {

    private final AuditService auditService;

    public VorteilsseiteProtokollAdapter(AuditService auditService) {
        this.auditService = auditService;
    }

    @Override
    public void protokolliere(
            UUID benutzerId, UUID seiteId, UUID vorteilId, VorteilsseiteProtokollAktion aktion) {
        String details = "aktion=" + aktion
                + (vorteilId == null ? "" : ", vorteil_id=" + vorteilId);
        auditService.protokolliereInLaufenderTransaktion(
                auditAktion(aktion), "VORTEILSSEITE", benutzerId, seiteId, "Vorteilsseite", details);
    }

    private static String auditAktion(VorteilsseiteProtokollAktion aktion) {
        return switch (aktion) {
            case SEITE_ANGELEGT -> AuditAktion.VORTEILSSEITE_ERSTELLT;
            case SEITENINHALT_GEAENDERT -> AuditAktion.VORTEILSSEITE_INHALT_GEAENDERT;
            case VORTEIL_ANGELEGT -> AuditAktion.VORTEIL_ANGELEGT;
            case VORTEIL_GEAENDERT -> AuditAktion.VORTEIL_GEAENDERT;
            case VORTEIL_ENTFERNT -> AuditAktion.VORTEIL_ENTFERNT;
            case VORTEIL_VERSCHOBEN -> AuditAktion.VORTEIL_VERSCHOBEN;
            case FREIGABE_VEREIN_ERTEILT -> AuditAktion.VORTEILSSEITE_FREIGABE_VEREIN_ERTEILT;
            case FREIGABE_PARTNER_ERTEILT -> AuditAktion.VORTEILSSEITE_FREIGABE_PARTNER_ERTEILT;
            case FREIGABE_VEREIN_ZURUECKGEZOGEN -> AuditAktion.VORTEILSSEITE_FREIGABE_VEREIN_ZURUECKGEZOGEN;
            case FREIGABE_PARTNER_ZURUECKGEZOGEN -> AuditAktion.VORTEILSSEITE_FREIGABE_PARTNER_ZURUECKGEZOGEN;
        };
    }
}
