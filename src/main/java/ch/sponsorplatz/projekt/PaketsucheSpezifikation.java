package ch.sponsorplatz.projekt;

import ch.sponsorplatz.gegenleistung.application.AktivierbarkeitsFilter;
import ch.sponsorplatz.organisation.OrgStatus;
import ch.sponsorplatz.organisation.OrgTyp;
import ch.sponsorplatz.organisation.VereinsSportart;
import ch.sponsorplatz.projekt.SponsoringPaket;
import ch.sponsorplatz.projekt.Sichtbarkeit;
import ch.sponsorplatz.region.domain.PlzBereich;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

final class PaketsucheSpezifikation {

    private PaketsucheSpezifikation() {
    }

    static Specification<SponsoringPaket> mitFiltern(
            AktivierbarkeitsFilter aktivierbarkeitsFilter,
            List<PlzBereich> plzBereiche,
            Collection<String> postleitzahlen,
            VereinsSportart sportart,
            boolean nurAktivierbare,
            String freitext) {
        return (paket, abfrage, cb) -> {
            Join<SponsoringPaket, Projekt> projekt = paket.join("projekt", JoinType.INNER);
            Join<Projekt, ch.sponsorplatz.organisation.Organisation> verein =
                    projekt.join("org", JoinType.INNER);
            List<Predicate> bedingungen = new ArrayList<>();

            bedingungen.add(cb.isTrue(paket.get("aktiv")));
            bedingungen.add(cb.equal(projekt.get("sichtbarkeit"), Sichtbarkeit.OEFFENTLICH));
            bedingungen.add(verein.get("status").in(OrgStatus.SICHTBAR));
            bedingungen.add(cb.equal(verein.get("typ"), OrgTyp.VEREIN));

            if (plzBereiche.isEmpty()) {
                bedingungen.add(cb.disjunction());
            } else {
                List<Predicate> region = plzBereiche.stream()
                        .map(bereich -> cb.between(
                                verein.get("postleitzahl"),
                                "%04d".formatted(bereich.von()),
                                "%04d".formatted(bereich.bis())))
                        .toList();
                bedingungen.add(cb.or(region.toArray(Predicate[]::new)));
            }

            if (postleitzahlen != null && !postleitzahlen.isEmpty()) {
                bedingungen.add(verein.get("postleitzahl").in(postleitzahlen));
            }
            if (sportart != null) {
                bedingungen.add(cb.equal(verein.get("sportart"), sportart));
            }
            if (nurAktivierbare) {
                bedingungen.add(aktivierbarkeitsFilter.hatAktiveGegenleistung(
                        paket.get("id"), abfrage, cb));
            }
            if (freitext != null && !freitext.isBlank()) {
                for (String wort : freitext.split("\\s+")) {
                    String muster = "%" + escapeLike(wort.toLowerCase(Locale.ROOT)) + "%";
                    bedingungen.add(cb.or(
                            cb.like(cb.lower(paket.get("name")), muster, '\\'),
                            cb.like(cb.lower(paket.get("beschreibung")), muster, '\\'),
                            cb.like(cb.lower(projekt.get("name")), muster, '\\'),
                            cb.like(cb.lower(projekt.get("beschreibung")), muster, '\\'),
                            cb.like(cb.lower(verein.get("name")), muster, '\\')));
                }
            }
            return cb.and(bedingungen.toArray(Predicate[]::new));
        };
    }

    private static String escapeLike(String wert) {
        return wert.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
