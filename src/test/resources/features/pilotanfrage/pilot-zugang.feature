# language: de
@spec-03
Funktionalität: Zugang nach der Zusage

  @req-3.1
  Szenario: Eine Zusage legt die geprüfte Organisation und eine Eigentümereinladung an
    Angenommen eine neue Pilot-Anfrage für eine freigeschaltete Region vorliegt
    Wenn die Verwaltung die Anfrage zusagt
    Dann ist die Organisation geprüft und die Kontaktperson als Eigentümerin eingeladen

  @req-3.1
  Szenario: Eine bestehende mitgliedslose Marke wird ohne Bestätigung nicht zugeordnet
    Angenommen eine Pilot-Anfrage für eine bestehende mitgliedslose Marke vorliegt
    Wenn die Verwaltung ohne Markenbestätigung zusagt
    Dann bleibt die Anfrage unverändert und es entsteht keine Einladung an die Marke

  @req-3.2
  Szenario: Eine Einladung kann mit neuer Frist erneut gesendet werden
    Angenommen eine neue Pilot-Anfrage für eine freigeschaltete Region vorliegt
    Und die Verwaltung die Anfrage zusagt
    Wenn die Verwaltung die Einladung erneut sendet
    Dann ist der alte Einladungslink ungültig und der neue sieben Tage gültig

  @req-3.3
  Szenario: Eine Anfrage ausserhalb des Pilots wird vorgemerkt
    Angenommen eine neue Pilot-Anfrage für eine nicht freigeschaltete Region vorliegt
    Wenn die Verwaltung die Anfrage zusagt
    Dann ist die Anfrage vorgemerkt, keine Organisation angelegt und die Kontaktperson informiert

  @req-3.4
  Szenario: Ein abgelaufener Bestätigungslink wird ersetzt und das Konto kann sich anmelden
    Angenommen ein aktives Konto mit abgelaufenem Bestätigungslink besteht
    Wenn die Person einen neuen Bestätigungslink anfordert
    Dann ist der alte Link ungültig und der neue Link bestätigt das Konto
    Und die Person kann sich danach anmelden
