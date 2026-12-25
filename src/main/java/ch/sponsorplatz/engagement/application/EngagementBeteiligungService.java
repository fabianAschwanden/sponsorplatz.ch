package ch.sponsorplatz.engagement.application;

import ch.sponsorplatz.engagement.domain.Engagement;
import ch.sponsorplatz.engagement.domain.EngagementBeteiligung;
import ch.sponsorplatz.engagement.domain.EngagementBeteiligungStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class EngagementBeteiligungService {

    private final EngagementAblage engagements;
    private final EngagementBeteiligungAblage beteiligungen;
    private final EngagementBeteiligungSponsorPort sponsoren;
    private final EngagementBeteiligungRechtPort rechte;
    private final EngagementBeteiligungKatalogPort katalog;
    private final EngagementBeteiligungEreignisPort ereignisse;
    private final Clock clock;

    public EngagementBeteiligungService(
            EngagementAblage engagements,
            EngagementBeteiligungAblage beteiligungen,
            EngagementBeteiligungSponsorPort sponsoren,
            EngagementBeteiligungRechtPort rechte,
            EngagementBeteiligungKatalogPort katalog,
            EngagementBeteiligungEreignisPort ereignisse,
            Clock clock) {
        this.engagements = engagements;
        this.beteiligungen = beteiligungen;
        this.sponsoren = sponsoren;
        this.rechte = rechte;
        this.katalog = katalog;
        this.ereignisse = ereignisse;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<EngagementBeteiligungGegenleistungTyp> katalog() {
        return katalog.katalog();
    }

    @Transactional(readOnly = true)
    public List<EngagementBeteiligungSponsor> findeMoeglicheSponsoren(
            UUID engagementId, UUID vereinId, String email) {
        Engagement engagement = findeEngagement(engagementId);
        pruefeVereinsrecht(engagement, vereinId, email);
        return sponsoren.findeGepruefteSponsoren().stream()
                .filter(sponsor -> !sponsor.id().equals(engagement.sponsorId()))
                .filter(sponsor -> !beteiligungen.istSponsorBeteiligt(engagementId, sponsor.id()))
                .toList();
    }

    @Transactional(readOnly = true)
    public boolean istSichtbarFuerOrganisation(UUID engagementId, UUID organisationId) {
        Engagement engagement = engagements.findeDomainNachId(engagementId).orElse(null);
        if (engagement == null) {
            return false;
        }
        return engagement.vereinId().equals(organisationId)
                || engagement.sponsorId().equals(organisationId)
                || beteiligungen.findeNachEngagementUndSponsor(engagementId, organisationId)
                        .map(beteiligung -> beteiligung.status() != EngagementBeteiligungStatus.ABGELEHNT)
                        .orElse(false);
    }

    @Transactional(readOnly = true)
    public List<EngagementBeteiligungAnsicht> findeAnsichten(
            UUID engagementId, UUID betrachtendeOrganisationId, boolean verwaltung) {
        Engagement engagement = findeEngagement(engagementId);
        if (!verwaltung && !istSichtbarFuerOrganisation(engagementId, betrachtendeOrganisationId)) {
            throw new EngagementBeteiligungZugriffException(
                    "Das Engagement ist für diese Organisation nicht sichtbar.");
        }
        boolean verein = engagement.vereinId().equals(betrachtendeOrganisationId);
        return beteiligungen.findeAnsichtenNachEngagement(engagementId).stream()
                .filter(ansicht -> ansicht.status() != EngagementBeteiligungStatus.ABGELEHNT
                        || verwaltung || verein || ansicht.sponsorId().equals(betrachtendeOrganisationId))
                .filter(ansicht -> ansicht.status() != EngagementBeteiligungStatus.ANGEFRAGT
                        || verwaltung || verein || ansicht.sponsorId().equals(betrachtendeOrganisationId))
                .map(ansicht -> verwaltung || verein || ansicht.sponsorId().equals(betrachtendeOrganisationId)
                        ? ansicht : ansicht.ohneBetrag())
                .toList();
    }

    @Transactional
    public UUID ladeEin(
            UUID engagementId, UUID vereinId, String email, EngagementBeteiligungEingabe eingabe) {
        Engagement engagement = findeEngagement(engagementId);
        pruefeVereinsrecht(engagement, vereinId, email);
        if (eingabe == null || eingabe.sponsorId() == null) {
            throw new IllegalArgumentException("Bitte wählt einen Sponsor aus.");
        }
        EngagementBeteiligungSponsor sponsor = sponsoren.findeGeprueftenSponsor(eingabe.sponsorId())
                .orElseThrow(() -> new IllegalArgumentException("Der Sponsor ist nicht geprüft oder nicht verfügbar."));
        if (sponsor.id().equals(engagement.sponsorId()) || sponsor.id().equals(engagement.vereinId())) {
            throw new IllegalArgumentException("Dieser Sponsor kann nicht zusätzlich eingeladen werden.");
        }
        if (beteiligungen.istSponsorBeteiligt(engagementId, sponsor.id())) {
            throw new IllegalStateException("Dieser Sponsor wurde für das Engagement bereits eingeladen.");
        }
        Instant jetzt = Instant.now(clock);
        List<ch.sponsorplatz.engagement.domain.EngagementGegenleistung> snapshots =
                katalog.kopiereAusKatalog(eingabe.gegenleistungen());
        EngagementBeteiligung beteiligung = new EngagementBeteiligung(
                UUID.randomUUID(), engagementId, sponsor.id(), EngagementBeteiligungStatus.ANGEFRAGT,
                eingabe.betragChf(), jetzt, null, snapshots);
        beteiligungen.speichere(beteiligung);
        ereignisse.publiziere(new EngagementBeteiligungBenachrichtigungsereignis(
                EngagementBeteiligungBenachrichtigungsereignis.Art.EINLADUNG, beteiligung.id(), sponsor.id()));
        return beteiligung.id();
    }

    @Transactional
    public void zusagen(UUID engagementId, UUID beteiligungId, UUID sponsorId, String email) {
        entscheide(engagementId, beteiligungId, sponsorId, email, true);
    }

    @Transactional
    public void ablehnen(UUID engagementId, UUID beteiligungId, UUID sponsorId, String email) {
        entscheide(engagementId, beteiligungId, sponsorId, email, false);
    }

    private void entscheide(
            UUID engagementId, UUID beteiligungId, UUID sponsorId, String email, boolean zusage) {
        pruefeBearbeitungsrecht(sponsorId, email);
        EngagementBeteiligung beteiligung = beteiligungen.findeNachId(beteiligungId)
                .filter(vorhanden -> vorhanden.engagementId().equals(engagementId))
                .filter(vorhanden -> vorhanden.sponsorId().equals(sponsorId))
                .orElseThrow(() -> new EngagementBeteiligungZugriffException(
                        "Diese Einladung ist für eure Organisation nicht verfügbar."));
        Engagement engagement = findeEngagement(engagementId);
        if (beteiligung.status() != EngagementBeteiligungStatus.ANGEFRAGT) {
            throw new IllegalStateException("Diese Einladung wurde bereits beantwortet.");
        }
        Instant jetzt = Instant.now(clock);
        beteiligungen.aktualisiere(zusage ? beteiligung.zusagen(jetzt) : beteiligung.ablehnen(jetzt));
        ereignisse.publiziere(new EngagementBeteiligungBenachrichtigungsereignis(
                zusage
                        ? EngagementBeteiligungBenachrichtigungsereignis.Art.ZUSAGE
                        : EngagementBeteiligungBenachrichtigungsereignis.Art.ABSAGE,
                beteiligung.id(),
                engagement.vereinId()));
    }

    private Engagement findeEngagement(UUID engagementId) {
        return engagements.findeDomainNachId(engagementId)
                .orElseThrow(() -> new IllegalArgumentException("Das Engagement wurde nicht gefunden."));
    }

    private void pruefeVereinsrecht(Engagement engagement, UUID vereinId, String email) {
        pruefeBearbeitungsrecht(vereinId, email);
        if (!engagement.vereinId().equals(vereinId)) {
            throw new EngagementBeteiligungZugriffException("Nur der Verein kann weitere Sponsoren einladen.");
        }
    }

    private void pruefeBearbeitungsrecht(UUID organisationId, String email) {
        if (!rechte.kannBearbeiten(email, organisationId)) {
            throw new EngagementBeteiligungZugriffException("Ihr habt kein Bearbeitungsrecht für diese Organisation.");
        }
    }
}
