# language: de
@spec-04
Funktion: Anlass-Seite

  @req-5.1
  Szenario: Eine öffentliche Anlass-Seite und ihr QR-Code sind verfügbar
    Angenommen ein geprüfter Verein veröffentlicht einen Anlass mit Wettbewerb
    Wenn ich die öffentliche Anlass-Seite öffne
    Dann sehe ich Anlassdaten und kann den QR-Code herunterladen

  @req-5.2
  Szenario: Die Wettbewerbsteilnahme ist anonym und die Ziehung erfolgt einmal
    Angenommen ein geprüfter Verein veröffentlicht einen Anlass mit Wettbewerb
    Wenn ich die öffentliche Anlass-Seite öffne
    Und ich am Anlass-Wettbewerb teilnehme
    Dann wird genau eine anonyme Losnummer gespeichert und höchstens einmal gezogen

  @req-5.3
  Szenario: Eine Kontaktanfrage wird nur mit Einwilligung gespeichert
    Angenommen ein geprüfter Verein veröffentlicht einen Anlass mit Engagement
    Wenn ich die öffentliche Anlass-Seite öffne
    Dann kann ich mit ausdrücklicher Einwilligung Kontakt mit dem Sponsor aufnehmen
