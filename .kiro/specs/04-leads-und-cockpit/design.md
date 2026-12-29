# Design Document — 04 Leads und Cockpit

## Overview
Der Fachbereich `lead` entsteht früh und klein: Mit der Beratungsanfrage der Vorteilsseite (Spec 02) braucht es
den Kontakt mit Einwilligung, Quelle und Widerruf (Aufgabe 4.8b). Nachführen, Cockpit, Erinnerung, Anlass-Seite
und Reichweite folgen mit Stufe 3.

Die wichtigste Regel ist die Zugehörigkeit: Ein Kontakt gehört der Organisation, die ihn erzeugt. Der Verein des
Engagements sieht Zahlen, nie Personen. Das gilt ausdrücklich gegen das sonst «kollaborative» Rollenmodell des
Bestands.

## Components and Interfaces
| Fachbereich | Art | Inhalt |
| --- | --- | --- |
| `lead` | neu, hexagonal | Kontakt anlegen (nur mit Einwilligung), Liste und Status für die besitzende Organisation, Widerruf, Zählungen für Dritte |
| `vorteilsseite` | Spec 02, erweitert | Zählung der Reichweite, Teilen ohne Angaben zur Person |
| `anlass` | neu, hexagonal | Anlass veröffentlichen, öffentliche Seite, Wettbewerb, QR-Code; Kontaktübergabe über den Lead-Port |
| `projekt` | Bestand, angepasst | `Event` und `EventRepository` liefern die Anlassdaten und speichern die zusätzlichen Anlassfelder |
| `engagement` | Spec 03, erweitert | Betrag und Laufzeit als Quelle der Kette und der Erinnerung |
| `dashboard`, `anfrage` | Bestand, angepasst | Cockpit des Sponsors, Sammelansichten über die Hierarchie |

### Zugriff auf Kontakte
| Wer | Sieht |
| --- | --- |
| Mitglieder der besitzenden Organisation (G3) | Personen, Status, Quelle |
| Verein des Engagements | Zahl je Quelle und Status |
| Marke der Agentur | Zahl je Agentur und Marktgebiet (entschieden 25.12.2026: nur die Zahl) |
| alle anderen | nichts |

Die Prüfung sitzt in der `application`-Schicht von `lead`; es gibt keinen Anwendungsfall, der Personen ohne
Angabe der besitzenden Organisation liefert.

### Widerruf und Aufbewahrung
Ein Widerruf löscht den Kontakt samt Einwilligung; im Protokoll bleibt ein Eintrag ohne Personendaten. Kontakte
im Status `NEU` werden 12 Monate nach ihrer Entstehung täglich gelöscht; im Protokoll bleibt nur die Anzahl.
Kontakte mit `BERATUNG` oder `KUNDE` bleiben bis zum Widerruf erhalten (entschieden 25.12.2026: O4).

### Kette
Betrag aus dem Engagement; Kontakte, Beratungen und Kunden aus `lead` je Engagement. Summen kommen aus SQL.

### Agentur- und Markensicht
Die Markenansicht ordnet Engagements und Kontaktzahlen den Agenturen zu und gruppiert diese nach ihren
Marktgebieten. Ist eine Agentur mehreren Marktgebieten zugeordnet, erscheinen ihre vollständigen Kennzahlen in
jedem dieser Gebiete; die Gesamtsumme zählt jede Agentur dagegen nur einmal. Kontakte werden ausschliesslich als
Zahlen ausgegeben.

### Erinnerung
Ein täglicher Lauf sucht Engagements, die in 90 Tagen enden und noch keine Erinnerung haben, und erzeugt eine
Benachrichtigung in der Plattform und eine E-Mail. Die Erinnerung wird am Engagement vermerkt, damit sie nur
einmal geht.

### Anlass-Seite
Öffentliche Seite je Anlass mit kurzem Link und QR-Code. Die Teilnahme am Wettbewerb braucht keine Angaben. Wer
seinen Kontakt hinterlässt, tut das über dasselbe Formular und dieselbe Einwilligungsversion wie auf der Vorteilsseite;
genannt wird die Sponsororganisation des Engagements. Eine Kennung bindet Anlass, Verein, Engagement, empfangende
Sponsororganisation, deren Namen, Sprache und Wortlaut an die Anzeige; bei einer Abweichung wird kein Kontakt
angelegt und das Formular mit aktuellem Wortlaut und leerem Häkchen erneut gezeigt.
Die neue hexagonale Fachlogik liegt im Paket `anlass`; dessen Persistence-Adapter verwendet das vorhandene
`EventRepository`, während die Anwendungslogik für Kontakte ausschliesslich den Lead-Port aufruft. Wettbewerbsteilnahmen
enthalten nur Anlass-ID, Losnummer und Erstellungszeit. Öffentliche Formulare verwenden einmalige, kurzlebige
Formular-Token statt Session-CSRF, damit die Seite weder Cookie noch Session benötigt; die vorhandene Drosselung
erhält die Client-Adresse nur zur kurzlebigen Prüfung.

### Reichweite
Ein Zähler je Vorteilsseite, Tag und Art (Aufruf, Aufruf über QR-Code, Beratungsanfrage). Der QR-Code trägt einen
Zusatz in der Adresse, der nur die Herkunft «QR» kennzeichnet. Gespeichert wird nur die Zahl.

## Data Models
| Tabelle | Stand | Spalten (Auszug) |
| --- | --- | --- |
| `lead` | neu | besitzende Organisation, Verein, Engagement, Quelle (`VORTEILSSEITE`, `ANLASS`, `EMPFEHLUNG`), Vorname, Nachname, Kontaktweg, Status (`NEU`, `BERATUNG`, `KUNDE`), Einwilligung (Verweis auf `einwilligung`), erstellt am |
| `reichweite_tag` | neu | Vorteilsseite, Tag, Art, Anzahl |
| `event` | angepasst | öffentlich, Kurzlink, Angebote am Stand, Bezug zum Engagement |
| `engagement` | erweitert | Erinnerung gesendet am |

## Error Handling
- Ein Kontakt ohne Einwilligung wird abgelehnt (Datenbank-Pflichtfeld und Prüfung in der Domain).
- Der Zugriff einer fremden Organisation auf einen Kontakt antwortet mit 404.
- Scheitert die E-Mail der Erinnerung, bleibt die Benachrichtigung in der Plattform; der Versand wird wiederholt.

## Testing Strategy
| Bereich | Nachweis |
| --- | --- |
| Kontakt, Einwilligung, Widerruf, Zugehörigkeit | Cucumber mit `@spec-04`, gegen PostgreSQL; je Szenario zwei Organisationen |
| Kette und Sammelansichten | Cucumber mit festen Zahlen |
| Reichweite ohne Personenbezug | Szenario prüft, dass weder Cookie noch Kennung entsteht; JUnit über das Tabellenschema |
| Anlass-Seite, QR-Code und Wettbewerb | Cucumber `@req-5.1`–`@req-5.3`, PostgreSQL-Integration für Persistenz und Cookie-Verhalten, axe für öffentliche und Verwaltungsseiten |
| Erinnerung | Cucumber mit gestellter Uhr |

## Open Points
- Keine.
- Ob das bestehende CRM (Vereine als Leads des Sponsors) und `lead` (Personen) in einer Ansicht zusammenkommen.
