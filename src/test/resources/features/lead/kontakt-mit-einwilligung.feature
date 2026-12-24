# language: de
@spec-04 @req-1.1 @req-1.2 @req-1.3 @req-1.4 @req-1.5
Funktion: Kontakte mit Einwilligung

  Szenario: Ein Kontakt gehört seiner Organisation und wird nach dem Widerruf endgültig gelöscht
    Angenommen eine geprüfte Sponsororganisation besteht
    Wenn ein Kontakt mit Einwilligung von der Vorteilsseite erfasst wird
    Dann ist der Kontakt mit Einwilligungsnachweis und Quelle gespeichert
    Und nur ein direktes Mitglied der besitzenden Organisation sieht den Kontakt
    Dann kann die besitzende Organisation den Status nachführen und filtern
    Und der Verein des Engagements erhält beim Statuswechsel 404
    Wenn ein unbekannter Widerrufs-Token geprüft wird
    Und die Widerrufsseite gedrosselt wird
    Dann wird die Anfrage begrenzt und der Kontakt bleibt bestehen
    Und der Widerrufs-Token über die öffentliche Seite verwendet wird
    Dann sind Kontakt und Einwilligung gelöscht und der Widerruf ohne Personendaten protokolliert
    Und ein unbekannter Token erhält dieselbe neutrale Antwort
