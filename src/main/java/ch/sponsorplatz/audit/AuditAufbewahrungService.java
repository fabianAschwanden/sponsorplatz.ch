package ch.sponsorplatz.audit;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Period;
import java.time.ZoneOffset;

@Service
public class AuditAufbewahrungService {

    private static final int STAPELGROESSE = 500;

    private final AuditLogRepository repository;
    private final Clock clock;
    private final Period frist;
    private final TransactionTemplate transaktion;

    public AuditAufbewahrungService(
            AuditLogRepository repository,
            @Qualifier("clock") Clock clock,
            @Value("${sponsorplatz.aufbewahrung.audit:P12M}") String frist,
            PlatformTransactionManager transactionManager) {
        this.repository = repository;
        this.clock = clock;
        this.frist = Period.parse(frist);
        this.transaktion = new TransactionTemplate(transactionManager);
    }

    public int bereinigeAbgelaufeneEintraege() {
        if (frist.isZero() || frist.isNegative()) {
            throw new IllegalArgumentException("Die Aufbewahrungsfrist muss positiv sein.");
        }
        var stichtag = clock.instant().atZone(ZoneOffset.UTC).minus(frist).toInstant();
        int gesamt = 0;
        int stapelgroesse;
        do {
            Integer geloescht = transaktion.execute(status -> {
                var stapel = repository.findByZeitpunktBeforeOrderByZeitpunktAsc(
                        stichtag, PageRequest.of(0, STAPELGROESSE));
                repository.deleteAllInBatch(stapel);
                return stapel.size();
            });
            if (geloescht == null) {
                throw new IllegalStateException("Der Audit-Stapel wurde nicht verarbeitet.");
            }
            stapelgroesse = geloescht;
            gesamt += stapelgroesse;
        } while (stapelgroesse == STAPELGROESSE);
        return gesamt;
    }
}
