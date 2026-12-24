package ch.sponsorplatz.gegenleistung.adapter.out.persistenz;

import ch.sponsorplatz.gegenleistung.application.AktivierbarkeitsFilter;
import ch.sponsorplatz.gegenleistung.application.GegenleistungAblage;
import ch.sponsorplatz.gegenleistung.domain.Gegenleistung;
import ch.sponsorplatz.gegenleistung.domain.GegenleistungPaket;
import ch.sponsorplatz.gegenleistung.domain.GegenleistungTyp;
import jakarta.persistence.criteria.CommonAbstractCriteria;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Repository
public class GegenleistungJpaAdapter implements GegenleistungAblage, AktivierbarkeitsFilter {

    private final GegenleistungRepository gegenleistungen;
    private final GegenleistungTypRepository typen;

    public GegenleistungJpaAdapter(GegenleistungRepository gegenleistungen, GegenleistungTypRepository typen) {
        this.gegenleistungen = gegenleistungen;
        this.typen = typen;
    }

    @Override
    @Transactional(readOnly = true)
    public List<GegenleistungTyp> katalog() {
        return typen.findAllByOrderByPositionAsc().stream()
                .map(GegenleistungTypEntity::zuDomain)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Gegenleistung> findeNachPaket(UUID paketId) {
        return gegenleistungen.findeNachPaket(paketId).stream()
                .map(GegenleistungEntity::zuDomain)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, List<Gegenleistung>> findeAktiveNachPaketen(List<UUID> paketIds) {
        if (paketIds == null || paketIds.isEmpty()) {
            return Map.of();
        }
        return gegenleistungen.findeAktiveNachPaketen(paketIds).stream()
                .collect(Collectors.groupingBy(
                        GegenleistungEntity::getPaketId,
                        Collectors.mapping(GegenleistungEntity::zuDomain, Collectors.toList())));
    }

    @Override
    public Predicate hatAktiveGegenleistung(
            Expression<UUID> paketId, CommonAbstractCriteria abfrage, CriteriaBuilder cb) {
        Subquery<Integer> aktiveGegenleistung = abfrage.subquery(Integer.class);
        Root<GegenleistungEntity> gegenleistung = aktiveGegenleistung.from(GegenleistungEntity.class);
        aktiveGegenleistung.select(cb.literal(1))
                .where(
                        cb.equal(gegenleistung.get("paketId"), paketId),
                        cb.isTrue(gegenleistung.join("typ").get("aktiv")));
        // Entspricht der Domain-Regel GegenleistungPaket.berechneAktivierbarkeit: mindestens eine aktive Leistung.
        return cb.exists(aktiveGegenleistung);
    }

    @Override
    @Transactional
    public void ersetzeFuerPaket(GegenleistungPaket paket) {
        UUID paketId = paket.paketId();
        List<Gegenleistung> neueGegenleistungen = paket.gegenleistungen();
        gegenleistungen.loescheNachPaket(paketId);
        Map<String, GegenleistungTypEntity> typEntityNachCode = typen.findAllById(
                        neueGegenleistungen.stream().map(g -> g.typ().code()).distinct().toList())
                .stream()
                .collect(Collectors.toMap(GegenleistungTypEntity::getCode, Function.identity()));
        List<GegenleistungEntity> entities = neueGegenleistungen.stream()
                .map(gegenleistung -> new GegenleistungEntity(
                        paketId,
                        typEntityNachCode.get(gegenleistung.typ().code()),
                        gegenleistung))
                .toList();
        gegenleistungen.saveAll(entities);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, GegenleistungTyp> findeTypen() {
        return typen.findAllByOrderByPositionAsc().stream()
                .map(GegenleistungTypEntity::zuDomain)
                .collect(Collectors.toUnmodifiableMap(GegenleistungTyp::code, Function.identity()));
    }
}
