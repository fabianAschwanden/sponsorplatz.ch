package ch.sponsorplatz.engagement.adapter.out;

import ch.sponsorplatz.benachrichtigung.BenachrichtigungTyp;
import ch.sponsorplatz.benachrichtigung.NotificationService;
import ch.sponsorplatz.engagement.adapter.out.persistenz.EngagementBeteiligungRepository;
import ch.sponsorplatz.engagement.adapter.out.persistenz.EngagementRepository;
import ch.sponsorplatz.engagement.application.EngagementBeteiligungBenachrichtigungPort;
import ch.sponsorplatz.organisation.OrganisationRepository;
import org.springframework.context.MessageSource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Component
public class EngagementBeteiligungBenachrichtigungAdapter implements EngagementBeteiligungBenachrichtigungPort {

    private final NotificationService benachrichtigungen;
    private final EngagementBeteiligungRepository beteiligungen;
    private final EngagementRepository engagements;
    private final OrganisationRepository organisationen;
    private final MessageSource texte;

    public EngagementBeteiligungBenachrichtigungAdapter(
            NotificationService benachrichtigungen,
            EngagementBeteiligungRepository beteiligungen,
            EngagementRepository engagements,
            OrganisationRepository organisationen,
            MessageSource texte) {
        this.benachrichtigungen = benachrichtigungen;
        this.beteiligungen = beteiligungen;
        this.engagements = engagements;
        this.organisationen = organisationen;
        this.texte = texte;
    }

    @Override
    @Transactional(readOnly = true)
    public void meldeEinladung(UUID beteiligungId, UUID sponsorId) {
        UUID engagementId = beteiligungen.findeEngagementId(beteiligungId)
                .orElseThrow(() -> new IllegalStateException("Die Einladung wurde nicht gefunden."));
        sendeAnOrganisation(
                sponsorId,
                "/organisationen/%s/engagements/%s".formatted(slug(sponsorId), engagementId),
                "engagement.beteiligung.benachrichtigung.einladung");
    }

    @Override
    @Transactional(readOnly = true)
    public void meldeEntscheid(UUID beteiligungId, UUID vereinId, boolean zugesagt) {
        UUID engagementId = beteiligungen.findeEngagementId(beteiligungId)
                .orElseThrow(() -> new IllegalStateException("Die Einladung wurde nicht gefunden."));
        sendeAnOrganisation(
                vereinId,
                "/organisationen/%s/engagements/%s".formatted(slug(vereinId), engagementId),
                zugesagt
                        ? "engagement.beteiligung.benachrichtigung.zusage"
                        : "engagement.beteiligung.benachrichtigung.absage");
    }

    private void sendeAnOrganisation(UUID organisationId, String link, String schluessel) {
        List<Object[]> mitglieder = engagements.findeBearbeitungsberechtigteMitgliederInHierarchie(organisationId);
        for (Object[] mitglied : mitglieder) {
            UUID benutzerId = (UUID) mitglied[0];
            String sprache = (String) mitglied[2];
            Locale locale = locale(sprache);
            benachrichtigungen.benachrichtige(
                    benutzerId,
                    BenachrichtigungTyp.SYSTEM,
                    texte.getMessage(schluessel + ".titel", null, locale),
                    texte.getMessage(schluessel + ".text", null, locale),
                    link);
        }
    }

    private String slug(UUID organisationId) {
        return organisationen.findById(organisationId)
                .orElseThrow(() -> new IllegalStateException("Die Organisation der Einladung fehlt."))
                .getSlug();
    }

    private static Locale locale(String sprache) {
        if (sprache == null) {
            return Locale.forLanguageTag("de-CH");
        }
        return switch (sprache.replace('_', '-').toLowerCase(Locale.ROOT)) {
            case "fr", "fr-ch" -> Locale.forLanguageTag("fr-CH");
            case "it", "it-ch" -> Locale.forLanguageTag("it-CH");
            case "en" -> Locale.ENGLISH;
            default -> Locale.forLanguageTag("de-CH");
        };
    }
}
