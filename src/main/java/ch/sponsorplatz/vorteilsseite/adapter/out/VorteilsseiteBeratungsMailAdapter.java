package ch.sponsorplatz.vorteilsseite.adapter.out;

import ch.sponsorplatz.benutzer.AppUser;
import ch.sponsorplatz.organisation.Mitgliedschaft;
import ch.sponsorplatz.organisation.MitgliedschaftRepository;
import ch.sponsorplatz.organisation.Rolle;
import ch.sponsorplatz.shared.mail.MailVersand;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteBeratungEreignis;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteBeratungsBenachrichtigungPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.MessageSource;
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
    private final MessageSource nachrichten;
    private final String basisUrl;

    public VorteilsseiteBeratungsMailAdapter(
            MitgliedschaftRepository mitgliedschaften,
            MailVersand mailVersand,
            MessageSource nachrichten,
            @Value("${sponsorplatz.basis-url:http://localhost:8080}") String basisUrl) {
        this.mitgliedschaften = mitgliedschaften;
        this.mailVersand = mailVersand;
        this.nachrichten = nachrichten;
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
        String betreff = nachricht("vorteilsseite.beratung.mail.agentur.betreff", ereignis.vereinName(), locale);
        String text = nachricht("vorteilsseite.beratung.mail.agentur.text",
                ereignis.vereinName(), kontaktliste, locale);
        try {
            mailVersand.sendePlain(benutzer.getEmail(), betreff, text);
        } catch (RuntimeException ex) {
            log.warn("Benachrichtigung für Beratungsanfrage {} fehlgeschlagen ({}).",
                    ereignis.leadId(), ex.getClass().getSimpleName());
        }
    }

    private void sendeBestaetigung(VorteilsseiteBeratungEreignis ereignis, String email) {
        String link = URI.create(basisUrl)
                .resolve("/widerruf/" + ereignis.widerrufsToken())
                .toASCIIString();
        String betreff = nachricht(
                "vorteilsseite.beratung.mail.mitglied.betreff", Locale.forLanguageTag("de-CH"));
        String text = nachricht(
                "vorteilsseite.beratung.mail.mitglied.text", ereignis.vereinName(), link,
                Locale.forLanguageTag("de-CH"));
        try {
            mailVersand.sendePlain(email, betreff, text);
        } catch (RuntimeException ex) {
            log.warn("Bestätigung für Beratungsanfrage {} fehlgeschlagen ({}).",
                    ereignis.leadId(), ex.getClass().getSimpleName());
        }
    }

    private String nachricht(String schluessel, Object argument, Locale locale) {
        return nachrichten.getMessage(schluessel, new Object[]{argument}, locale);
    }

    private String nachricht(String schluessel, Locale locale) {
        return nachrichten.getMessage(schluessel, null, locale);
    }

    private String nachricht(String schluessel, Object ersterWert, Object zweiterWert, Locale locale) {
        return nachrichten.getMessage(schluessel, new Object[]{ersterWert, zweiterWert}, locale);
    }
}
