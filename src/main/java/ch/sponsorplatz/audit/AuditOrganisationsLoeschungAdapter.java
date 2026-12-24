package ch.sponsorplatz.audit;

import ch.sponsorplatz.benutzer.KontoLoeschungRegel;
import ch.sponsorplatz.organisation.OrganisationLoeschungProtokollPort;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Component
public class AuditOrganisationsLoeschungAdapter implements OrganisationLoeschungProtokollPort {

    private static final String PLATZHALTER = "Gelöschte Organisation";

    private final AuditLogRepository auditLogs;
    private final AuditService auditService;

    public AuditOrganisationsLoeschungAdapter(AuditLogRepository auditLogs, AuditService auditService) {
        this.auditLogs = auditLogs;
        this.auditService = auditService;
    }

    @Override
    @Transactional
    public void pseudonymisiere(UUID organisationId, String organisationsName) {
        for (AuditLog eintrag : auditLogs.findeFuerOrganisationspseudonymisierung(
                organisationId, organisationsName)) {
            if (organisationId.equals(eintrag.getZielId())) {
                eintrag.setZielId(null);
                eintrag.setZielTyp(PLATZHALTER);
            }
            eintrag.setDetails(KontoLoeschungRegel.pseudonymisiere(
                    eintrag.getDetails(), organisationsName, null));
            auditLogs.save(eintrag);
        }
        auditService.protokolliereInLaufenderTransaktion(
                AuditAktion.GELOESCHT, "ORGANISATION", null, null,
                PLATZHALTER, "Organisationsdaten gelöscht.");
    }
}
