# language: de
@spec-01
Funktionalität: Bisherige Pilot-Anmeldungen übernehmen
  Die Plattform-Verwaltung kann die bisherigen Anmeldungen kontrolliert prüfen und einmalig übernehmen.

  @req-14.4
  Szenario: Eine JSON-Anmeldung prüfen und mit Herkunft übernehmen
    Angenommen ich bin als Plattform-Admin angemeldet
    Wenn ich eine Beispiel-JSON-Datei zur Vorschau hochlade
    Dann zeigt die Vorschau eine neue Anmeldung ohne Kontaktangaben
    Wenn ich die Anmeldung übernehme
    Dann erscheint die Pilot-Anfrage mit Herkunft in der Verwaltungsliste
