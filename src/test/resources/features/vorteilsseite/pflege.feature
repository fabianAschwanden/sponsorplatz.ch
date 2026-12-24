# language: de
@spec-02
Funktionalität: Pflege und Freigabe einer Vorteilsseite
  Die Partnerin pflegt die Bausteine und Verein und Partnerin geben die Seite gemeinsam frei.

  @req-7.1
  Szenario: Die Partnerin pflegt Bausteine, der Verein kann sie nur ansehen
    Angenommen eine verbundene Agentur und ein Verein für die Vorteilsseite bestehen
    Wenn die Partnerin einen Vorteil erfasst
    Dann sieht der Verein den Baustein, kann ihn aber nicht pflegen

  @req-7.2
  Szenario: Erst beide Freigaben machen die Seite öffentlich
    Angenommen eine verbundene Agentur und ein Verein für die Vorteilsseite bestehen
    Wenn die Partnerin und der Verein die Seite freigeben
    Dann ist die Vorteilsseite öffentlich und kann wieder offline genommen werden

  @req-7.3
  Szenario: Bausteinänderungen stehen mit Person, Seite und Baustein im Protokoll
    Angenommen eine verbundene Agentur und ein Verein für die Vorteilsseite bestehen
    Wenn die Partnerin Bausteine ändert, entfernt und verschiebt
    Dann sind alle Bausteinänderungen im Protokoll festgehalten
