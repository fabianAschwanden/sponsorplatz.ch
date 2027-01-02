package ch.sponsorplatz.vorteilsseite.adapter.out;

import ch.sponsorplatz.benutzer.AppUser;
import ch.sponsorplatz.organisation.Mitgliedschaft;
import ch.sponsorplatz.organisation.MitgliedschaftRepository;
import ch.sponsorplatz.organisation.Rolle;
import ch.sponsorplatz.shared.mail.MailVersand;
import ch.sponsorplatz.shared.mail.MailNachricht;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteBeratungEreignis;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteBeratungsBenachrichtigungPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

@Component
public class VorteilsseiteBeratungsMailAdapter implements VorteilsseiteBeratungsBenachrichtigungPort {

    private static final Logger log = LoggerFactory.getLogger(VorteilsseiteBeratungsMailAdapter.class);
    private static final List<Rolle> BEARBEITUNGSRECHTE = List.of(Rolle.ORG_OWNER, Rolle.ORG_EDITOR);

    private final MitgliedschaftRepository mitgliedschaften;
    private final MailVersand mailVersand;
    private final String basisUrl;

    public VorteilsseiteBeratungsMailAdapter(
            MitgliedschaftRepository mitgliedschaften,
            MailVersand mailVersand,
            @Value("${sponsorplatz.basis-url:http://localhost:8080}") String basisUrl) {
        this.mitgliedschaften = mitgliedschaften;
        this.mailVersand = mailVersand;
        this.basisUrl = basisUrl;
    }

    @Override
    public void benachrichtige(VorteilsseiteBeratungEreignis ereignis) {
        String kontaktliste = URI.create(basisUrl)
                .resolve("/organisationen/" + ereignis.partnerSlug() + "/kontakte")
                .toASCIIString();
        for (Mitgliedschaft mitgliedschaft : mitgliedschaften.findByOrgId(ereignis.partnerId())) {
            if (!BEARBEITUNGSRECHTE.contains(mitgliedschaft.getRolle())) {
                continue;
            }
            AppUser benutzer = mitgliedschaft.getUser();
            if (!benutzer.isAktiv()) {
                continue;
            }
            sendeAgenturMail(ereignis, kontaktliste, benutzer);
        }
        if (ereignis.email() != null && !ereignis.email().isBlank()) {
            sendeBestaetigung(ereignis, ereignis.email());
        }
    }

    private void sendeAgenturMail(VorteilsseiteBeratungEreignis ereignis, String kontaktliste, AppUser benutzer) {
        String sprache = Objects.requireNonNullElse(benutzer.getSprache(), "de_CH");
        Locale locale = Locale.forLanguageTag(sprache.replace('_', '-'));
        MailNachricht mail = MailNachricht.mitArgumenten(
                "vorteilsseite.beratung.mail.agentur.betreff",
                List.of(ereignis.vereinName()),
                "vorteilsseite.beratung.mail.agentur.text",
                List.of(ereignis.vereinName()),
                locale)
                .mitAktion("mail.action.kontakte", kontaktliste);
        try {
            mailVersand.sende(benutzer.getEmail(), mail);
        } catch (RuntimeException ex) {
            log.warn("Benachrichtigung für Beratungsanfrage {} fehlgeschlagen ({}).",
                    ereignis.leadId(), ex.getClass().getSimpleName());
        }
    }

    private void sendeBestaetigung(VorteilsseiteBeratungEreignis ereignis, String email) {
        String link = URI.create(basisUrl)
                .resolve("/widerruf/" + ereignis.widerrufsToken())
                .toASCIIString();
        Locale locale = Locale.forLanguageTag("de-CH");
        MailNachricht mail = MailNachricht.mitArgumenten(
                "vorteilsseite.beratung.mail.mitglied.betreff",
                List.of(),
                "vorteilsseite.beratung.mail.mitglied.text",
                List.of(ereignis.vereinName()),
                locale)
                .mitAktion("mail.action.widerruf", link);
        try {
            mailVersand.sende(email, mail);
        } catch (RuntimeException ex) {
            log.warn("Bestätigung für Beratungsanfrage {} fehlgeschlagen ({}).",
                    ereignis.leadId(), ex.getClass().getSimpleName());
        }
    }

}
