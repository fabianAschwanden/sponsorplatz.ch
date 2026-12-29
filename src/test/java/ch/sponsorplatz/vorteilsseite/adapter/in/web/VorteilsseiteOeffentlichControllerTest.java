package ch.sponsorplatz.vorteilsseite.adapter.in.web;

import ch.sponsorplatz.shared.config.ModelAttributeNames;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteBasisAdressePort;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteBeratungService;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteBeratungsAnzeige;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteBeratungsLeadErgebnis;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteBeitragService;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseitePartnerbetriebService;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteReichweiteService;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteService;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteView;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class VorteilsseiteOeffentlichControllerTest {

    @Test
    void widerrufslinkIstAuchMitEmailVollstaendig() {
        VorteilsseiteService seiten = mock(VorteilsseiteService.class);
        VorteilsseiteBeratungService beratung = mock(VorteilsseiteBeratungService.class);
        VorteilsseiteBeitragService beitraege = mock(VorteilsseiteBeitragService.class);
        VorteilsseitePartnerbetriebService partnerbetriebe = mock(VorteilsseitePartnerbetriebService.class);
        VorteilsseiteReichweiteService reichweite = mock(VorteilsseiteReichweiteService.class);
        VorteilsseiteBasisAdressePort basisAdresse = mock(VorteilsseiteBasisAdressePort.class);
        VorteilsseiteOeffentlichController controller = new VorteilsseiteOeffentlichController(
                seiten, beratung, beitraege, partnerbetriebe, reichweite, basisAdresse, true);
        VorteilsseiteBeratungFormDto formular = new VorteilsseiteBeratungFormDto();
        formular.setVorname("Beispiel");
        formular.setNachname("Kontakt");
        formular.setEmail("kontakt@example.test");
        formular.setEinwilligung(true);
        formular.setEinwilligungsKennung("aktuelle-kennung");
        when(seiten.findeOeffentlicheSeite("abc23456")).thenReturn(Optional.of(new VorteilsseiteView(
                "Beispielverein", "Versicherungspartnerin", "abc23456", 0, List.of(), List.of(), false)));
        when(beratung.pruefeDrosselung("abc23456", "127.0.0.1")).thenReturn(true);
        when(beratung.findeEinwilligungsAnzeige("abc23456", Locale.forLanguageTag("de-CH")))
                .thenReturn(Optional.of(new VorteilsseiteBeratungsAnzeige("Einwilligung", "aktuelle-kennung")));
        when(beratung.absenden(
                "abc23456", "Beispiel", "Kontakt", null, "kontakt@example.test", true,
                "aktuelle-kennung", Locale.forLanguageTag("de-CH")))
                .thenReturn(Optional.of(new VorteilsseiteBeratungsLeadErgebnis(
                        UUID.randomUUID(), "test-token")));
        when(basisAdresse.basisAdresse()).thenReturn("https://public.example");
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/v/abc23456/beratung");
        request.setRemoteAddr("127.0.0.1");
        RedirectAttributesModelMap redirectAttributes = new RedirectAttributesModelMap();

        var antwort = controller.absenden(
                "abc23456",
                formular,
                new BeanPropertyBindingResult(formular, ModelAttributeNames.VORTEILSSEITE_BERATUNGSFORM),
                new ExtendedModelMap(),
                request,
                new MockHttpServletResponse(),
                redirectAttributes);

        assertThat(antwort.getViewName()).isEqualTo("redirect:/v/abc23456");
        assertThat(redirectAttributes.getFlashAttributes().get(ModelAttributeNames.WIDERRUFS_LINK))
                .isEqualTo("https://public.example/widerruf/test-token");
    }
}
