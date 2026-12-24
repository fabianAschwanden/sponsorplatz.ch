package ch.sponsorplatz.audit;

import ch.sponsorplatz.benutzer.application.KontoLoeschungBeitrag;
import ch.sponsorplatz.benutzer.KontoLoeschungRegel;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Component
public class AuditKontoLoeschungAdapter implements KontoLoeschungBeitrag {

    private final AuditLogRepository auditLogs;
    private final AuditService auditService;

    public AuditKontoLoeschungAdapter(AuditLogRepository auditLogs, AuditService auditService) {
        this.auditLogs = auditLogs;
        this.auditService = auditService;
    }

    @Override
    @Transactional
    public void pseudonymisiere(UUID userId, String email, String anzeigename) {
        for (AuditLog eintrag : auditLogs.findeFuerKontopseudonymisierung(userId, email, anzeigename)) {
            if (userId.equals(eintrag.getBenutzerId())) {
                eintrag.setBenutzerId(null);
                eintrag.setBenutzerEmail(KontoLoeschungRegel.PLATZHALTER);
            } else if (email.equalsIgnoreCase(eintrag.getBenutzerEmail())) {
                eintrag.setBenutzerEmail(KontoLoeschungRegel.PLATZHALTER);
            }
            if (userId.equals(eintrag.getZielId())) {
                eintrag.setZielId(null);
                eintrag.setZielTyp(KontoLoeschungRegel.PLATZHALTER);
            }
            eintrag.setDetails(KontoLoeschungRegel.pseudonymisiere(
                    eintrag.getDetails(), anzeigename, email));
            auditLogs.save(eintrag);
        }
        auditService.protokolliereInLaufenderTransaktion(
                AuditAktion.GELOESCHT, "BENUTZER", null, null,
                KontoLoeschungRegel.PLATZHALTER, "Kontodaten gelöscht.");
    }
}
