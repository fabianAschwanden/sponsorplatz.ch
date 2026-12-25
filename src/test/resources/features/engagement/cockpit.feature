# language: de
@spec-04
Funktionalität: Wirkung im Cockpit

  @req-2.1 @req-2.2 @req-2.3
  Szenario: Der Sponsor sieht die Engagement-Kette und die Summe ohne Vertrag
    Angenommen ein Sponsor hat zwei Engagements und Kontakte mit festen Status
    Wenn der Sponsor das Cockpit öffnet
    Dann zeigt das Cockpit die Wirkung je Engagement und zusammengezählt
    Und Kontakte ohne Engagement erscheinen separat und ohne Personendaten

  @req-4.1 @req-4.2 @req-4.3
  Szenario: Agentur und Marke sehen ihre freigegebenen Ansichten
    Angenommen eine Agentur hat eine Marke, ein Engagement und Kontakte
    Wenn die Agentur ihre Übersicht öffnet
    Dann sieht die Agentur Anfragen, Engagements und Kontakte an einem Ort
    Wenn die Marke das Agentur-Cockpit öffnet
    Dann sieht die Marke Kennzahlen je Marktgebiet ohne Personendaten
    Und der Zugriff auf Kontakte und eine fremde Marke bleibt verborgen
