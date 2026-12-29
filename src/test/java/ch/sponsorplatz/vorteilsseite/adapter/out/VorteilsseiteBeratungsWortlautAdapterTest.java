package ch.sponsorplatz.vorteilsseite.adapter.out;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.context.support.ResourceBundleMessageSource;

import java.util.Locale;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

class VorteilsseiteBeratungsWortlautAdapterTest {

    private static final String VEREIN = "Verein O'Connor {x} <Club & Co>";
    private static final String EMPFAENGERIN = "Sponsor O'Connor {y} <Partner & Co>";

    @ParameterizedTest
    @MethodSource("sprachen")
    void setztVereinUndEmpfaengerinInDerEinwilligungEin(Locale sprache, String erwartet) {
        ResourceBundleMessageSource nachrichten = new ResourceBundleMessageSource();
        nachrichten.setBasename("messages");
        nachrichten.setDefaultEncoding("UTF-8");

        String wortlaut = nachrichten.getMessage(
                "vorteilsseite.beratung.einwilligungsWortlaut",
                new Object[]{VEREIN, EMPFAENGERIN},
                sprache);

        assertThat(wortlaut).isEqualTo(erwartet);
        assertThat(wortlaut).doesNotContain("{0}", "{1}");
    }

    private static Stream<org.junit.jupiter.params.provider.Arguments> sprachen() {
        return Stream.of(
                arguments(Locale.forLanguageTag("de-CH"),
                        "Version 3: Ich bin einverstanden, dass meine Angaben mit Vermerk des Vereins "
                                + "«" + VEREIN + "» an «" + EMPFAENGERIN + "» weitergegeben werden."),
                arguments(Locale.forLanguageTag("en"),
                        "Version 3: I agree that my details may be passed on to “" + EMPFAENGERIN
                                + "” with a note of the association “" + VEREIN + "”."),
                arguments(Locale.forLanguageTag("fr-CH"),
                        "Version 3 : J’accepte que mes données soient transmises à «" + EMPFAENGERIN
                                + "» avec la mention de l’association «" + VEREIN + "»."),
                arguments(Locale.forLanguageTag("it-CH"),
                        "Versione 3: Acconsento alla trasmissione dei miei dati a «" + EMPFAENGERIN
                                + "» con l’indicazione dell’associazione «" + VEREIN + "»."));
    }
}
