package ch.sponsorplatz.anlass.application;

import ch.sponsorplatz.anlass.domain.Kurzlink;
import ch.sponsorplatz.anlass.domain.Losnummer;

public interface AnlassZufallPort {

    Kurzlink erzeugeKurzlink();

    Losnummer erzeugeLosnummer();

    int index(int anzahl);
}
