package ch.sponsorplatz.engagement.adapter.out.persistenz;

import ch.sponsorplatz.engagement.application.EngagementBeteiligungSponsor;
import ch.sponsorplatz.engagement.application.EngagementBeteiligungSponsorPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class EngagementBeteiligungSponsorJpaAdapter implements EngagementBeteiligungSponsorPort {

    private final JdbcTemplate jdbc;

    public EngagementBeteiligungSponsorJpaAdapter(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(readOnly = true)
    public List<EngagementBeteiligungSponsor> findeGepruefteSponsoren() {
        return jdbc.query("""
                select o.id, o.name, o.slug
                  from sponsor_profil p
                  join organisation o on o.id = p.organisation_id
                 where p.sponsor_art is not null
                   and o.typ <> 'VEREIN'
                   and o.status in ('VERIFIED', 'ACTIVE')
                 order by o.name, o.id
                """, (rs, row) -> new EngagementBeteiligungSponsor(
                rs.getObject("id", UUID.class), rs.getString("name"), rs.getString("slug")));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<EngagementBeteiligungSponsor> findeGeprueftenSponsor(UUID sponsorId) {
        return jdbc.query("""
                select o.id, o.name, o.slug
                  from sponsor_profil p
                  join organisation o on o.id = p.organisation_id
                 where p.organisation_id = ?
                   and p.sponsor_art is not null
                   and o.typ <> 'VEREIN'
                   and o.status in ('VERIFIED', 'ACTIVE')
                """, (rs, row) -> new EngagementBeteiligungSponsor(
                rs.getObject("id", UUID.class), rs.getString("name"), rs.getString("slug")), sponsorId)
                .stream().findFirst();
    }
}
