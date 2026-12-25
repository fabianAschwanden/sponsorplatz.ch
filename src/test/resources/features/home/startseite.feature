# language: de
@spec-03
Funktionalität: Startseite als Template
  Die Startseite führt Vereine zur Pilot-Anfrage und zeigt Sponsoreninhalte getrennt.

  @req-16.1
  Szenario: Die Startseite zeigt Vereinsinhalte mit einem Anmeldeort
    Angenommen ich öffne die Startseite mit der Rolle "verein"
    Dann zeigt die Startseite Vereinsinhalte mit einem Anmeldeort

  @req-16.1
  Szenario: Sponsoreninhalte stehen auf einer eigenen Seite
    Angenommen ich öffne die Sponsorenseite
    Dann führt die Sponsorenseite mit einem Link zur Sponsor-Anmeldung

  @req-16.2
  Szenario: Sponsorrolle und Organisation werden für die Anfrage vorbelegt
    Angenommen ich öffne die Startseite mit der Rolle "sponsor"
    Dann ist die Sponsorrolle auf der Startseite ausgewählt

  @req-16.3
  Szenario: Die Startseiten-Ressourcen werden lokal geladen
    Angenommen ich öffne die Startseite mit der Rolle "verein"
    Dann werden die Startseiten-Ressourcen lokal geladen

  @req-16.2
  Szenario: Die Startseiten-Anfrage wird über das Pilot-Formular gespeichert
    Angenommen ich öffne die Startseite mit der Rolle "sponsor"
    Wenn ich eine Startseiten-Pilot-Anfrage absende
    Dann sind die Startseiten-Anfrage und ihre Einwilligung gespeichert

  @req-16.4
  Szenario: Demos sind als Beispiele gekennzeichnet
    Angenommen ich öffne die Startseite mit der Rolle "verein"
    Dann sind Baukasten, Suche und Cockpit als Beispiel gekennzeichnet

  @req-16.5
  Szenario: Die Reihenfolge der Freischaltung wird genannt
    Angenommen ich öffne die Startseite mit der Rolle "verein"
    Dann ist die Freischaltungsreihenfolge auf der Startseite beschrieben

  @req-16.6
  Szenario: Die Startseite hat keine kritischen Zugänglichkeitsbefunde
    Angenommen ich öffne die Startseite mit der Rolle "verein"
    Dann hat die Startseite bei axe keine kritischen Zugänglichkeitsbefunde
