# language: de
@spec-06
Funktionalität: Rechtstexte und Betreiberangaben
  Besucher erreichen die Rechtsseiten, und ohne Betreiberangaben bleibt die
  öffentliche Schaltung gesperrt.

  @req-2.2
  Szenario: Ohne Betreiberangaben ist der öffentliche Start gesperrt
    Angenommen der öffentliche Modus ist aktiviert
    Wenn keine Betreiberangaben gesetzt sind
    Dann wird der öffentliche Start mit einer klaren Meldung gesperrt

  @req-2.3
  Szenario: Rechtsseiten sind ohne Anmeldung erreichbar
    Angenommen ich bin nicht angemeldet
    Wenn ich Impressum und Datenschutz aufrufe
    Dann sind beide Rechtsseiten ohne Anmeldung erreichbar und die alten Anker funktionieren
