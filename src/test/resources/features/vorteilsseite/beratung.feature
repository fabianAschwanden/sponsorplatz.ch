# language: de
@spec-02
Funktionalität: Beratungsanfrage über die Vorteilsseite
  Mitglieder können einer Agentur unverbindlich eine Anfrage mit Einwilligung senden.

  @req-5.1 @req-5.2 @req-5.4
  Szenario: Eine Anfrage wird der Agentur mit Einwilligungsnachweis übergeben
    Angenommen eine freigegebene Beratungsseite besteht
    Wenn ich eine Beratungsanfrage mit E-Mail absende
    Dann ist der Kontakt der Partnerorganisation mit Vereinsbezug gespeichert
    Und die Agentur erhält eine Benachrichtigung ohne Personendaten

  @req-5.1 @req-5.2
  Szenario: Die Einwilligung nennt die Agentur statt ihrer Marke
    Angenommen eine freigegebene Agentur-Beratungsseite besteht
    Wenn ich eine Beratungsanfrage mit E-Mail absende
    Dann ist der Kontakt der Partnerorganisation mit Vereinsbezug gespeichert
    Und die Einwilligung nennt die Agentur statt ihrer Marke

  @req-5.1
  Szenario: Ein geänderter Empfänger macht die angezeigte Einwilligung ungültig
    Angenommen eine freigegebene Beratungsseite besteht
    Wenn sich der Name der Partnerin nach der Anzeige ändert
    Dann wird die Anfrage mit dem neuen Wortlaut und ohne Einwilligung erneut angezeigt

  @req-5.1
  Szenario: Ohne Freigabe des Namens gibt es weder Empfängername noch Kontaktformular
    Angenommen eine freigegebene Beratungsseite ohne Namensfreigabe besteht
    Wenn ich die öffentliche Beratungsseite öffne
    Dann wird die Partnerin nur neutral angezeigt
    Und eine direkte Kontaktanfrage ist nicht verfügbar

  @req-5.1 @req-8.1
  Szenario: Ohne Einwilligung und Kontaktweg bleibt das Formular mit Fehlern stehen
    Angenommen eine freigegebene Beratungsseite besteht
    Wenn ich das Beratungsformular ohne Kontaktweg und Einwilligung absende
    Dann sehe ich die Fehler und meine Eingaben bleiben stehen

  @req-5.1
  Szenario: Ein Bot mit ausgefülltem Honeypot erhält eine stille Bestätigung ohne Speicherung
    Angenommen eine freigegebene Beratungsseite besteht
    Wenn ich das Beratungsformular mit ausgefülltem Honeypot absende
    Dann wird die Anfrage ohne Speicherung still bestätigt

  @req-5.1
  Szenario: Ein Entwurf nimmt keine Beratungsanfrage an
    Angenommen eine Beratungsseite im Entwurf besteht
    Wenn ich eine Beratungsanfrage mit E-Mail absende
    Dann wird die Anfrage mit 404 abgelehnt

  @req-5.1
  Szenario: Die Beratungsanfrage wird gedrosselt
    Angenommen eine freigegebene Beratungsseite mit eigenem Kurzlink besteht
    Wenn die Beratungsanfrage gedrosselt wird
    Dann wird um einen späteren erneuten Versuch gebeten

  @req-5.3
  Szenario: Das Beratungsformular fragt keine Gesundheitsangaben oder Freitext ab
    Angenommen eine freigegebene Beratungsseite besteht
    Wenn ich die öffentliche Beratungsseite öffne
    Dann enthält das Formular nur Name, Kontaktweg und Einwilligung

  @req-5.4
  Szenario: Ohne E-Mail wird der Widerrufslink einmalig auf der Bestätigungsseite gezeigt
    Angenommen eine freigegebene Beratungsseite besteht
    Wenn ich eine Beratungsanfrage nur mit Telefon absende
    Dann zeigt die Bestätigungsseite den Widerrufslink einmalig

  @req-5.5
  Szenario: Das Formular nennt die verbindlichen Hinweise
    Angenommen eine freigegebene Beratungsseite besteht
    Wenn ich die öffentliche Beratungsseite öffne
    Dann sehe ich die Hinweise zu Unverbindlichkeit, Newsletter, Widerruf und Minderjährigen
