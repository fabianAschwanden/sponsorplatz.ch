package ch.sponsorplatz.ops;
import ch.sponsorplatz.shared.mail.MailVersand;
import ch.sponsorplatz.shared.mail.MailNachricht;

import ch.sponsorplatz.ops.SystemSnapshotView.Cpu;
import ch.sponsorplatz.ops.SystemSnapshotView.DbPool;
import ch.sponsorplatz.ops.SystemSnapshotView.DbSize;
import ch.sponsorplatz.ops.SystemSnapshotView.Heap;
import ch.sponsorplatz.ops.SystemSnapshotView.Jvm;
import ch.sponsorplatz.ops.RecentErrorsAppender.RecentError;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests für {@link OpsAlertJob} — Schwellen-Check + Throttling.
 *
 * Test-IDs: OPS-04..07 in {@code docs/bestand/specs/TESTSTRATEGIE.md}.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class OpsAlertJobTest {

    @Mock private SystemSnapshotService snapshotService;
    @Mock private MailVersand mailService;

    private OpsAlertJob job;

    @BeforeEach
    void setUp() {
        // heapGrenze=80, cpuGrenze=80, errorGrenze=3, minPause=60min
        job = new OpsAlertJob(snapshotService, mailService, "https://example.test", 80.0, 80.0, 3, 60);
        when(mailService.effektiverTestEmpfaenger()).thenReturn("admin@example.ch");
    }

    @Test
    @DisplayName("OPS-04: Heap unter Grenze → keine Mail")
    void heapUnterGrenzeKeineMail() {
        when(snapshotService.snapshot(5)).thenReturn(snapshot(50.0, 10.0, 0));

        job.pruefeUndAlarmiere();

        verify(mailService, never()).sende(any(), any());
    }

    @Test
    @DisplayName("OPS-05: Heap über Grenze → Mail an Test-Empfänger mit Heap-Details")
    void heapUeberGrenzeMail() {
        when(snapshotService.snapshot(5)).thenReturn(snapshot(95.0, 10.0, 0));

        job.pruefeUndAlarmiere();

        org.mockito.ArgumentCaptor<MailNachricht> mail = org.mockito.ArgumentCaptor.forClass(MailNachricht.class);
        verify(mailService).sende(eq("admin@example.ch"), mail.capture());
        assertThat(mail.getValue().betreffSchluessel()).isEqualTo("mail.ops.heap.betreff");
        assertThat(mail.getValue().textSchluessel()).isEqualTo("mail.ops.heap.text");
        assertThat(mail.getValue().textArgumente().getFirst().toString()).contains("95");
    }

    @Test
    @DisplayName("OPS-06: Wiederholter Alert innerhalb min-pause → unterdrückt")
    void wiederholterAlertGedrosselt() {
        when(snapshotService.snapshot(5)).thenReturn(snapshot(95.0, 10.0, 0));

        job.pruefeUndAlarmiere();
        job.pruefeUndAlarmiere();

        verify(mailService, times(1)).sende(any(), any());
    }

    @Test
    @DisplayName("OPS-07: Neue Errors über Schwelle → Alert mit Error-Vorschau")
    void neueErrorsAlert() {
        // 1. Tick: 0 Errors — Baseline gesetzt
        when(snapshotService.snapshot(5)).thenReturn(snapshot(50.0, 10.0, 0));
        job.pruefeUndAlarmiere();

        // 2. Tick: 5 neue Errors → über Schwelle 3
        when(snapshotService.snapshot(5)).thenReturn(snapshot(50.0, 10.0, 5));
        job.pruefeUndAlarmiere();

        org.mockito.ArgumentCaptor<MailNachricht> mail = org.mockito.ArgumentCaptor.forClass(MailNachricht.class);
        verify(mailService).sende(eq("admin@example.ch"), mail.capture());
        assertThat(mail.getValue().betreffSchluessel()).isEqualTo("mail.ops.errors.betreff");
        assertThat(mail.getValue().textSchluessel()).isEqualTo("mail.ops.errors.text");
        assertThat(mail.getValue().textArgumente().getFirst()).isEqualTo(5);
        assertThat(mail.getValue().textArgumente().get(1).toString()).contains("[WARN] Beispiel-Fehler");
    }

    private SystemSnapshotView snapshot(double heapPct, double cpuPct, int errorTotal) {
        return new SystemSnapshotView(
                new Heap(100, 200, heapPct),
                new Cpu(cpuPct, cpuPct, 0.5),
                "00:01",
                LocalDateTime.now().minusMinutes(1),
                new DbPool(1, 2, 8, 0),
                new DbSize(true, 1024 * 1024),
                new Jvm("Test", "21", "VM", "1.0"),
                errorTotal == 0 ? List.of() : List.of(new RecentError(
                        LocalDateTime.now(), "WARN", "TestLogger", "test", "Beispiel-Fehler", "")),
                errorTotal,
                LocalDateTime.now()
        );
    }
}
