package ch.sponsorplatz.audit;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Period;
import java.time.ZoneOffset;

@Service
public class AuditAufbewahrungService {

    private static final int STAPELGROESSE = 500;

    private final AuditLogRepository repository;
    private final Clock clock;
    private final Period frist;

    public AuditAufbewahrungService(
            AuditLogRepository repository,
            @Qualifier("clock") Clock clock,
            @Value("${sponsorplatz.aufbewahrung.audit:P12M}") String frist) {
        this.repository = repository;
        this.clock = clock;
        this.frist = Period.parse(frist);
    }

    @Transactional
    public int bereinigeAbgelaufeneEintraege() {
        if (frist.isZero() || frist.isNegative()) {
            throw new IllegalArgumentException("Die Aufbewahrungsfrist muss positiv sein.");
        }
        var stichtag = clock.instant().atZone(ZoneOffset.UTC).minus(frist).toInstant();
        int gesamt = 0;
        int stapelgroesse;
        do {
            var stapel = repository.findByZeitpunktBeforeOrderByZeitpunktAsc(
                    stichtag, PageRequest.of(0, STAPELGROESSE));
            stapelgroesse = stapel.size();
            repository.deleteAllInBatch(stapel);
            gesamt += stapelgroesse;
        } while (stapelgroesse == STAPELGROESSE);
        return gesamt;
    }
}
