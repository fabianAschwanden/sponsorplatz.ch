# language: de
@spec-03
Funktionalität: Vereine einladen
  Geprüfte Sponsoren können Vereine in dieselbe Pilot-Anfrage und Prüfung einladen.

  @req-12.1
  Szenario: Eine Einladung führt mit Vorbelegung zur Pilot-Anfrage
    Wenn ein geprüfter Sponsor einen Verein einlädt und der Verein die Pilot-Anfrage sendet
    Dann ist die Anfrage mit dem Sponsor verknüpft und die Einladung einmalig verbraucht

  @req-12.1
  Szenario: Ein ungeprüfter Sponsor kann keine Einladung versenden
    Angenommen ein Sponsor ohne Prüfstatus hat Bearbeitungsrecht
    Wenn er versucht, einen Verein einzuladen
    Dann wird der Zugriff mit 403 abgewiesen

  @req-12.1
  Szenario: Ein Sponsor zieht eine offene Einladung zurück
    Angenommen ein geprüfter Sponsor hat eine offene Einladung
    Wenn er die Einladung zurückzieht
    Dann ist die Einladung zurückgezogen und ihre Kontaktadresse gelöscht

  @req-12.2
  Szenario: Eine eingeladene Anfrage wartet auf dieselbe Prüfung wie andere Anfragen
    Angenommen eine eingeladene Pilot-Anfrage liegt vor
    Wenn die Verwaltung die Pilot-Anfragen öffnet
    Dann bleibt die Anfrage ungeprüft und zeigt den einladenden Sponsor
