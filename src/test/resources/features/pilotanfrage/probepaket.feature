# language: de
@spec-03
Funktionalität: Probepaket aus einer Pilot-Anfrage übernehmen

  @req-7.1
  Szenario: Eine zugesagte Vereinsanfrage stellt ihr Probepaket als Entwurf bereit
    Angenommen eine neue Pilot-Anfrage für eine freigeschaltete Region vorliegt
    Und die Anfrage enthält ein Probepaket
    Wenn die Verwaltung die Anfrage zusagt
    Dann liegt das Probepaket als Entwurf bereit und ist noch kein Paket

  @req-7.1
  Szenario: Eine Vereinsanfrage ohne Probepaket erzeugt keinen Entwurf
    Angenommen eine neue Pilot-Anfrage für eine freigeschaltete Region vorliegt
    Wenn die Verwaltung die Anfrage zusagt
    Dann ist kein Probepaket-Entwurf vorhanden

  @req-7.2
  Szenario: Erst nach der Bestätigung legt der Verein das Paket an
    Angenommen eine neue Pilot-Anfrage für eine freigeschaltete Region vorliegt
    Und die Anfrage enthält ein Probepaket
    Und die Verwaltung die Anfrage zusagt
    Wenn der Verein den Paketentwurf bestätigt
    Dann ist das bestätigte Probepaket gespeichert und der Entwurf übernommen
