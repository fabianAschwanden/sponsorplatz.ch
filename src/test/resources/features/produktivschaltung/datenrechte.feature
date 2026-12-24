# language: de
@spec-06
Funktionalität: Export und Löschung von Konto- und Organisationsdaten

  @req-1.1
  Szenario: Eine Person exportiert ihre Anfragen, Nachrichten und Einwilligung
    Angenommen ein Konto mit Anfrage, Nachricht und Einwilligung besteht
    Wenn die Person ihren Datenexport herunterlädt
    Dann enthält der Export die gespeicherten Personendaten ohne Geheimnisse oder Kontakte

  @req-1.2
  Szenario: Eine Person löscht ihr Konto und wird in erhaltenen Daten pseudonymisiert
    Angenommen ein Konto mit Anfrage, Nachricht und Protokolleintrag besteht
    Wenn die Person ihr Konto mit Passwort und Bestätigung löscht
    Dann ist der Zugang beendet und Anfrage, Nachricht und Protokoll zeigen einen Platzhalter

  @req-1.2
  Szenario: Die letzte Eigentümerin kann ihr Konto erst nach der Organisation löschen
    Angenommen eine Person ist letzte Eigentümerin ihrer Organisation
    Wenn sie ihr Konto löschen will
    Dann wird die Löschung mit dem nötigen nächsten Schritt abgelehnt

  @req-1.3
  Szenario: Die Verwaltung führt einen Organisations-Löschauftrag mit laufendem Engagement aus
    Angenommen eine Eigentümerin verlangt die Löschung ihrer Organisation mit laufendem Engagement
    Wenn die Verwaltung den Löschauftrag ausführt
    Dann bleiben Engagement und Gegenseite erhalten und die Organisationsdaten sind pseudonymisiert
