package ch.sponsorplatz.anlass.domain;

import java.util.List;
import java.util.Objects;
import java.util.function.IntUnaryOperator;

public final class Wettbewerb {

    private final List<Losnummer> teilnahmen;
    private Losnummer gewinnnummer;

    public Wettbewerb(List<Losnummer> teilnahmen, Losnummer gewinnnummer) {
        this.teilnahmen = List.copyOf(teilnahmen);
        this.gewinnnummer = gewinnnummer;
    }

    public Losnummer zieheGewinnnummer(IntUnaryOperator zufallsIndex) {
        Objects.requireNonNull(zufallsIndex);
        if (gewinnnummer != null) {
            throw new IllegalStateException("Die Gewinnnummer wurde bereits gezogen.");
        }
        if (teilnahmen.isEmpty()) {
            throw new IllegalStateException("Es gibt noch keine Teilnahmen.");
        }
        int index = zufallsIndex.applyAsInt(teilnahmen.size());
        if (index < 0 || index >= teilnahmen.size()) {
            throw new IllegalArgumentException("Der Ziehungsindex ist ungültig.");
        }
        gewinnnummer = teilnahmen.get(index);
        return gewinnnummer;
    }
}
