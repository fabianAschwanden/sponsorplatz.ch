package ch.sponsorplatz.lead.adapter.out.persistenz;

import ch.sponsorplatz.lead.application.LeadAblage;
import ch.sponsorplatz.lead.application.LeadWiderrufDaten;
import ch.sponsorplatz.lead.application.LeadUebersicht;
import ch.sponsorplatz.lead.domain.Lead;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class LeadJpaAdapter implements LeadAblage {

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
    @Transactional
    public Optional<LeadWiderrufDaten> findeUndSperreNachWiderrufsTokenHash(String tokenHash) {
        return leads.findeUndSperreNachWiderrufsTokenHash(tokenHash)
                .map(lead -> new LeadWiderrufDaten(lead.id(), lead.einwilligungId()));
    }

    @Override
    @Transactional
    public void loesche(LeadWiderrufDaten lead) {
        leads.deleteById(lead.leadId());
        leads.flush();
        einwilligungen.deleteById(lead.einwilligungId());
    }
}
