# language: de
@spec-03
Funktionalität: Engagement aus einer Paket-Anfrage

  @req-8.1
  Szenario: Die Inbox zeigt das Paket der Anfrage
    Angenommen eine neue Paket-Anfrage mit Gegenleistungen vorliegt
    Dann ist die Anfrage in der Inbox des Vereins samt Paket aufgeführt

  @req-8.2
  Szenario: Eine Zusage legt ein Engagement mit dem Stand des Pakets an
    Angenommen eine neue Paket-Anfrage mit Gegenleistungen vorliegt
    Wenn der Verein die Paket-Anfrage annimmt
    Dann enthält das Engagement die Partner, das Paket, den Betrag, die Laufzeit und die Gegenleistungen der Zusage
    Und eine spätere Paketänderung verändert das Engagement nicht

  @req-8.3
  Szenario: Ein unveröffentlichtes Engagement sehen nur die Beteiligten
    Angenommen eine neue Paket-Anfrage mit Gegenleistungen vorliegt
    Wenn der Verein die Paket-Anfrage annimmt
    Dann sehen Verein und Sponsor das Engagement, aber keine andere Organisation und keine öffentliche Ansicht

  @req-8.4
  Szenario: Vor einer Zusage entsteht kein Engagement
    Angenommen eine neue Paket-Anfrage mit Gegenleistungen vorliegt
    Dann besteht vor der Zusage kein Engagement für die Anfrage
    Wenn der Verein die Paket-Anfrage ablehnt
    Dann besteht weiterhin kein Engagement für die Anfrage
