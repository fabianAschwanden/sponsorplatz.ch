# Design Document — 06 Produktivschaltung

## Overview
Die Produktivschaltung ist kein Bauabschnitt, sondern eine Schwelle. Zwei Dinge werden gebaut (Export und
Löschung, die Sperre «ohne Betreiberangaben nicht öffentlich»), der Rest sind Entscheide, Umzüge und Nachweise.

## Components and Interfaces
| Bereich | Art | Inhalt |
| --- | --- | --- |
| `benutzer` | Bestand, angepasst | vollständiger Export; Konto löschen |
| `audit` | Bestand, angepasst | Pseudonymisieren der Einträge einer gelöschten Person |
| `organisation` | Bestand, angepasst | Löschung einer Organisation mit Hinweis auf laufende Engagements |
| `home` | Bestand, angepasst | Rechtsseiten mit den Texten der bisherigen Startseite |
| Deploy-Workflow | Spec 01, erweitert | verweigert `oeffentlich`, solange die Betreiberangaben fehlen |
| `projekt` | Bestand, angepasst | `/robots.txt` richtet Crawling nach dem Modus `oeffentlich` und verweist im öffentlichen Modus auf die Sitemap |

### Export
Der Export enthält alles, was die Plattform zur Person hält: Konto, Mitgliedschaften, Merkliste, gestellte und
erhaltene Anfragen, Nachrichten, Einwilligungen. Kontakte (`lead`) gehören der Organisation, nicht der Person,
die sie bearbeitet; sie stehen im Export der Organisation.

### Löschung
- **Konto:** Die Person verliert den Zugang; Protokolleinträge bleiben mit einem Platzhalter statt der Person.
  Ist die Person die letzte Eigentümerin einer Organisation, sagt die Plattform das vorher.
- **Organisation:** Die Plattform zeigt laufende Engagements an, blockiert die Löschung aber nicht; die Löschung
  ist ein Auftrag an die Verwaltung, kein Knopf (entschieden 25.12.2026).

### Betreiberangaben
Name, Sitz und Kontakt des Betreibers sind Konfiguration der Plattform. Fehlt eine Angabe, zeigen die
Rechtsseiten das nicht als Platzhalter, sondern der Deploy verweigert den Modus `oeffentlich`.

### Ort der echten Daten
Entschieden (E5b, 27.12.2026): Die echten Daten liegen auf dem gemeinsamen Server; es gibt keinen Umzug.
Der folgende Weg galt für einen eigenen Server: gleiches Muster wie in Spec 01, Umzug per Dump und Wiederherstellung, danach
die Domain. Die Vorschau mit Demodaten kann auf dem bisherigen Server bleiben oder entfällt.

### Demodaten entfernen
Entschieden (Fabian, 01.01.2027): Die Produktion ist eine eigene Instanz (Spec 01, 14.6). Ihre Datenbank beginnt
leer, das Profil `demo` ist dort nicht einschaltbar; der erste Verwaltungszugang entsteht aus dem Secret (Spec 01,
8.4). Die Demo läuft getrennt weiter.

## Data Models
Für Aufgabe 6.2 wird die additive Tabelle `organisations_loeschauftrag` ergänzt. Sie speichert Organisation,
Status und Zeitpunkte des Löschauftrags, damit die Verwaltung die verlangten Löschungen nachvollziehbar und
idempotent ausführen kann. Das weicht von der ursprünglichen Annahme «Keine neuen Tabellen» ab; ein Auftrag mit
Status und Ausführungszeitpunkt benötigt einen eigenen dauerhaften Datensatz. Bestehende Tabellen und Migrationen
bleiben unverändert. Bei der Anonymisierung bleiben nur die für den Organisationstyp zwingend erforderlichen
Branchen-Kategorien erhalten; sie enthalten keine Personendaten und erfüllen die bestehende Datenbank-Constraint.
`audit`-Einträge erhalten die Möglichkeit, den Bezug zur Person zu entfernen.

## Error Handling
- Der Export einer Person ohne Daten liefert eine leere, gültige Datei.
- Die Löschung eines Kontos mit offener Eigentümerschaft wird abgelehnt und sagt, was zuerst zu tun ist.

## Testing Strategy
| Bereich | Nachweis |
| --- | --- |
| Export, Löschung, Pseudonymisierung | Cucumber mit `@spec-06` |
| Sperre ohne Betreiberangaben | Cucumber oder JUnit über den Workflow |
| Robots-Regeln und Freigabe über den Security-Filter | JUnit mit beiden Zuständen des Schalters |
| Rechtstexte, Ort der Daten, Abnahme | Protokoll der Abnahme unter `docs/betrieb/` |

## Open Points
- U4, O1 (Tabelle in `requirements.md`).
