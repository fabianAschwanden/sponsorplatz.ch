package ch.sponsorplatz.gegenleistung.application;

import jakarta.persistence.criteria.CommonAbstractCriteria;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;

import java.util.UUID;

public interface AktivierbarkeitsFilter {

    Predicate hatAktiveGegenleistung(
            Expression<UUID> paketId, CommonAbstractCriteria abfrage, CriteriaBuilder cb);
}
