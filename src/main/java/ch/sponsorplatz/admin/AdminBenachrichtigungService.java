package ch.sponsorplatz.admin;

import ch.sponsorplatz.benachrichtigung.BenachrichtigungTyp;
import ch.sponsorplatz.benachrichtigung.NotificationService;
import ch.sponsorplatz.benutzer.AppUser;
import ch.sponsorplatz.benutzer.AppUserRepository;
import ch.sponsorplatz.benutzer.PlatformRolle;
import ch.sponsorplatz.organisation.NeueOrgRegistrierungEvent;
import ch.sponsorplatz.organisation.OrgTyp;
import ch.sponsorplatz.organisation.Organisation;
import ch.sponsorplatz.shared.mail.MailVersand;
import ch.sponsorplatz.shared.mail.MailNachricht;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.context.MessageSource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.beans.factory.annotation.Value;

import java.util.List;
import java.util.Locale;

/**
 * Pusht Admin-relevante Events an alle {@link PlatformRolle#PLATFORM_ADMIN}-User
 * — gleichzeitig als In-App-Glocke (NotificationService) und als E-Mail
 * (MailVersand). Aktuell ein Event-Typ: neue Org-Registrierungen, damit die
 * Verifizierungs-Queue nicht aktiv überwacht werden muss.
 *
 * <p>Mail-Versand schlägt einzeln still fehl (WARN-Log), damit ein SMTP-Ausfall
 * weder die Registrierung blockiert noch andere Admins um die In-App-Notification
 * bringt.
 */
@Service
@Transactional
public class AdminBenachrichtigungService {

    private static final Logger log = LoggerFactory.getLogger(AdminBenachrichtigungService.class);

    private final AppUserRepository appUserRepository;
    private final NotificationService notificationService;
    private final MailVersand mailService;
    private final MessageSource messageSource;
    private final String basisUrl;

    public AdminBenachrichtigungService(AppUserRepository appUserRepository,
                                         NotificationService notificationService,
                                         MailVersand mailService,
                                         MessageSource messageSource,
                                         @Value("${sponsorplatz.basis-url:http://localhost:8080}") String basisUrl) {
        this.appUserRepository = appUserRepository;
        this.notificationService = notificationService;
        this.mailService = mailService;
        this.messageSource = messageSource;
        this.basisUrl = basisUrl;
    }

    /**
     * Benachrichtigt alle PLATFORM_ADMINs über eine frisch registrierte
     * (PENDING-)Organisation — In-App-Notification + E-Mail.
     *
     * <p>Wird via {@link NeueOrgRegistrierungEvent} aus dem {@code organisation}-
     * Paket angestossen — Spring-Events brechen die {@code organisation → admin}-
     * Direktreferenz (ARCH-06).
     */
    @EventListener
    public void onNeueOrgRegistrierung(NeueOrgRegistrierungEvent event) {
        benachrichtigeUeberNeueOrgRegistrierung(event.org());
    }

    void benachrichtigeUeberNeueOrgRegistrierung(Organisation org) {
        List<AppUser> admins = appUserRepository.findByPlatformRolle(PlatformRolle.PLATFORM_ADMIN);
        if (admins.isEmpty()) {
            log.warn("Keine PLATFORM_ADMIN-User vorhanden — Registrierung {} bleibt unbenachrichtigt",
                    org.getId());
            return;
        }

        String titel = titelFuer(org);
        String text = textFuer(org);
        String link = "/admin/verifizierungen";
        String typLabel = org.getTyp() == OrgTyp.VEREIN ? "Verein" : "Sponsor-Organisation";
        String typText = org.getTyp() == OrgTyp.VEREIN
                ? messageSource.getMessage("mail.admin.neue-org.verein", null, Locale.forLanguageTag("de-CH"))
                : messageSource.getMessage("mail.admin.neue-org.sponsor", null, Locale.forLanguageTag("de-CH"));
        MailNachricht mail = MailNachricht.mitArgumenten(
                "mail.admin.neue-org.betreff",
                List.of(typLabel, org.getName()),
                "mail.admin.neue-org.text",
                List.of(typText, org.getName()),
                Locale.forLanguageTag("de-CH"))
                .mitAktion("mail.action.admin", basisUrl + link);

        for (AppUser admin : admins) {
            notificationService.benachrichtige(admin.getId(),
                    BenachrichtigungTyp.NEUE_ORG_REGISTRIERT, titel, text, link);
            sendeMailStillSicher(admin, mail);
        }
    }

    private void sendeMailStillSicher(AppUser admin, MailNachricht nachricht) {
        try {
            mailService.sende(admin.getEmail(), nachricht);
        } catch (RuntimeException ex) {
            log.warn("Admin-Mail für Benutzer {} fehlgeschlagen ({})",
                    admin.getId(), ex.getClass().getSimpleName());
        }
    }

    private String titelFuer(Organisation org) {
        String typLabel = org.getTyp() == OrgTyp.VEREIN ? "Verein" : "Sponsor-Organisation";
        return "Neue " + typLabel + ": " + org.getName();
    }

    private String textFuer(Organisation org) {
        String typLabel = org.getTyp() == OrgTyp.VEREIN ? "Ein Verein" : "Eine Sponsor-Organisation";
        return typLabel + " hat sich registriert und wartet auf Verifizierung: "
                + org.getName() + ".";
    }
}
