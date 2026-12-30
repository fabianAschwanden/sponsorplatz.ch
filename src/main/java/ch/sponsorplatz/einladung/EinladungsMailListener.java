package ch.sponsorplatz.einladung;
import ch.sponsorplatz.shared.mail.MailVersand;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.util.HtmlUtils;

/**
 * Sendet die Einladungs-Mail erst nach dem erfolgreichen DB-Commit (H4-Fix).
 *
 * <p>Mail-Versand-Fehler werden geloggt aber nicht propagiert — die Tx ist zu
 * diesem Zeitpunkt schon commited; ein erneutes Throw würde nichts mehr rollback'n,
 * sondern nur einen Server-Error im (vom User bereits empfangenen) Response
 * verursachen. Bei Mail-Failure existiert die Einladung in der DB; ein späterer
 * manueller Re-Send ist möglich.</p>
 */
@Component
public class EinladungsMailListener {

    private static final Logger log = LoggerFactory.getLogger(EinladungsMailListener.class);

    private final MailVersand mailService;
    private final String basisUrl;

    public EinladungsMailListener(MailVersand mailService,
                                  @Value("${sponsorplatz.basis-url:http://localhost:8080}") String basisUrl) {
        this.mailService = mailService;
        this.basisUrl = basisUrl;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void aufEinladungErstellt(EinladungErstelltEvent event) {
        try {
            sendeMail(event);
        } catch (RuntimeException ex) {
            log.warn("Einladungs-Mail {} konnte nicht gesendet werden.", event.einladungId());
        }
    }

    private void sendeMail(EinladungErstelltEvent event) {
        String link = basisUrl + "/einladung/annehmen?token=" + event.token();
        String html = "<h2>Sie wurden eingeladen!</h2>" +
                "<p>" + HtmlUtils.htmlEscape(event.eingeladenVonName())
                + " hat dich eingeladen, Mitglied von <strong>"
                + HtmlUtils.htmlEscape(event.orgName()) + "</strong> zu werden.</p>" +
                "<p><a href=\"" + link + "\">Einladung annehmen</a></p>" +
                "<p>Der Link ist 7 Tage gültig.</p>";
        mailService.sendeHtml(event.empfaengerEmail(),
                "Sponsorplatz — Einladung zu " + event.orgName(), html);
    }
}
