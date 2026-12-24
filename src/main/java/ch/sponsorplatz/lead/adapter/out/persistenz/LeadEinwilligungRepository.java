package ch.sponsorplatz.lead.adapter.out.persistenz;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface LeadEinwilligungRepository extends JpaRepository<LeadEinwilligungEntity, UUID> {
}
