# language: de
@spec-05
Funktionalität: Beiträge auf der Vorteilsseite

  @req-3.1
  Szenario: Verein und Partner veröffentlichen eigene Beiträge
    Angenommen eine freigegebene Vorteilsseite für Beiträge besteht
    Wenn Verein und Partner je einen Beitrag einstellen
    Dann sieht jede Organisation den eigenen Beitrag und kann den fremden nicht ändern

  @req-3.2
  Szenario: Die öffentliche Seite zeigt nur die drei neuesten Beiträge
    Angenommen eine freigegebene Vorteilsseite für Beiträge besteht
    Wenn vier Beiträge mit unterschiedlichen Daten bestehen
    Dann zeigt die Vorteilsseite die drei neuesten Beiträge in der richtigen Reihenfolge
