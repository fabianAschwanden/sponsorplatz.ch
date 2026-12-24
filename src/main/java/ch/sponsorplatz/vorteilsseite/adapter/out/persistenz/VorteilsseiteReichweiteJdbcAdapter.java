package ch.sponsorplatz.vorteilsseite.adapter.out.persistenz;

import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteReichweiteEintrag;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteReichweitePort;
import ch.sponsorplatz.vorteilsseite.domain.ReichweiteArt;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Repository
public class VorteilsseiteReichweiteJdbcAdapter implements VorteilsseiteReichweitePort {

    private static final String POSTGRES_UPSERT = """
            INSERT INTO reichweite_tag (vorteilsseite_id, tag, art, anzahl)
            VALUES (?, ?, ?, 1)
            ON CONFLICT (vorteilsseite_id, tag, art)
            DO UPDATE SET anzahl = reichweite_tag.anzahl + 1
            """;
    private static final String H2_UPSERT = """
            MERGE INTO reichweite_tag AS ziel
            USING (VALUES (?, ?, ?, 1)) AS eingabe (vorteilsseite_id, tag, art, anzahl)
            ON ziel.vorteilsseite_id = eingabe.vorteilsseite_id
                AND ziel.tag = eingabe.tag
                AND ziel.art = eingabe.art
            WHEN MATCHED THEN UPDATE SET anzahl = ziel.anzahl + 1
            WHEN NOT MATCHED THEN INSERT (vorteilsseite_id, tag, art, anzahl)
                VALUES (eingabe.vorteilsseite_id, eingabe.tag, eingabe.art, eingabe.anzahl)
            """;

    private final JdbcTemplate jdbc;
    private final String upsert;

    public VorteilsseiteReichweiteJdbcAdapter(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
        String datenbank = jdbc.execute(
                (ConnectionCallback<String>) verbindung -> verbindung.getMetaData().getDatabaseProductName());
        if ("PostgreSQL".equalsIgnoreCase(datenbank)) {
            upsert = POSTGRES_UPSERT;
        } else if ("H2".equalsIgnoreCase(datenbank)) {
            upsert = H2_UPSERT;
        } else {
            throw new IllegalStateException("Die Datenbank unterstützt keine atomare Reichweitenzählung.");
        }
    }

    @Override
    @Transactional
    public void zaehle(UUID vorteilsseiteId, LocalDate tag, ReichweiteArt art) {
        jdbc.update(upsert, vorteilsseiteId, Date.valueOf(tag), art.name());
    }

    @Override
    @Transactional(readOnly = true)
    public List<VorteilsseiteReichweiteEintrag> findeFuerSeiteZwischen(
            UUID vorteilsseiteId, LocalDate von, LocalDate bis) {
        return jdbc.query("""
                SELECT tag, art, anzahl
                FROM reichweite_tag
                WHERE vorteilsseite_id = ? AND tag BETWEEN ? AND ?
                ORDER BY tag, art
                """,
                (result, zeilennummer) -> new VorteilsseiteReichweiteEintrag(
                        result.getDate("tag").toLocalDate(),
                        ReichweiteArt.valueOf(result.getString("art")),
                        result.getLong("anzahl")),
                vorteilsseiteId,
                Date.valueOf(von),
                Date.valueOf(bis));
    }

}
