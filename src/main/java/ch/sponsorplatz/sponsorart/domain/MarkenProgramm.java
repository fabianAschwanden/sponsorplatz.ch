package ch.sponsorplatz.sponsorart.domain;

import java.util.UUID;

public record MarkenProgramm(UUID id, UUID markeId, String name, String beschreibung, boolean aktiv) {

    public MarkenProgramm {
        if (id == null || markeId == null) {
            throw new IllegalArgumentException("Programm und Marke brauchen eine ID.");
        }
        if (name == null || name.isBlank() || name.length() > 120) {
            throw new IllegalArgumentException("Der Programmname muss zwischen 1 und 120 Zeichen lang sein.");
        }
        if (beschreibung != null && beschreibung.length() > 1000) {
            throw new IllegalArgumentException("Die Programmbeschreibung darf höchstens 1000 Zeichen lang sein.");
        }
        name = name.strip();
        beschreibung = beschreibung == null || beschreibung.isBlank() ? null : beschreibung.strip();
    }
}
