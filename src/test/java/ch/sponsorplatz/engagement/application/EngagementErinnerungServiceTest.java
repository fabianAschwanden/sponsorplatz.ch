package ch.sponsorplatz.engagement.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mail.MailSendException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EngagementErinnerungServiceTest {

    private static final Instant JETZT = Instant.parse("2026-12-24T11:00:00Z");
    private static final LocalDate HEUTE = LocalDate.of(2026, 12, 24);
    private static final UUID ENGAGEMENT_ID = UUID.randomUUID();
    private static final UUID SPONSOR_ID = UUID.randomUUID();
    private static final ErinnerungEmpfaenger ERSTER = new ErinnerungEmpfaenger(
            UUID.randomUUID(), "erster@example.test", "de_CH");
    private static final ErinnerungEmpfaenger ZWEITER = new ErinnerungEmpfaenger(
            UUID.randomUUID(), "zweiter@example.test", "fr_CH");
    private static final ErinnerungEmpfaenger DRITTER = new ErinnerungEmpfaenger(
            UUID.randomUUID(), "dritter@example.test", "it_CH");

    private EngagementErinnerungAblage ablage;
    private EngagementErinnerungEmpfaengerPort empfaengerPort;
    private EngagementErinnerungMailPort mailPort;
    private EngagementErinnerungService service;

    @BeforeEach
    void setUp() {
        ablage = mock(EngagementErinnerungAblage.class);
        empfaengerPort = mock(EngagementErinnerungEmpfaengerPort.class);
        mailPort = mock(EngagementErinnerungMailPort.class);
        service = new EngagementErinnerungService(
                ablage, empfaengerPort, mailPort,
                Clock.fixed(JETZT, ZoneOffset.UTC),
                new EngagementErinnerungEinstellungen(90, "https://beispiel.test/"));
        when(empfaengerPort.findeBearbeitungsberechtigte(SPONSOR_ID))
                .thenReturn(List.of(ERSTER));
        when(ablage.reserviereMailVersand(eq(ENGAGEMENT_ID), any(UUID.class), eq(JETZT), any(Instant.class)))
                .thenAnswer(invocation -> Optional.of(invocation.getArgument(1)));
        when(ablage.markiereMailGesendet(eq(ENGAGEMENT_ID), any(UUID.class), eq(JETZT))).thenReturn(true);
    }

    @Test
    void sendetBenachrichtigungUndMailNurEinmal() {
        EngagementErinnerung offen = erinnerung(false, false);
        EngagementErinnerung erledigt = erinnerung(true, true);
        when(ablage.findeFaellige(HEUTE, HEUTE.plusDays(90))).thenReturn(List.of(offen), List.of(erledigt));

        service.sendeFaelligeErinnerungen();
        service.sendeFaelligeErinnerungen();

        verify(ablage).benachrichtigeEinmal(
                offen, "https://beispiel.test/organisationen/sponsor/engagements/" + ENGAGEMENT_ID, JETZT);
        verify(mailPort).sendeErinnerung(
                offen,
                ERSTER,
                "https://beispiel.test/organisationen/sponsor/engagements/" + ENGAGEMENT_ID);
        verify(ablage).markiereMailGesendet(eq(ENGAGEMENT_ID), any(UUID.class), eq(JETZT));
        verify(empfaengerPort).findeBearbeitungsberechtigte(SPONSOR_ID);
    }

    @Test
    void faehrtBeiFehlerEinesEmpfaengersMitDenUebrigenFortUndMarkiertVersand() {
        EngagementErinnerung offen = erinnerung(false, false);
        EngagementErinnerung erledigt = erinnerung(true, true);
        when(empfaengerPort.findeBearbeitungsberechtigte(SPONSOR_ID))
                .thenReturn(List.of(ERSTER, ZWEITER, DRITTER));
        when(ablage.findeFaellige(HEUTE, HEUTE.plusDays(90))).thenReturn(List.of(offen), List.of(erledigt));
        doThrow(new MailSendException("Testfehler"))
                .when(mailPort).sendeErinnerung(eq(offen), eq(ZWEITER), any());

        service.sendeFaelligeErinnerungen();
        service.sendeFaelligeErinnerungen();

        verify(mailPort).sendeErinnerung(offen, ERSTER,
                "https://beispiel.test/organisationen/sponsor/engagements/" + ENGAGEMENT_ID);
        verify(mailPort).sendeErinnerung(offen, ZWEITER,
                "https://beispiel.test/organisationen/sponsor/engagements/" + ENGAGEMENT_ID);
        verify(mailPort).sendeErinnerung(offen, DRITTER,
                "https://beispiel.test/organisationen/sponsor/engagements/" + ENGAGEMENT_ID);
        verify(ablage).markiereMailGesendet(eq(ENGAGEMENT_ID), any(UUID.class), eq(JETZT));
        verify(ablage, org.mockito.Mockito.never()).loeseMailReservierung(any(), any());
        verify(mailPort, org.mockito.Mockito.times(3)).sendeErinnerung(any(), any(), any());
    }

    @Test
    void versuchtBeimNaechstenLaufErneutWennAlleMailsFehlschlagen() {
        EngagementErinnerung offen = erinnerung(false, false);
        EngagementErinnerung mailOffen = erinnerung(true, false);
        when(empfaengerPort.findeBearbeitungsberechtigte(SPONSOR_ID))
                .thenReturn(List.of(ERSTER, ZWEITER, DRITTER));
        when(ablage.findeFaellige(HEUTE, HEUTE.plusDays(90))).thenReturn(List.of(offen), List.of(mailOffen));
        doThrow(new MailSendException("Testfehler"))
                .when(mailPort).sendeErinnerung(any(), any(), any());

        service.sendeFaelligeErinnerungen();
        service.sendeFaelligeErinnerungen();

        verify(ablage).benachrichtigeEinmal(
                offen, "https://beispiel.test/organisationen/sponsor/engagements/" + ENGAGEMENT_ID, JETZT);
        verify(ablage, org.mockito.Mockito.never()).markiereMailGesendet(any(), any(), any());
        verify(ablage, org.mockito.Mockito.times(2)).loeseMailReservierung(eq(ENGAGEMENT_ID), any(UUID.class));
        verify(mailPort, org.mockito.Mockito.times(6)).sendeErinnerung(any(), any(), any());
    }

    private static EngagementErinnerung erinnerung(boolean benachrichtigt, boolean mailGesendet) {
        return new EngagementErinnerung(
                ENGAGEMENT_ID, SPONSOR_ID, "sponsor", "Sponsor Beispiel", "Verein Beispiel",
                HEUTE.plusDays(90), benachrichtigt, mailGesendet);
    }
}
