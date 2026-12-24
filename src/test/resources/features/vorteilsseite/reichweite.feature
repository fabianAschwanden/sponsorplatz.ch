# language: de
@spec-04
Funktionalität: Weitersagen und Reichweite
  Als Mitglied teile ich die Vorteilsseite ohne Angaben zu meiner Person.
  Verein und Agentur sehen dieselben anonymen Reichweitenzahlen.

  @req-6.1
  Szenario: Link und QR-Code enthalten nur die Adresse und die QR-Herkunft
    Angenommen eine freigegebene Vorteilsseite mit Vereinsname besteht
    Wenn das Teilen-Kit geöffnet wird
    Dann enthält es den Link, den Chat-Text, die Mail-Vorlage und ein A4-Plakat mit QR-Code
    Und der Teilen-Link und der QR-Code enthalten keine Angaben zur teilenden Person

  @req-6.2
  Szenario: Teilen verspricht in keiner Sprache eine Belohnung
    Wenn ich die Teilen-Texte in allen vier Sprachen prüfe
    Dann verspricht kein Teilen-Text eine Belohnung

  @req-7.1 @req-7.2
  Szenario: Seitenaufrufe werden nach Herkunft ohne Personenbezug gezählt
    Angenommen eine freigegebene Vorteilsseite mit Kurzlink "abc23659" besteht
    Wenn ich die Vorteilsseite "abc23659" normal und über den QR-Code aufrufe
    Dann werden Aufrufe nach Herkunft gezählt und Bot-Aufrufe ausgelassen

  @req-7.1
  Szenario: Eine Beratungsanfrage fliesst in die Reichweite ein
    Angenommen eine freigegebene Beratungsseite besteht
    Wenn ich eine Beratungsanfrage mit E-Mail absende
    Dann ist der Kontakt der Partnerorganisation mit Vereinsbezug gespeichert
    Und die Beratungsanfrage ist in der Reichweite gezählt

  @req-7.3
  Szenario: Verein und Agentur sehen dieselbe Übersicht, fremde Organisationen nicht
    Angenommen eine freigegebene Vorteilsseite mit Vereinsname besteht
    Wenn Verein und Agentur die Reichweite öffnen
    Dann sehen beide Organisationen dieselben Zahlen und fremde Organisationen erhalten 404
