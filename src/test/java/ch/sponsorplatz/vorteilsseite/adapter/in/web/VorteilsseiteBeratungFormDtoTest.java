package ch.sponsorplatz.vorteilsseite.adapter.in.web;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class VorteilsseiteBeratungFormDtoTest {

    private static Validator validator;
    private static ValidatorFactory factory;

    @BeforeAll
    static void validatorStarten() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void validatorSchliessen() {
        factory.close();
    }

    @Test
    void formularFragtNurNameKontaktwegEinwilligungUndHoneypotAb() {
        Set<String> felder = Arrays.stream(VorteilsseiteBeratungFormDto.class.getDeclaredFields())
                .filter(feld -> !Modifier.isStatic(feld.getModifiers()))
                .map(java.lang.reflect.Field::getName)
                .collect(java.util.stream.Collectors.toSet());

        assertThat(felder).containsExactlyInAnyOrder(
                "vorname", "nachname", "telefon", "email", "einwilligung", "einwilligungsKennung", "homepage");
    }

    @Test
    void mindestensEinKontaktwegUndEinwilligungSindPflicht() {
        VorteilsseiteBeratungFormDto form = new VorteilsseiteBeratungFormDto();
        form.setVorname("Beispiel");
        form.setNachname("Mitglied");

        assertThat(validator.validate(form))
                .extracting(fehler -> fehler.getPropertyPath().toString())
                .contains("kontaktwegVorhanden", "einwilligungErteilt");

        form.setTelefon("079 123 45 67");
        form.setEinwilligung(true);
        assertThat(validator.validate(form)).isEmpty();
    }
}
