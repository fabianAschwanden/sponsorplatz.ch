package ch.sponsorplatz.projekt;

import ch.sponsorplatz.organisation.PlzVerzeichnis;
import ch.sponsorplatz.organisation.VereinsSportart;
import org.springframework.stereotype.Component;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Erkennt lokale Filter aus der Sucheingabe, ohne externe Dienste zu verwenden. */
@Component
public final class SuchbegriffParser {

    private static final Pattern WORT = Pattern.compile("[\\p{L}\\p{N}]+(?:-[\\p{L}\\p{N}]+)*");
    private static final Set<String> STOPPWOERTER = Set.of(
            "a", "am", "and", "auf", "bei", "dans", "das", "der", "die", "en", "from",
            "im", "in", "mit", "nach", "of", "on", "per", "the", "und", "von", "zu");
    private static final Map<String, VereinsSportart> SPORTARTEN = sportarten();

    public Ergebnis parse(String eingabe) {
        List<String> woerter = woerter(eingabe);
        Set<Integer> erkannt = new LinkedHashSet<>();
        Set<String> plz = new LinkedHashSet<>();
        List<Filter> filter = new ArrayList<>();
        VereinsSportart sportart = null;

        for (int start = 0; start < woerter.size(); start++) {
            if (erkannt.contains(start)) {
                continue;
            }
            FilterErkennung sport = sportart(woerter, start);
            if (sportart == null && sport != null) {
                sportart = sport.sportart();
                erkannt.addAll(sport.wortIndizes());
                filter.add(new Filter(Art.SPORTART, sportart.name(), Set.of(), sport.wortIndizes()));
                continue;
            }
            FilterErkennung ort = ort(woerter, start);
            if (ort != null) {
                plz.addAll(ort.plz());
                erkannt.addAll(ort.wortIndizes());
                filter.add(new Filter(Art.ORT, ort.label(), ort.plz(), ort.wortIndizes()));
            }
        }

        return new Ergebnis(
                rest(woerter, erkannt),
                sportart,
                Set.copyOf(plz),
                List.copyOf(filter),
                List.copyOf(woerter));
    }

    private FilterErkennung sportart(List<String> woerter, int start) {
        for (int laenge = Math.min(3, woerter.size() - start); laenge > 0; laenge--) {
            String phrase = String.join(" ", woerter.subList(start, start + laenge));
            VereinsSportart sportart = SPORTARTEN.get(normalisiere(phrase));
            if (sportart == null && laenge == 1) {
                sportart = SPORTARTEN.get(normalisiere(ohneVereinsendung(phrase)));
            }
            if (sportart != null) {
                return new FilterErkennung(sportart, Set.of(), indices(start, laenge), phrase);
            }
        }
        return null;
    }

    private FilterErkennung ort(List<String> woerter, int start) {
        for (int laenge = Math.min(4, woerter.size() - start); laenge > 0; laenge--) {
            String phrase = String.join(" ", woerter.subList(start, start + laenge));
            Set<String> plz = plz(phrase);
            if (!plz.isEmpty()) {
                String ort = plz.stream().sorted()
                        .map(PlzVerzeichnis::ortVon)
                        .flatMap(java.util.Optional::stream)
                        .findFirst()
                        .orElse(phrase);
                return new FilterErkennung(null, plz, indices(start, laenge), ort);
            }
        }
        return null;
    }

    private Set<String> plz(String phrase) {
        if (phrase.matches("[1-9][0-9]{3}") && PlzVerzeichnis.ortVon(phrase).isPresent()) {
            return Set.of(phrase);
        }
        return PlzVerzeichnis.plzNachOrt(phrase);
    }

    private String rest(List<String> woerter, Set<Integer> erkannt) {
        List<String> rest = new ArrayList<>();
        for (int index = 0; index < woerter.size(); index++) {
            String wort = woerter.get(index);
            if (!erkannt.contains(index) && !STOPPWOERTER.contains(normalisiere(wort))) {
                rest.add(wort);
            }
        }
        return String.join(" ", rest);
    }

    private static List<String> woerter(String eingabe) {
        if (eingabe == null || eingabe.isBlank()) {
            return List.of();
        }
        Matcher matcher = WORT.matcher(eingabe);
        List<String> woerter = new ArrayList<>();
        while (matcher.find()) {
            woerter.add(matcher.group());
        }
        return List.copyOf(woerter);
    }

    private static List<Integer> indices(int start, int laenge) {
        List<Integer> indices = new ArrayList<>();
        for (int i = start; i < start + laenge; i++) {
            indices.add(i);
        }
        return List.copyOf(indices);
    }

    private static String ohneVereinsendung(String wort) {
        return wort.replaceFirst("(?i)-?(club|verein)$", "");
    }

    private static String normalisiere(String wert) {
        return Normalizer.normalize(wert.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replace("ß", "ss")
                .replaceAll("[^\\p{L}\\p{N}]+", " ")
                .strip()
                .replaceAll("\\s+", " ")
                .replace("ae", "a")
                .replace("oe", "o")
                .replace("ue", "u");
    }

    private static Map<String, VereinsSportart> sportarten() {
        Map<String, VereinsSportart> sportarten = new HashMap<>();
        alias(sportarten, VereinsSportart.BALLSPORT, "ballsport", "ball sports", "sports de balle",
                "sport di squadra", "volleyball", "basketball", "fussball", "football", "volleyballclub",
                "volleyballverein");
        alias(sportarten, VereinsSportart.TURNEN_GYMNASTIK, "turnen gymnastik", "turnen", "gymnastik",
                "gymnastics", "gymnastique", "ginnastica");
        alias(sportarten, VereinsSportart.LAUFEN_LEICHTATHLETIK, "laufen leichtathletik", "laufen",
                "leichtathletik", "running", "athletics", "course a pied", "athletisme", "corsa", "atletica");
        alias(sportarten, VereinsSportart.VELO_BIKE, "velo bike", "velo", "bike", "cycling", "cyclisme", "ciclismo");
        alias(sportarten, VereinsSportart.WASSERSPORT, "wassersport", "water sports", "sports nautiques",
                "sport acquatici");
        alias(sportarten, VereinsSportart.WINTERSPORT, "wintersport", "winter sports", "sports d hiver",
                "sport invernali");
        alias(sportarten, VereinsSportart.KAMPFSPORT, "kampfsport", "martial arts", "arts martiaux",
                "arti marziali");
        alias(sportarten, VereinsSportart.TANZ, "tanz", "dance", "danse", "danza");
        alias(sportarten, VereinsSportart.FITNESS_BEWEGUNG, "fitness bewegung", "fitness", "movement",
                "mouvement et fitness", "fitness e movimento");
        alias(sportarten, VereinsSportart.GESUNDHEIT_PRAEVENTION, "gesundheit praevention", "health prevention",
                "health and prevention", "sante prevention", "salute prevenzione");
        alias(sportarten, VereinsSportart.ANDERES, "anderes", "other", "autre", "altro");
        return Map.copyOf(sportarten);
    }

    private static void alias(Map<String, VereinsSportart> sportarten, VereinsSportart sportart, String... namen) {
        for (String name : namen) {
            sportarten.put(normalisiere(name), sportart);
        }
    }

    private record FilterErkennung(
            VereinsSportart sportart, Set<String> plz, List<Integer> wortIndizes, String label) {}

    public enum Art {
        SPORTART,
        ORT
    }

    public record Filter(Art art, String wert, Set<String> plz, List<Integer> wortIndizes) {}

    public record Ergebnis(
            String freitext,
            VereinsSportart sportart,
            Set<String> postleitzahlen,
            List<Filter> filter,
            List<String> woerter) {

        public String suchbegriffOhne(Filter zuEntfernen) {
            Set<Integer> entfernen = Set.copyOf(zuEntfernen.wortIndizes());
            List<String> rest = new ArrayList<>();
            for (int index = 0; index < woerter.size(); index++) {
                if (!entfernen.contains(index)) {
                    rest.add(woerter.get(index));
                }
            }
            return String.join(" ", rest);
        }
    }
}
