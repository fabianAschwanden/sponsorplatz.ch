# Design Document — 03 Vereins- und Agenturwerkzeug

## Overview
Der Weg einer Organisation hat fünf Stationen: Pilot-Anfrage, Prüfung, Zugang, Angebot (Profil und Pakete),
Zusage (Anfrage und Engagement). Die ersten drei ersetzen die direkte Registrierung für neue Organisationen;
`/registrieren` bleibt für Eingeladene. Vorhandenes wird angepasst (Prüfung, Einladung, Marktplatz, Anfrage),
Neues entsteht in eigenen Fachbereichen (`pilotanfrage`, `gegenleistung`, Engagement).

Die Startseite der Vorschau wird das Template der Startseite der Plattform; ihre Demos bleiben Demos, bis die
echten Funktionen stehen.

### Startseite
Am 30.11.2026 hat Fabian entschieden, die Startseite zu vereinfachen und ihren Inhalt gezielt für Vereine auszurichten; dies weicht bewusst von Spec 03, Requirement 16.1 ab.

## Components and Interfaces
| Fachbereich | Art | Inhalt |
| --- | --- | --- |
| `pilotanfrage` | neu, hexagonal | Anfrage annehmen, Liste für die Verwaltung, Zusage und Absage, Vormerken |
| `gegenleistung` | neu, hexagonal | Katalog der Typen, Gegenleistungen eines Pakets, Aktivierbarkeit |
| `engagement` (`domain`, `application`, `adapter`) | neu, hexagonal, im bestehenden Paket | Engagement als Objekt, entsteht bei der Zusage |
| `organisation` | Bestand, angepasst | Profil (Sportart, Mitgliederzahl, Region), Sponsor-Art, Marke, Marktgebiet, Programme |
| `admin` | Bestand, angepasst | Prüfung mit Grund und Protokoll |
| `einladung` | Bestand, angepasst | Einladung der Eigentümerin einer neuen Organisation |
| `projekt` | Bestand, angepasst | Paket verweist auf Gegenleistungen; Formular für Anlässe; separate Paketsuche, bestehender Marktplatz bleibt unverändert |
| `anfrage` | Bestand, angepasst | Zusage ruft den Anwendungsfall «Engagement anlegen» auf |
| `home` | Bestand, angepasst | Startseite als neues Template |

### Adressen
| Adresse | Inhalt | Zugang |
| --- | --- | --- |
| `/` | Startseite | öffentlich |
| `/pilot` | Pilot-Anfrage absenden | öffentlich, gedrosselt |
| Liste der Pilot-Anfragen | Zusage, Absage mit Grund | `PLATFORM_ADMIN` |
| `/paketsuche` | Pakete nach Region, Sportart, Aktivierbarkeit, Freitext | geprüfte Sponsoren, Stufe 2 der Region |

### Pilot-Anfrage und Zugang
1. Das Formular speichert die Anfrage mit Einwilligung (Zeitpunkt und Wortlaut).
2. Die Verwaltung sagt zu oder ab. Eine Absage braucht einen Grund.
3. Die Zusage legt die Organisation mit den Angaben der Anfrage an (Status geprüft), lädt die Kontaktperson als
   Eigentümerin ein und legt ein enthaltenes Probepaket als Entwurf ab.
4. Ist die Region nicht im Pilot, wird die Anfrage vorgemerkt und die Kontaktperson informiert.

Doppelte Anfragen: Schlüssel ist (E-Mail, Organisation, Rolle) innert 10 Minuten; die bestehende wird
aktualisiert.

### E-Mail-Bestätigung
`GET /verifizieren` zeigt ohne Token und bei ungültigem oder abgelaufenem Token das Formular zum erneuten Anfordern.
Die Anfrage normalisiert die E-Mail wie die Registrierung und sperrt das gefundene Konto pessimistisch, damit
parallele Anfragen nur einen Token ausstellen. Der Ausstellungszeitpunkt ergibt sich aus dem vorhandenen Ablaufdatum
minus der Gültigkeitsdauer des Tokens; ein Ablaufdatum mehr als 23 Stunden und 55 Minuten in der Zukunft bedeutet,
dass der Token in den letzten fünf Minuten ausgestellt wurde.
Der neue Token ersetzt den bisherigen. Die Antwort verrät nicht, ob ein Konto gefunden wurde; nur für aktive,
unbestätigte Konten wird ein Ereignis publiziert. Ein asynchroner `AFTER_COMMIT`-Listener versendet die Mail und
protokolliert bei einem Fehler nur die Benutzer-ID. Es ist keine Schemaänderung nötig.

### Prüfung und Sichtbarkeit
«Nichts Ungeprüftes ist sichtbar» wird an einer Stelle durchgesetzt: Abfragen für öffentliche Seiten und für
andere Organisationen filtern auf geprüfte Organisationen. Das betrifft Marktplatz, Projekte, Pakete,
Schaufenster und Suche. Eigene Inhalte sieht eine ungeprüfte Organisation weiter.

### Gegenleistungen
Der Katalog ist eine Tabelle mit festem Start (zehn Typen). `aktiv` gehört zum Typ. Aktivierbarkeit ist
abgeleitet, nicht gespeichert. Die Freitext-Spalte `gegenleistungen` am Paket bleibt in der Datenbank, bis eine
spätere Migration sie entfernt (`tech.md`, Regel 1).

### Engagement
Die Zusage einer Anfrage legt ein Engagement an und kopiert die Gegenleistungen des Pakets (Stand der Zusage).
Spätere Änderungen am Paket ändern das Engagement nicht. Bestehende angenommene Anfragen werden einmalig in
Engagements überführt.

Ein Engagement setzt gemäss Spec 03, Requirement 8.2 ein Paket voraus. Angenommene Kontakt-Anfragen ohne Paket
werden deshalb nicht überführt und erzeugen bei Annahme kein Engagement. Sie erscheinen auch nicht mehr in den
öffentlichen Engagement-Ansichten, die aus den veröffentlichten Engagement-Datensätzen lesen.

### Suche
Die Paketsuche steht separat unter `/paketsuche`; der bestehende Marktplatz bleibt unverändert, damit dessen
vorhandene Projekt- und Volltextsuche geschützt bleibt. Filter sind Region, Sportart oder Bereich und
Aktivierbarkeit (standardmässig eingeschaltet). Nur angemeldete Mitglieder geprüfter Sponsororganisationen
können die Ergebnisse abrufen.

Der Freitext wird lokal in Wörter zerlegt und gegen die Sportarten-Aliase sowie das lokale PLZ-Verzeichnis
geprüft; erkannte Sportart und Ort werden als entfernbare Filter angezeigt, der Rest bleibt Volltext. Es gibt
keine externe Abfrage und kein Sprachmodell. Treffer werden nach PLZ in freigeschaltete Regionen eingeordnet
und seitenweise mit den aktiven Gegenleistungen geladen. Ungeprüfte Vereine und Regionen ohne Stufe 2 bleiben
ausgeschlossen; eine direkt gewählte Region ohne Stufe 2 antwortet mit 404.

### Drosselung
Ein Zähler je Formular und Prüfwert der IP-Adresse (IPv4 ganz, IPv6 auf /64 gekürzt, mit Salz gehasht), dazu ein
Gesamtzähler je Formular. Einträge älter als ein Tag werden entfernt. Die Drosselung am Reverse Proxy
(Spec 01) bleibt die äussere Schicht.

Die Pilot-Anfrage und das Kontaktformular teilen die Tabelle `formular_drosselung`. Gespeichert wird ein
HMAC-SHA256 der Client-Adresse; eine Zeilensperre je Formular serialisiert Zählung und Eintrag, damit parallele
Anfragen das Limit nicht überschreiten. Für die Benachrichtigung dient der zweistellige PLZ-Präfix als PLZ-Kreis.
Der HMAC-Aufruf liegt in `shared.crypto`; ARCH-23 beschränkt `javax.crypto` auf dieses Paket und den Payment-Adapter.

## Data Models
| Tabelle | Stand | Spalten (Auszug) |
| --- | --- | --- |
| `pilot_anfrage` | neu | ID (`UUID`), Rolle, Organisation, Bereich bzw. Sponsor-Art, PLZ, Ort, Kontaktperson, E-Mail, freiwillige Angaben, Probepaket, Status (`NEU`, `ZUGESAGT`, `ABGELEHNT`, `VORGEMERKT`), Grund, eingeladen von (Sponsor), Einwilligungs-ID (`UUID`) |
| `einwilligung` | neu | ID (`UUID`), Bezug (Art und ID `UUID`), Zweck, Wortlaut, Zeitpunkt |
| `formular_drosselung` | neu | ID (`UUID`), Formular, Prüfwert, Zeitpunkt |
| `gegenleistung_typ` | neu | Code, Name, `aktiv` |
| `gegenleistung` | neu | Paket, Typ, Reichweite, Verfügbarkeit, Position |
| `engagement` | neu | Verein, Sponsor, Paket, Laufzeit von und bis, Betrag, Status, veröffentlicht |
| `engagement_gegenleistung` | neu | Engagement, Typ, Reichweite, Verfügbarkeit (Kopie zum Stand der Zusage) |
| `organisation` | angepasst | Sportart, Mitgliederzahl, Region, Sponsor-Art, Marke, Marktgebiet, Programme |

## Error Handling
- Formulare sagen, welche Pflichtangabe fehlt; Eingaben bleiben stehen.
- Bei erreichter Drosselung sagt die Seite, dass es später wieder geht.
- Eine Absage ohne Grund wird abgelehnt.
- Die Suche antwortet in einer Region ohne Stufe 2 mit 404 (Spec 01, 11.2).

## Testing Strategy
| Bereich | Nachweis |
| --- | --- |
| Pilot-Anfrage, Prüfung, Zugang, Gegenleistungen, Engagement, Suche | Cucumber mit `@spec-03`, gegen PostgreSQL |
| Sichtbarkeit Ungeprüfter | Szenarien je betroffene Ansicht: Marktplatz, Projekt, Paket, Suche |
| Startseite | Bildvergleich (manuell), angepasste Tests des Bestands (`HomeControllerTest`, Smoke, axe) |
| Domain-Regeln | JUnit ohne Spring |

Die erste Aufgabe mit neuem Fachbereich ist 2.5. Sie setzt das Muster für alle weiteren.

### Einheitliche Gestaltung nach der Anmeldung
Für Requirement 19 liegen gemeinsame Schrift-, Grund-, Marken- und Knopfregeln in `designsystem.css`. Die
öffentliche Kopfzeile und die angemeldeten Seiten laden dieselbe Datei; `hallenboden.css` behält nur die
Regeln des öffentlichen Layouts. Die angemeldeten Seiten laden zusätzlich `farben.css`; die verbliebenen
`--dash-*`-Variablen sind Verweise auf die gemeinsamen Tokens.

Das Zeichen und die Wortmarke werden ausschliesslich über `templates/fragments/marke.html` ausgegeben. Die
Startseite, ihr Fussbereich und die Seitenleiste verwenden dieses Fragment. Das Favicon enthält eine statische
Version desselben Zeichens, da SVG-Favicons keine Seiten-CSS-Variablen übernehmen.

`DesignsystemLintTest` prüft die Gestaltungs-CSS und HTML-Vorlagen auf feste Farben, alte Schriften und alte
Logo-Referenzen. Druckvorlagen bleiben ausserhalb des Redesigns; Schwarz und Weiss im QR-SVG bleiben als
maschinenlesbare Daten erhalten. `A11ySmokeIT` prüft die angemeldeten Ansichten bei 360 und 1280 px in beiden
Farbschemata, einschliesslich Seitenleisten-Fokus und Scrollrahmen der Benutzertabelle.

Knopf-Farben wechseln ohne Übergangsanimation, damit beim Wechsel des Farbschemas der Kontrast nicht kurzzeitig
unter den WCAG-Grenzwert fällt.

## Open Points
- U2, U3, E6, O1, O5 (Tabelle in `requirements.md`).
- Ob die Liste der Sportarten der Startseite und die Branchen des Bestands zusammengeführt oder nebeneinander
  geführt werden (Requirement 4).
- Wie Regionen aus PLZ entstehen, legt Spec 01, Requirement 11 fest.
