# language: de
@spec-03
Funktionalität: Geführte Anfrage auf Pakete

  @req-11.1
  Szenario: Paketdetails zeigen und eine Anfrage nur einmal stellen
    Angenommen ein aktivierbares öffentliches Beispielpaket vorliegt
    Dann zeigt die Anfrage die Gegenleistungen des Pakets
    Wenn der Sponsor eine Anfrage mit Kontaktperson stellt
    Dann wird eine zweite offene Anfrage zum gleichen Paket abgewiesen

  @req-11.2
  Szenario: Die Annahme wird dem Sponsor mit Engagement gemeldet
    Angenommen ein aktivierbares öffentliches Beispielpaket vorliegt
    Wenn der Sponsor eine Anfrage mit Kontaktperson stellt
    Und die Vereinsseite diese Beispielanfrage annimmt
    Dann sieht der Sponsor die Antwort und das Engagement besteht

  @req-11.2
  Szenario: Die Ablehnung wird dem Sponsor angezeigt
    Angenommen ein aktivierbares öffentliches Beispielpaket vorliegt
    Wenn der Sponsor eine Anfrage mit Kontaktperson stellt
    Und die Vereinsseite diese Beispielanfrage mit Grund ablehnt
    Dann sieht der Sponsor die Ablehnung mit Grund

  @req-11.3
  Szenario: Eine Kontakt-Anfrage geht nur an verbundene Sponsoren
    Angenommen ein aktivierbares öffentliches Beispielpaket vorliegt
    Wenn der Sponsor eine Anfrage mit Kontaktperson stellt
    Und die Vereinsseite diese Beispielanfrage annimmt
    Dann ist nur dieser Sponsor für eine Kontakt-Anfrage verbunden
