package ch.sponsorplatz.vorteilsseite.adapter.out;

import ch.sponsorplatz.benutzer.AppUser;
import ch.sponsorplatz.organisation.Mitgliedschaft;
import ch.sponsorplatz.organisation.MitgliedschaftRepository;
import ch.sponsorplatz.organisation.Rolle;
import ch.sponsorplatz.shared.mail.MailNachricht;
import ch.sponsorplatz.shared.mail.MailVersand;
import ch.sponsorplatz.vorteilsseite.adapter.in.event.VorteilsseiteBeratungMailListener;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteBeratungEreignis;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class VorteilsseiteBeratungsMailAdapterTest {

    private static final UUID LEAD_ID = UUID.randomUUID();
    private static final UUID PARTNER_ID = UUID.randomUUID();

    @Test
    void agenturMailEnthaeltNurVereinsbezugUndKontaktlistenlink() {
        MitgliedschaftRepository mitgliedschaften = mock(MitgliedschaftRepository.class);
        MailVersand mail = mock(MailVersand.class);
        when(mitgliedschaften.findByOrgId(PARTNER_ID)).thenReturn(List.of(
                mitgliedschaft("owner@example.test", Rolle.ORG_OWNER, "fr_CH", true),
                mitgliedschaft("editor@example.test", Rolle.ORG_EDITOR, "de_CH", true),
                mitgliedschaft("viewer@example.test", Rolle.ORG_VIEWER, "de_CH", true),
                mitgliedschaft("deaktiviert@example.test", Rolle.ORG_EDITOR, "de_CH", false)));
        VorteilsseiteBeratungsMailAdapter adapter = new VorteilsseiteBeratungsMailAdapter(
                mitgliedschaften, mail, "https://beispiel.test");
        var ereignis = new VorteilsseiteBeratungEreignis(
                LEAD_ID, PARTNER_ID, "beispiel-agentur", "Turnverein Beispiel",
                "person@example.test", "geheimer-widerrufs-token");

        adapter.benachrichtige(ereignis);

        var empfaenger = org.mockito.ArgumentCaptor.forClass(String.class);
        var inhalt = org.mockito.ArgumentCaptor.forClass(MailNachricht.class);
        verify(mail, org.mockito.Mockito.times(3)).sende(empfaenger.capture(), inhalt.capture());
        assertThat(empfaenger.getAllValues())
                .containsExactlyInAnyOrder("owner@example.test", "editor@example.test", "person@example.test")
                .doesNotContain("viewer@example.test", "deaktiviert@example.test");

        int ownerMail = empfaenger.getAllValues().indexOf("owner@example.test");
        assertThat(inhalt.getAllValues().get(ownerMail).betreffSchluessel())
                .isEqualTo("vorteilsseite.beratung.mail.agentur.betreff");
        assertThat(inhalt.getAllValues().get(ownerMail).betreffArgumente())
                .containsExactly("Turnverein Beispiel");
        assertThat(inhalt.getAllValues().get(ownerMail).aktion()).get()
                .extracting(MailNachricht.Aktion::url)
                .isEqualTo("https://beispiel.test/organisationen/beispiel-agentur/kontakte");
        assertThat(inhalt.getAllValues().get(ownerMail).textArgumente())
                .containsExactly("Turnverein Beispiel")
                .doesNotContain("person@example.test", "Mira", "Muster", "079", "geheimer-widerrufs-token");
        int mitgliedMail = empfaenger.getAllValues().indexOf("person@example.test");
        assertThat(inhalt.getAllValues().get(mitgliedMail).aktion()).get()
                .extracting(MailNachricht.Aktion::url)
                .isEqualTo("https://beispiel.test/widerruf/geheimer-widerrufs-token");
    }

    @Test
    void ohneEingetrageneEmailGehtKeineBestaetigungAnDiePerson() {
        MitgliedschaftRepository mitgliedschaften = mock(MitgliedschaftRepository.class);
        MailVersand mail = mock(MailVersand.class);
        when(mitgliedschaften.findByOrgId(PARTNER_ID))
                .thenReturn(List.of(mitgliedschaft("owner@example.test", Rolle.ORG_OWNER, "de_CH", true)));
        VorteilsseiteBeratungsMailAdapter adapter = new VorteilsseiteBeratungsMailAdapter(
                mitgliedschaften, mail, "https://beispiel.test");

        adapter.benachrichtige(new VorteilsseiteBeratungEreignis(
                LEAD_ID, PARTNER_ID, "beispiel-agentur", "Turnverein Beispiel", null, "token"));

        verify(mail).sende(org.mockito.ArgumentMatchers.eq("owner@example.test"),
                org.mockito.ArgumentMatchers.any(MailNachricht.class));
    }

    @Test
    void benachrichtigungWirdErstNachTransaktionsCommitAusgefuehrt() throws Exception {
        var methode = VorteilsseiteBeratungMailListener.class.getMethod(
                "nachCommit", VorteilsseiteBeratungEreignis.class);

        assertThat(methode.getAnnotation(TransactionalEventListener.class).phase())
                .isEqualTo(TransactionPhase.AFTER_COMMIT);
    }

    private static Mitgliedschaft mitgliedschaft(String email, Rolle rolle, String sprache, boolean aktiv) {
        AppUser benutzer = new AppUser();
        benutzer.setEmail(email);
        benutzer.setSprache(sprache);
        benutzer.setAktiv(aktiv);
        Mitgliedschaft mitgliedschaft = new Mitgliedschaft();
        mitgliedschaft.setUser(benutzer);
        mitgliedschaft.setRolle(rolle);
        return mitgliedschaft;
    }

}
