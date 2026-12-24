# language: de
@spec-03
Funktionalität: Sponsor-Arten und Programme

  @req-9.1
  Szenario: Ein bestehender Sponsor ohne Art bleibt gültig
    Angenommen ein bestehender Sponsor hat keine Sponsor-Art
    Dann bleibt das Sponsor-Profil gültig und die Art ist nicht angegeben

  @req-9.2
  Szenario: Eine Agentur muss eine Marke und ein Marktgebiet haben
    Angenommen eine Agentur ohne zugeordnete Marke
    Dann wird das Agentur-Profil abgelehnt

  @req-9.2
  Szenario: Eine Marke kann nicht ihre eigene Agentur sein
    Angenommen eine Marke wird als eigene Agentur zugeordnet
    Dann wird die Zuordnung abgelehnt

  @req-9.3
  Szenario: Eine Agentur nimmt nur an aktiven Programmen ihrer Marke teil
    Angenommen eine Agentur mit einer zugeordneten Marke
    Wenn die Agentur ein aktives Programm ihrer Marke auswählt
    Dann ist die Programmteilnahme gültig
    Wenn die Agentur ein Programm einer anderen Marke auswählt
    Dann wird die Programmteilnahme abgelehnt
