# language: de
@spec-02
Funktionalität: Beispiel-Vorteilsseite als Template
  Die bisherige Beispielseite ist ohne Anmeldung über die Plattform erreichbar.

  @req-10.1
  Szenario: Beide Beispielseiten liefern dieselbe Vorlage ohne Anmeldung
    Angenommen ich vergleiche die Beispiel-Vorteilsseiten "/kunde" und "/kunde/"
    Dann liefern beide Pfade denselben vollständigen Inhalt

  @req-10.2
  Szenario: Die bisherigen Deep-Links bleiben erreichbar
    Angenommen ich öffne die Beispiel-Vorteilsseite "/kunde/?kunde=ja"
    Dann ist die Beispielseite ohne Anmeldung erreichbar

  @req-10.3
  Szenario: Das Beratungsformular weist auf die fehlende Übermittlung hin
    Angenommen ich öffne die Beispiel-Vorteilsseite "/kunde/"
    Dann sagt das Formular, dass es nichts übermittelt

  @req-10.4
  Szenario: Die Beispielseite wird nicht indexiert
    Angenommen ich öffne die Beispiel-Vorteilsseite "/kunde/"
    Dann ist die Beispielseite als Beispiel und noindex gekennzeichnet

  @req-9.1 @req-9.2
  Szenario: Die freigegebene Demoseite zeigt Turnverein Musterdorf aus der Datenbank
    Angenommen die freigegebene Vorteilsseite des Turnvereins Musterdorf besteht
    Wenn ich die Beispiel-Vorteilsseite "/kunde/" öffne
    Dann zeigt die Datenbankseite den Turnverein als Beispiel

  @req-10.2
  Szenario: Die Vorwahl für den Vorstand öffnet den Bereich zum Weitergeben
    Angenommen die freigegebene Vorteilsseite des Turnvereins Musterdorf besteht
    Wenn ich die Beispiel-Vorteilsseite "/kunde/?fuer=vorstand" öffne
    Dann ist der Bereich zum Weitergeben geöffnet

  @req-1.1 @req-1.2 @req-1.4
  Szenario: Die öffentliche Seite ist anonym und zeigt standardmässig die neutrale Partnerin
    Angenommen eine freigegebene Vorteilsseite mit Kurzlink "abc23456" besteht
    Wenn ich die dynamische Vorteilsseite "abc23456" öffne
    Dann ist die Seite ohne Anmeldung noindex und nennt Verein und neutrale Partnerin

  @req-1.2
  Szenario: Die Seite nennt die Partnerin nur nach beidseitiger Freigabe und ausdrücklicher Einstellung
    Angenommen eine freigegebene Vorteilsseite mit benannter Partnerin und Kurzlink "def23456" besteht
    Wenn ich die dynamische Vorteilsseite "def23456" öffne
    Dann nennt die Seite die Partnerin nur nach beiden Freigaben

  @req-2.1 @req-2.2 @req-2.3
  Szenario: Bausteine zeigen Übersicht, Zielgruppe, beide Wege und Textkonditionen
    Angenommen eine freigegebene Vorteilsseite mit Kurzlink "ghj23456" besteht
    Wenn ich die dynamische Vorteilsseite "ghj23456" öffne
    Dann zeigt die Seite Übersicht, Zielgruppe, beide Hinweise und Textkonditionen

  @req-2.4
  Szenario: Abgelaufene Bausteine erscheinen nicht auf der Vorteilsseite
    Angenommen eine freigegebene Vorteilsseite mit Kurzlink "jkm23456" besteht
    Wenn ich die dynamische Vorteilsseite "jkm23456" öffne
    Dann zeigt die Seite keine abgelaufenen Vorteile

  @req-1.3 @req-3.1 @req-3.2 @req-4.1 @req-4.2
  Szenario: Die öffentliche Seite enthält beide Wege und die gespeicherte Einlöse-Anleitung
    Angenommen eine freigegebene Vorteilsseite mit Kurzlink "uvw23456" besteht
    Wenn ich die dynamische Vorteilsseite "uvw23456" öffne
    Dann zeigt die Vorteilsseite beide Wege und die Einlöse-Schritte aus der Datenbank

  @req-9.1
  Szenario: Eine echte Organisation bekommt kein Beispiel-Badge
    Angenommen eine freigegebene Vorteilsseite mit Kurzlink "rst23456" besteht
    Wenn ich die dynamische Vorteilsseite "rst23456" öffne
    Dann trägt die Seite kein Beispiel-Badge

  @req-3.3
  Szenario: Die Vorwahl ändert die Serverantwort nicht
    Angenommen eine freigegebene Vorteilsseite mit Kurzlink "abc2345d" besteht
    Wenn ich die dynamische Vorteilsseite "abc2345d" öffne
    Dann bleibt die Serverantwort mit einer Vorwahl identisch

  @req-4.1
  Szenario: Ohne gespeicherte Einlöse-Schritte entfällt der Abschnitt
    Angenommen eine freigegebene Vorteilsseite ohne Einlöse-Schritte mit Kurzlink "xyz23456" besteht
    Wenn ich die dynamische Vorteilsseite "xyz23456" öffne
    Dann fehlt der Einlösen-Abschnitt ohne gespeicherte Schritte
