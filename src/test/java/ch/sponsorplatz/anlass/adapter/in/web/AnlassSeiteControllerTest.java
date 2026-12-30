package ch.sponsorplatz.anlass.adapter.in.web;

import ch.sponsorplatz.anlass.application.AnlassBasisAdressePort;
import ch.sponsorplatz.anlass.application.AnlassKontaktErgebnis;
import ch.sponsorplatz.anlass.application.AnlassSeiteView;
import ch.sponsorplatz.anlass.application.AnlassService;
import ch.sponsorplatz.shared.config.ModelAttributeNames;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.validation.BeanPropertyBindingResult;

import java.util.UUID;
import java.util.Locale;
import java.time.LocalDate;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.junit.jupiter.params.provider.Arguments.arguments;

class AnlassSeiteControllerTest {

    private static final String BASIS_ADRESSE = "https://public.example";
    private static final String TOKEN = "test-widerrufs-token";

    @ParameterizedTest
    @MethodSource("kontaktwege")
    void zeigtFuerJedenKontaktwegDenVollstaendigenWiderrufslink(String telefon, String email) {
        AnlassService anlaesse = mock(AnlassService.class);
        AnlassBasisAdressePort basisAdresse = () -> BASIS_ADRESSE;
        AnlassSeiteController controller = new AnlassSeiteController(anlaesse, basisAdresse);
        when(anlaesse.hinterlasseKontakt(
                eq("test-kurzlink"), eq("192.0.2.1"), eq("Beispiel"), eq("Kontakt"),
                eq(telefon), eq(email), eq(true), eq("aktuelle-kennung"), eq("csrf"), any(Locale.class)))
                .thenReturn(java.util.Optional.of(new AnlassKontaktErgebnis(UUID.randomUUID(), TOKEN)));

        AnlassKontaktForm form = new AnlassKontaktForm();
        form.setVorname("Beispiel");
        form.setNachname("Kontakt");
        form.setTelefon(telefon);
        form.setEmail(email);
        form.setEinwilligung(true);
        form.setEinwilligungsKennung("aktuelle-kennung");
        var binding = new BeanPropertyBindingResult(form, ModelAttributeNames.ANLASS_KONTAKTFORM);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("192.0.2.1");

        var antwort = controller.kontakt(
                "test-kurzlink", form, binding, "csrf", request, new MockHttpServletResponse());

        assertThat(antwort.getModel().get(ModelAttributeNames.ANLASS_WIDERRUFS_LINK))
                .isEqualTo(BASIS_ADRESSE + "/widerruf/" + TOKEN);
    }

    @org.junit.jupiter.api.Test
    void fehlerformularVergleichtUndZeigtEinwilligungAusDerselbenSeitenabfrage() {
        AnlassService anlaesse = mock(AnlassService.class);
        AnlassSeiteView angezeigteSeite = new AnlassSeiteView(
                "test-kurzlink", UUID.randomUUID(), "Beispielanlass", LocalDate.of(2026, 12, 31),
                "Beispielort", "Beispielangebot", "Beispielsponsor", false, null, true,
                "Angezeigter Wortlaut", "aktuelle-kennung", "teilnahme-csrf", "kontakt-csrf");
        when(anlaesse.findeOeffentlicheSeite("test-kurzlink", Locale.getDefault())).thenReturn(angezeigteSeite);
        AnlassSeiteController controller = new AnlassSeiteController(anlaesse, () -> BASIS_ADRESSE);
        AnlassKontaktForm form = new AnlassKontaktForm();
        form.setEinwilligungsKennung("aktuelle-kennung");
        var binding = new BeanPropertyBindingResult(form, ModelAttributeNames.ANLASS_KONTAKTFORM);
        binding.rejectValue("email", "ungueltig");

        var antwort = controller.kontakt(
                "test-kurzlink", form, binding, "kontakt-csrf",
                new MockHttpServletRequest(), new MockHttpServletResponse());

        assertThat(antwort.getModel().get(ModelAttributeNames.ANLASS_SEITE_VIEW)).isSameAs(angezeigteSeite);
        verify(anlaesse).findeOeffentlicheSeite("test-kurzlink", Locale.getDefault());
        verify(anlaesse, never()).hinterlasseKontakt(
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.nullable(String.class),
                org.mockito.ArgumentMatchers.nullable(String.class),
                org.mockito.ArgumentMatchers.anyBoolean(),
                org.mockito.ArgumentMatchers.nullable(String.class),
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.any(Locale.class));
    }

    private static Stream<org.junit.jupiter.params.provider.Arguments> kontaktwege() {
        return Stream.of(
                arguments("079 000 00 00", null),
                arguments(null, "kontakt@example.test"),
                arguments("079 000 00 00", "kontakt@example.test"));
    }
}
