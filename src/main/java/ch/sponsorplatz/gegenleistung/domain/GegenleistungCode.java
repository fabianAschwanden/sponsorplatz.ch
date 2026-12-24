package ch.sponsorplatz.gegenleistung.domain;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

public enum GegenleistungCode {
    STAND("stand", "stand"),
    NEWSLETTER("newsletter", "newsletter"),
    SCHNUPPERTRAINING("schnuppertraining", "schnuppertraining"),
    QR_WETTBEWERB("qr-wettbewerb", "qr"),
    KURZAUFTRITT("kurzauftritt", "kurzauftritt"),
    MITGLIEDERVORTEIL("mitgliedervorteil", "mitgliedervorteil"),
    TRIKOT("trikot", "trikot"),
    BANDE("bande", "bande"),
    WEBSITE("website", "website"),
    MITGLIEDERVERSAMMLUNG("mitgliederversammlung", "mitgliederversammlung");

    private static final Set<String> CODES = Arrays.stream(values())
            .map(GegenleistungCode::code)
            .collect(Collectors.toUnmodifiableSet());

    private final String code;
    private final String namensSchluessel;

    GegenleistungCode(String code, String namensSchluessel) {
        this.code = code;
        this.namensSchluessel = namensSchluessel;
    }

    public String code() {
        return code;
    }

    public String namensSchluessel() {
        return "pilot.gegenleistung." + namensSchluessel;
    }

    public static String namensSchluessel(String code) {
        return Arrays.stream(values())
                .filter(gegenleistungCode -> gegenleistungCode.code.equals(code))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unbekannter Gegenleistungstyp."))
                .namensSchluessel();
    }

    public static boolean istBekannt(String code) {
        return CODES.contains(code);
    }
}
