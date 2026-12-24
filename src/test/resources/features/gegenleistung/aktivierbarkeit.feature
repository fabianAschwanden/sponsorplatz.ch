# language: de
@spec-03
Funktionalität: Aktivierbarkeit und Vorschau von Paketen

  @req-6.1
  Szenario: Sponsor sieht aktive und passive Gegenleistungen
    Angenommen ein Paket mit zwei Gegenleistungen vorliegt
    Wenn die Sponsoransicht des Pakets geladen wird
    Dann zeigt die Sponsoransicht 1 aktive und 1 passive Gegenleistungen

  @req-6.2
  Szenario: Ein Paket ohne aktive Gegenleistung ist nicht aktivierbar
    Angenommen ein Paket mit zwei Gegenleistungen vorliegt
    Wenn alle aktiven Gegenleistungen entfernt werden
    Dann ist das Paket nicht aktivierbar

  @req-6.3
  Szenario: Verein sieht beim Erfassen die Sponsorvorschau
    Angenommen ein Paket mit zwei Gegenleistungen vorliegt
    Wenn der Verein die Paketvorschau aktualisiert
    Dann zeigt die Vorschau das Sponsor-Paket ohne JavaScript
