package ch.sponsorplatz.lead.application;

import ch.sponsorplatz.lead.domain.Lead;
import ch.sponsorplatz.lead.domain.LeadEinwilligung;
import ch.sponsorplatz.lead.domain.LeadStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class LeadService implements LeadEingangPort {

    private final LeadAblage ablage;
    private final LeadOrganisationPort organisationen;
    private final LeadProtokollPort protokoll;
    private final LeadDrosselungPort drosselung;
    private final LeadFunktionPort funktion;
    private final LeadWiderrufsTokenPort token;
    private final LeadZeitPort zeit;

    public LeadService(
            LeadAblage ablage,
            LeadOrganisationPort organisationen,
            LeadProtokollPort protokoll,
            LeadDrosselungPort drosselung,
            LeadFunktionPort funktion,
            LeadWiderrufsTokenPort token,
            LeadZeitPort zeit) {
        this.ablage = ablage;
        this.organisationen = organisationen;
        this.protokoll = protokoll;
        this.drosselung = drosselung;
        this.funktion = funktion;
        this.token = token;
        this.zeit = zeit;
    }

    @Override
    @Transactional
    public LeadAnlageErgebnis legeKontaktAn(LeadEingabe eingabe, boolean einwilligung) {
        return legeKontaktAn(eingabe, einwilligung, LeadEinwilligung.beratungsanfrageWortlaut());
    }

    @Override
    @Transactional
    public LeadAnlageErgebnis legeKontaktAn(
            LeadEingabe eingabe, boolean einwilligung, String einwilligungsWortlaut) {
        pruefeFunktion();
        if (!einwilligung) {
            throw new IllegalArgumentException("Eine ausdrückliche Einwilligung ist erforderlich.");
        }
        Instant jetzt = zeit.jetzt();
        var widerrufsToken = token.erzeuge();
        var lead = new Lead(
                UUID.randomUUID(),
                eingabe.besitzendeOrganisationId(),
                eingabe.quelle(),
                eingabe.bezugArt(),
                eingabe.bezugId(),
                eingabe.vorname(),
                eingabe.nachname(),
                eingabe.telefon(),
                eingabe.email(),
                jetzt,
                widerrufsToken.hash(),
                LeadEinwilligung.beratungsanfrage(jetzt, einwilligungsWortlaut));
        UUID id = ablage.speichere(lead);
        return new LeadAnlageErgebnis(id, widerrufsToken.klartext());
    }

    @Transactional(readOnly = true)
    public List<LeadUebersicht> findeFuerOrganisation(String slug, String email) {
        return findeFuerOrganisation(slug, email, null);
    }

    @Transactional(readOnly = true)
    public List<LeadUebersicht> findeFuerOrganisation(String slug, String email, LeadStatus status) {
        pruefeFunktion();
        UUID organisationId = organisationen.findeIdNachSlug(slug)
                .orElseThrow(LeadZugriffVerweigertException::new);
        if (!organisationen.istDirektesMitglied(email, organisationId)) {
            throw new LeadZugriffVerweigertException();
        }
        var kontakte = ablage.findeFuerOrganisation(organisationId);
        if (status == null) {
            return kontakte;
        }
        return kontakte.stream().filter(kontakt -> kontakt.status() == status).toList();
    }

    @Transactional(readOnly = true)
    public boolean kannStatusAendern(String slug, String email) {
        pruefeFunktion();
        UUID organisationId = organisationen.findeIdNachSlug(slug)
                .orElseThrow(LeadZugriffVerweigertException::new);
        return organisationen.istMitgliedMitBearbeitungsrecht(email, organisationId);
    }

    @Transactional
    public void aktualisiereStatus(String slug, String email, UUID leadId, LeadStatus status) {
        pruefeFunktion();
        if (status == null) {
            throw new IllegalArgumentException("Ein Kontaktstatus ist erforderlich.");
        }
        UUID organisationId = organisationen.findeIdNachSlug(slug)
                .orElseThrow(LeadNichtGefundenException::new);
        if (!organisationen.istMitgliedMitBearbeitungsrecht(email, organisationId)) {
            throw new LeadNichtGefundenException();
        }
        var bisher = ablage.findeUndSperreStatus(organisationId, leadId)
                .orElseThrow(LeadNichtGefundenException::new);
        var neu = bisher.setze(status, zeit.jetzt());
        if (neu.equals(bisher)) {
            return;
        }
        ablage.speichereStatus(leadId, neu);
        protokoll.kontaktStatusGeaendert(leadId);
    }

    @Transactional
    public boolean widerrufe(String widerrufsToken, String clientAdresse) {
        pruefeFunktion();
        if (!drosselung.erlaubeWiderruf(clientAdresse)) {
            return false;
        }
        String hash = token.hashe(widerrufsToken == null ? "" : widerrufsToken);
        var lead = ablage.findeUndSperreNachWiderrufsTokenHash(hash);
        if (lead.isEmpty()) {
            return true;
        }
        LeadWiderrufDaten daten = lead.get();
        ablage.loesche(daten);
        protokoll.kontaktWiderrufen(daten.leadId());
        return true;
    }

    private void pruefeFunktion() {
        if (!funktion.istAktiv()) {
            throw new LeadFunktionDeaktiviertException();
        }
    }
}
