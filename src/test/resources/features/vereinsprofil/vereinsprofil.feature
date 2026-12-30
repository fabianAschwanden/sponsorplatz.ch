# language: de
@spec-03
Funktionalität: Vereinsprofil und Anlässe
  Vereine pflegen ihr Profil, ihre Reichweite und ihre Anlässe.

  @req-4.1 @req-4.3
  Szenario: Vereinsprofil speichert Sportart und Mitgliederzahl und leitet die Region aus der PLZ ab
    Angenommen ein geprüfter Verein mit Bearbeitungsrecht besteht
    Wenn ich Sportart, Mitgliederzahl und PLZ im Vereinsprofil speichere
    Dann zeigt das öffentliche Profil Sportart, Mitgliederzahl und die Region aus der PLZ

  @req-4.2
  Szenario: Verein erfasst, ändert und löscht einen Anlass mit Bestätigung
    Angenommen ein geprüfter Verein mit Bearbeitungsrecht besteht
    Wenn ich einen Anlass erfasse und ändere
    Dann ist der vergangene Anlass markiert und der nächste Anlass öffentlich sichtbar
    Und ich lösche den Anlass erst nach einer Bestätigung
    Und ein Mitglied ohne Bearbeitungsrecht darf keinen Anlass ändern

  @req-18.1
  Szenario: Ein Anlassbild wird auf dem Dashboard angezeigt und ausgeliefert
    Angenommen ein geprüfter Verein mit Bearbeitungsrecht besteht
    Wenn ich dem Anlass ein Bild hochlade
    Dann wird das Anlassbild auf dem Dashboard angezeigt und für das Vereinsmitglied ausgeliefert

  @req-18.1
  Szenario: Ein Anlass ohne Bild hat eine neutrale Kachel auf dem Dashboard
    Angenommen ein geprüfter Verein mit Bearbeitungsrecht besteht
    Wenn ich einen Anlass ohne Bild für das Dashboard erfasse
    Dann sehe ich die neutrale Anlasskachel auf dem Dashboard
