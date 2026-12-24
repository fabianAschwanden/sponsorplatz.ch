# language: de
@spec-03
Funktionalität: Paketsuche für geprüfte Sponsoren
  Geprüfte Sponsoren finden veröffentlichte Pakete in freigeschalteten Regionen.

  @req-10.1 @req-10.2 @req-10.3 @req-10.4
  Szenario: Paket nach Freitext, Region und aktiven Gegenleistungen finden
    Angenommen eine freigeschaltete Beispielregion und Pakete geprüfter Vereine bestehen
    Wenn ein geprüfter Sponsor nach «Volleyballclub in Baden» in der Pilotregion sucht
    Dann sind erkannte Filter, Region und aktive Gegenleistung sichtbar, ungeprüfte Vereine aber nicht
