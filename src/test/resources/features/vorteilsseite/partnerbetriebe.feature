# language: de
@spec-05
Funktionalität: Partnerbetriebe auf der Vorteilsseite
  Mitglieder sehen, wo sie einen Vorteil einlösen können, ohne dass Personendaten an Betriebe gehen.

  @req-4.1 @req-4.2
  Szenario: Ein Partnerbetrieb erscheint mit unverändertem HTTPS-Link
    Angenommen eine freigegebene Vorteilsseite mit Kurzlink "pbt23456" besteht
    Wenn ich einen Partnerbetrieb mit Link "https://example.test/angebot?quelle=verein" zur Seite hinzufüge
    Und ich die dynamische Vorteilsseite "pbt23456" öffne
    Dann zeigt die Seite den Einlöseabschnitt und den unveränderten externen Link
