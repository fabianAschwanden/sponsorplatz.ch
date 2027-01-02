package ch.sponsorplatz.shared.mail;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

public record MailNachricht(
        String betreffSchluessel,
        List<Object> betreffArgumente,
        String textSchluessel,
        List<Object> textArgumente,
        Optional<Aktion> aktion,
        Locale sprache) {

    public MailNachricht {
        Objects.requireNonNull(betreffSchluessel);
        betreffArgumente = List.copyOf(betreffArgumente);
        Objects.requireNonNull(textSchluessel);
        textArgumente = List.copyOf(textArgumente);
        aktion = Objects.requireNonNull(aktion);
        sprache = Objects.requireNonNull(sprache);
    }

    public static MailNachricht deutsch(String betreffSchluessel, String textSchluessel, Object... argumente) {
        List<Object> werte = Arrays.asList(argumente.clone());
        return new MailNachricht(
                betreffSchluessel, werte, textSchluessel, werte, Optional.empty(), Locale.forLanguageTag("de-CH"));
    }

    public static MailNachricht mitArgumenten(
            String betreffSchluessel,
            List<?> betreffArgumente,
            String textSchluessel,
            List<?> textArgumente,
            Locale sprache) {
        return new MailNachricht(
                betreffSchluessel, kopie(betreffArgumente), textSchluessel, kopie(textArgumente),
                Optional.empty(), sprache);
    }

    public MailNachricht mitAktion(String aktionsTextSchluessel, String url) {
        return new MailNachricht(
                betreffSchluessel, betreffArgumente, textSchluessel, textArgumente,
                Optional.of(new Aktion(aktionsTextSchluessel, url)), sprache);
    }

    public record Aktion(String textSchluessel, String url) {
        public Aktion {
            Objects.requireNonNull(textSchluessel);
            Objects.requireNonNull(url);
            if (url.isBlank()) {
                throw new IllegalArgumentException("Mail-Link darf nicht leer sein");
            }
        }
    }

    private static List<Object> kopie(List<?> werte) {
        return List.copyOf(new ArrayList<>(werte));
    }
}
