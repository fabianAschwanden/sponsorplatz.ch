package ch.sponsorplatz.lead.adapter.out.persistenz;

import ch.sponsorplatz.lead.application.LeadAblage;
import ch.sponsorplatz.lead.application.LeadCockpitAblage;
import ch.sponsorplatz.lead.application.LeadAgenturCockpitZeile;
import ch.sponsorplatz.lead.application.LeadCockpitZeile;
import ch.sponsorplatz.lead.application.LeadWiderrufDaten;
import ch.sponsorplatz.lead.application.LeadUebersicht;
import ch.sponsorplatz.lead.domain.Lead;
import ch.sponsorplatz.lead.domain.LeadStatusAenderung;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.PageRequest;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class LeadJpaAdapter implements LeadAblage, LeadCockpitAblage {

    private final LeadRepository leads;
    private final LeadEinwilligungRepository einwilligungen;

    public LeadJpaAdapter(LeadRepository leads, LeadEinwilligungRepository einwilligungen) {
        this.leads = leads;
        this.einwilligungen = einwilligungen;
    }

    @Override
    @Transactional
    public UUID speichere(Lead lead) {
        UUID einwilligungId = UUID.randomUUID();
        einwilligungen.save(new LeadEinwilligungEntity(einwilligungId, lead));
        leads.saveAndFlush(new LeadEntity(lead, einwilligungId));
        return lead.id();
    }

    @Override
    @Transactional(readOnly = true)
    public List<LeadUebersicht> findeFuerOrganisation(UUID organisationId) {
        return leads.findByBesitzendeOrganisationIdOrderByErstelltAmDesc(organisationId).stream()
                .map(LeadEntity::uebersicht)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<LeadCockpitZeile> findeKontaktzahlen(UUID sponsorId) {
        return leads.zaehleCockpitKontakte(sponsorId).stream()
                .map(LeadJpaAdapter::cockpitZeile)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<LeadCockpitZeile> summiereKontaktzahlen(UUID sponsorId) {
        return leads.summiereCockpitKontakte(sponsorId).stream()
                .findFirst()
                .map(zahlen -> new LeadCockpitZeile(
                        null, zahlen.getKontakte(), zahlen.getBeratungen(), zahlen.getKunden()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<LeadAgenturCockpitZeile> findeKontaktzahlenFuerAgenturen(List<UUID> agenturIds) {
        return leads.zaehleAgenturCockpitKontakte(agenturIds).stream()
                .map(zahlen -> new LeadAgenturCockpitZeile(
                        zahlen.getAgenturId(), zahlen.getKontakte(), zahlen.getBeratungen(), zahlen.getKunden()))
                .toList();
    }

    @Override
    @Transactional
    public Optional<LeadWiderrufDaten> findeUndSperreNachWiderrufsTokenHash(String tokenHash) {
        return leads.findeUndSperreNachWiderrufsTokenHash(tokenHash)
                .map(lead -> new LeadWiderrufDaten(lead.id(), lead.einwilligungId()));
    }

    @Override
    @Transactional
    public Optional<LeadStatusAenderung> findeUndSperreStatus(UUID organisationId, UUID leadId) {
        return leads.findeUndSperreStatus(organisationId, leadId).map(LeadEntity::statusAenderung);
    }

    @Override
    @Transactional
    public void speichereStatus(UUID leadId, LeadStatusAenderung status) {
        LeadEntity lead = leads.findById(leadId)
                .orElseThrow(() -> new IllegalStateException("Kontakt wurde während der Änderung entfernt."));
        lead.setzeStatus(status);
        leads.save(lead);
    }

    @Override
    @Transactional
    public int loescheAbgelaufeneKontakteVor(Instant stichtag, int stapelgroesse) {
        List<LeadEntity> abgelaufeneKontakte = leads.findeUndSperreAbgelaufeneKontakteVor(
                stichtag, PageRequest.of(0, stapelgroesse));
        if (abgelaufeneKontakte.isEmpty()) {
            return 0;
        }
        List<UUID> leadIds = abgelaufeneKontakte.stream().map(LeadEntity::id).toList();
        List<UUID> einwilligungsIds = abgelaufeneKontakte.stream().map(LeadEntity::einwilligungId).toList();
        leads.deleteAllByIdInBatch(leadIds);
        einwilligungen.deleteAllByIdInBatch(einwilligungsIds);
        return abgelaufeneKontakte.size();
    }

    @Override
    @Transactional
    public void loesche(LeadWiderrufDaten lead) {
        leads.deleteById(lead.leadId());
        leads.flush();
        einwilligungen.deleteById(lead.einwilligungId());
    }

    private static LeadCockpitZeile cockpitZeile(LeadRepository.CockpitKontaktProjektion projektion) {
        return new LeadCockpitZeile(
                projektion.getEngagementId(),
                projektion.getKontakte(),
                projektion.getBeratungen(),
                projektion.getKunden());
    }
}
