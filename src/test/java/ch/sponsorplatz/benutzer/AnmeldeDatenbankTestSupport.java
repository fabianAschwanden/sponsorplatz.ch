package ch.sponsorplatz.benutzer;

import ch.sponsorplatz.benutzer.oidc.SponsorplatzOidcUserService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
abstract class AnmeldeDatenbankTestSupport {

    @Autowired private AppUserRepository benutzer;
    @Autowired private FederierteIdentitaetRepository identitaeten;
    @Autowired private TotpService totpService;
    @Autowired private SponsorplatzOidcUserService oidcUserService;
    @Autowired private EntityManager entityManager;
    @Autowired private PlatformTransactionManager transactionManager;

    private final List<UUID> kontoIds = new ArrayList<>();

    @AfterEach
    void aufraeumen() {
        for (UUID id : kontoIds) {
            identitaeten.deleteAll(identitaeten.findByUserId(id));
            identitaeten.flush();
            benutzer.deleteById(id);
        }
        benutzer.flush();
        kontoIds.clear();
    }

    @Test
    @DisplayName("AUTH-2FA-S-27: Wiederherstellungscodes werden im Datenbankschritt verbraucht")
    void gleichzeitigVerbrauchterWiederherstellungscodeGiltEinmal() throws Exception {
        TotpService.BackupCodeBatch codes = totpService.generateBackupCodes();
        AppUser konto = neuesKonto();
        konto.setTotpSecret(totpService.generateSecret());
        konto.setTotpAktiviertAm(Instant.now());
        konto.setTotpBackupCodesHashed(codes.hashedJson());
        benutzer.saveAndFlush(konto);

        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch gelesen = new CountDownLatch(2);
        CountDownLatch freigabe = new CountDownLatch(1);
        TransactionTemplate transaktion = new TransactionTemplate(transactionManager);
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            List<Future<Integer>> verbraeuche = new ArrayList<>();
            for (int i = 0; i < 2; i++) {
                verbraeuche.add(pool.submit(() -> {
                    start.await();
                    return transaktion.execute(status -> {
                        AppUser snapshot = benutzer.findById(konto.getId()).orElseThrow();
                        TotpService.BackupCodeResult ergebnis = totpService.consumeBackupCode(
                                snapshot.getTotpBackupCodesHashed(), codes.codes().getFirst());
                        gelesen.countDown();
                        warten(freigabe);
                        return benutzer.verbraucheBackupCode(
                                konto.getId(), snapshot.getTotpBackupCodesHashed(), ergebnis.neuesJson());
                    });
                }));
            }
            start.countDown();
            assertThat(gelesen.await(10, TimeUnit.SECONDS)).isTrue();
            freigabe.countDown();
            assertThat(List.of(verbraeuche.get(0).get(), verbraeuche.get(1).get()))
                    .containsExactlyInAnyOrder(0, 1);
        }
        assertThat(TotpService.parseHashedCodes(benutzer.findById(konto.getId())
                .orElseThrow().getTotpBackupCodesHashed())).hasSize(9);
    }

    @Test
    @DisplayName("AUTH-2FA-S-28: Kontosperre und Codeverbrauch verwenden denselben Datenbankstand")
    void codeverbrauchNebenKontosperreLaesstKontosperreBestehen() throws Exception {
        AppUser konto = neuesKonto();
        konto.setTotpBackupCodesHashed("[\"alter-code\"]");
        benutzer.saveAndFlush(konto);

        CountDownLatch sperreGehalten = new CountDownLatch(1);
        CountDownLatch codeverbrauchStartet = new CountDownLatch(1);
        CountDownLatch freigabe = new CountDownLatch(1);
        TransactionTemplate transaktion = new TransactionTemplate(transactionManager);
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            Future<?> kontosperre = pool.submit(() -> transaktion.execute(status -> {
                AppUser gesperrt = benutzer.findById(konto.getId()).orElseThrow();
                gesperrt.setAktiv(false);
                benutzer.saveAndFlush(gesperrt);
                sperreGehalten.countDown();
                warten(freigabe);
                return null;
            }));
            assertThat(sperreGehalten.await(10, TimeUnit.SECONDS)).isTrue();

            Future<Integer> codeverbrauch = pool.submit(() -> transaktion.execute(status -> {
                codeverbrauchStartet.countDown();
                return benutzer.verbraucheBackupCode(konto.getId(), "[\"alter-code\"]", "[]");
            }));
            assertThat(codeverbrauchStartet.await(10, TimeUnit.SECONDS)).isTrue();
            try {
                assertThatThrownBy(() -> codeverbrauch.get(500, TimeUnit.MILLISECONDS))
                        .isInstanceOf(TimeoutException.class);
            } finally {
                freigabe.countDown();
            }
            kontosperre.get();
            assertThat(codeverbrauch.get()).isZero();
        }

        AppUser gespeichert = benutzer.findById(konto.getId()).orElseThrow();
        assertThat(gespeichert.isAktiv()).isFalse();
        assertThat(gespeichert.getTotpBackupCodesHashed()).isEqualTo("[\"alter-code\"]");
    }

    @Test
    @DisplayName("SSO-40: Firmenanmeldung verwendet Schreibsperre")
    void firmenanmeldungWartetAufDatenbanksperre() throws Exception {
        AppUser konto = neuesKonto();
        benutzer.saveAndFlush(konto);

        CountDownLatch sperreGehalten = new CountDownLatch(1);
        CountDownLatch anmeldungStartet = new CountDownLatch(1);
        CountDownLatch freigabe = new CountDownLatch(1);
        TransactionTemplate transaktion = new TransactionTemplate(transactionManager);
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            Future<?> kontosperre = pool.submit(() -> transaktion.execute(status -> {
                entityManager.find(AppUser.class, konto.getId(), LockModeType.PESSIMISTIC_WRITE);
                sperreGehalten.countDown();
                warten(freigabe);
                return null;
            }));
            assertThat(sperreGehalten.await(10, TimeUnit.SECONDS)).isTrue();

            Future<AppUser> anmeldung = pool.submit(() -> {
                anmeldungStartet.countDown();
                return oidcUserService.identifizierenOderAnlegen(
                        UUID.randomUUID().toString(), konto.getEmail(), "Beispiel", List.of(),
                        IdentityProvider.ENTRA_ID);
            });
            assertThat(anmeldungStartet.await(10, TimeUnit.SECONDS)).isTrue();
            try {
                assertThatThrownBy(() -> anmeldung.get(500, TimeUnit.MILLISECONDS))
                        .isInstanceOf(TimeoutException.class);
            } finally {
                freigabe.countDown();
            }
            kontosperre.get();
            assertThat(anmeldung.get().getId()).isEqualTo(konto.getId());
        }
        assertThat(identitaeten.findByUserId(konto.getId())).hasSize(1);
    }

    private AppUser neuesKonto() {
        AppUser konto = new AppUser();
        konto.setEmail("auth-db-" + UUID.randomUUID() + "@example.test");
        konto.setAnzeigename("Beispielkonto");
        konto.setPasswortHash(SponsorplatzOidcUserService.OIDC_ONLY_PASSWORT_MARKER);
        konto.setEmailVerifiziert(true);
        AppUser gespeichert = benutzer.saveAndFlush(konto);
        kontoIds.add(gespeichert.getId());
        return gespeichert;
    }

    private void warten(CountDownLatch latch) {
        try {
            if (!latch.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Die Testfreigabe wurde nicht rechtzeitig erteilt.");
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Der Datenbanktest wurde unterbrochen.", exception);
        }
    }
}
