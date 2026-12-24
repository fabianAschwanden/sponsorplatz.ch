package ch.sponsorplatz.projekt;

import java.time.LocalDate;

public record Anlass(String name, LocalDate datum, String ort) {

    public Anlass {
        name = name == null ? null : name.trim();
        ort = ort == null ? null : ort.trim();
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Der Name des Anlasses ist Pflicht.");
        }
        if (name.length() > 255) {
            throw new IllegalArgumentException("Der Name des Anlasses darf höchstens 255 Zeichen lang sein.");
        }
        if (datum == null) {
            throw new IllegalArgumentException("Das Datum des Anlasses ist Pflicht.");
        }
        if (ort == null || ort.isBlank()) {
            throw new IllegalArgumentException("Der Ort des Anlasses ist Pflicht.");
        }
        if (ort.length() > 200) {
            throw new IllegalArgumentException("Der Ort des Anlasses darf höchstens 200 Zeichen lang sein.");
        }
    }
}
