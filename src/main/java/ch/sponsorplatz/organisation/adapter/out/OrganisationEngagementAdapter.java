package ch.sponsorplatz.organisation.adapter.out;

import ch.sponsorplatz.organisation.EngagementLoeschVorschau;
import ch.sponsorplatz.organisation.OrganisationEngagementPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Component
public class OrganisationEngagementAdapter implements OrganisationEngagementPort {

    private final JdbcTemplate jdbc;
    private final Clock clock;

    public OrganisationEngagementAdapter(JdbcTemplate jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @Override
    public List<EngagementLoeschVorschau> findeFuerLoeschvorschau(UUID organisationId) {
        LocalDate heute = LocalDate.now(clock);
        return jdbc.query("""
                select id, status, laufzeit_von, laufzeit_bis
                  from engagement
                 where (verein_org_id = ? or sponsor_org_id = ?)
                   and (laufzeit_von is null or laufzeit_von <= ?)
                   and (laufzeit_bis is null or laufzeit_bis >= ?)
                 order by created_at desc
                """, (rs, row) -> new EngagementLoeschVorschau(
                rs.getObject("id", UUID.class),
                rs.getString("status"),
                rs.getObject("laufzeit_von", LocalDate.class),
                rs.getObject("laufzeit_bis", LocalDate.class)),
                organisationId, organisationId, heute, heute);
    }
}
