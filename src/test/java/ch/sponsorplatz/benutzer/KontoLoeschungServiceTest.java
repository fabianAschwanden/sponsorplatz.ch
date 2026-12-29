package ch.sponsorplatz.benutzer;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class KontoLoeschungServiceTest {

    @Test
    @DisplayName("SSO-43: Sitzungsabschluss nach Transaktions-Commit")
    void beendetSitzungenErstNachCommit() {
        AppUserRepository benutzer = mock(AppUserRepository.class);
        FederierteIdentitaetRepository identitaeten = mock(FederierteIdentitaetRepository.class);
        PasswordEncoder passwortEncoder = mock(PasswordEncoder.class);
        KontoSitzungsService kontoSitzungsService = mock(KontoSitzungsService.class);
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        UUID userId = UUID.randomUUID();
        AppUser user = new AppUser();
        user.setId(userId);
        user.setEmail("konto@example.test");
        user.setPasswortHash("alter-hash");

        when(benutzer.findById(userId)).thenReturn(Optional.of(user));
        when(passwortEncoder.matches("passwort", "alter-hash")).thenReturn(true);
        when(passwortEncoder.encode(anyString())).thenReturn("neuer-hash");
        when(identitaeten.findByUserId(userId)).thenReturn(List.of());
        KontoLoeschungService service = new KontoLoeschungService(
                benutzer, identitaeten, passwortEncoder, kontoSitzungsService, jdbcTemplate, List.of());

        TransactionSynchronizationManager.initSynchronization();
        try {
            service.loescheKonto(userId, "passwort", null);

            verify(kontoSitzungsService, never()).beendeOffeneSitzungen(anyString());
            TransactionSynchronizationManager.getSynchronizations()
                    .forEach(TransactionSynchronization::afterCommit);
            verify(kontoSitzungsService).beendeOffeneSitzungen("konto@example.test");
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }
}
