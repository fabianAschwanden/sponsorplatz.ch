# Betrieb

Wie die Plattform auf der VPS läuft, wie sie dorthin kommt und was bei einer Störung zu tun ist. Anforderungen dazu: Spec 01, Requirements 3 bis 9.

Stand 25.12.2026: Die Plattform läuft seit dem 28.11.2026 hinter dem Vorschau-Schutz mit Demodaten. Deploy und Rollback sind erprobt. Abschnitte mit dem Vermerk «noch offen» beschreiben den geplanten Weg, nicht einen erprobten; offen ist vor allem die Sicherung ausserhalb des Servers (Spec 01, Aufgabe 1.11).

## Zwei Instanzen

| | Demo (`instanz: demo`) | Produktion (`instanz: live`) |
| --- | --- | --- |
| App auf der VPS | `sponsorplatz` | `sponsorplatz-live` |
| Datei | `deploy/infomaniak/compose.yml` | `deploy/infomaniak/compose.live.yml` |
| Adresse | `sponsorplatz.apps.urinet.ch` | `sponsorplatz.ch`; Prüfadresse `sponsorplatz-live.apps.urinet.ch` (immer `noindex`) |
| Daten | Demodaten, Konten mit bekannten Passwörtern | echte Daten, eigene Datenbank und eigene Medien |
| Profil | `prod,demo` | fest `prod` |
| Zugang | immer hinter dem Vorschau-Schutz | Vorschau-Schutz bis zur Abnahme (Spec 06), danach öffentlich |
| Secrets, Variablen | ohne Vorsatz | mit Vorsatz `LIVE_`, Secrets in der Umgebung `produktion` |

Beide Instanzen teilen sich nur den Server und den Workflow. `www.sponsorplatz.ch` leitet dauerhaft auf die Domain ohne `www`, `/sca` und alles darunter auf `https://sca.urinet.ch`. In die Produktion kommt nur ein Stand, der gerade in der Demo läuft; der Deploy prüft das.

## Aufbau

| Baustein | Festlegung |
| --- | --- |
| Dienste | `app` (Spring Boot, uid 1001, nur lesbar) und `db` (PostgreSQL 17, nur im internen Netz) |
| Volumes | `db` (Daten von PostgreSQL), `daten` (unter `/daten`: `medien/` und `sicherung/`) |
| Geheimnisse | je eine Datei unter `/run/secrets/`: `db_password`, `smtp_password`, `admin_password`, `drossel_schluessel` |
| Prüfpfad | `/livez` auf dem Anwendungs-Port, ohne Anmeldung. Actuator liegt auf Port 9090 und ist von aussen nicht erreichbar |
| Speicherbudget | je Instanz `app` 768 MiB, `db` 256 MiB, zusammen 1.0 CPU |
| Vorschau | Basic-Auth und `noindex` am Reverse-Proxy, solange `SITE_MODE` nicht `oeffentlich` ist |

Alles steht in `deploy/infomaniak/compose.yml` und `compose.live.yml`. `DeployHaertungTest` prüft die Demo bei jedem Testlauf, `DeployInstanzenTest` hält die Produktion bis auf Namen, Profil und Router gleich.

## Deploy

Ein Deploy geht nur über den Workflow «Infomaniak Deploy». Niemand ändert auf dem Server von Hand: Sonst weicht der Server vom Repo ab, und niemand weiss, was läuft.

1. Der Stand liegt auf `main`, und die CI für genau diesen Commit ist grün.
2. Workflow von Hand starten (`gh workflow run infomaniak-deploy.yml --ref main`) oder ein Tag `v…` auf einen Commit von `main` setzen. Beides geht in die Demo. In die Produktion: danach `gh workflow run infomaniak-deploy.yml --ref main -f instanz=live`, dann den Lauf freigeben.
3. Der Workflow prüft Budget, CI und Geheimnisse, baut beide Images, schickt das Bundle und prüft danach von aussen.

Der Lauf ist rot, wenn eine Prüfung scheitert. Was die Meldung bedeutet:

| Meldung | Bedeutung | Was tun |
| --- | --- | --- |
| «Kein grüner CI-Lauf» | Die CI auf `main` läuft noch oder ist rot | abwarten oder `gh workflow run ci.yml --ref main`, dann neu auslösen |
| «Summe über dem Speicherbudget» | Limits in `compose.yml` liegen über dem Budget | Limits senken, oder das Budget bewusst anheben (Workflow, `tech.md`, Test) |
| «In der Demo läuft …, nicht …» | Dieser Stand war noch nicht in der Demo | zuerst die Demo deployen und prüfen, dann die Produktion |
| «hat nicht die erwartete Form» | ein Secret ist zu kurz oder enthält unerlaubte Zeichen | Secret neu setzen |
| «abgelehnt … Compose-Policy» | Der Server lehnt `compose.yml` ab; auf dem Server ist nichts geändert | `compose.yml` anpassen, nie die Policy |
| «Domain vor dem Deploy» ist rot | Zertifikat oder DNS der Domain stimmt nicht, `LIVE_HOST_APP` ist falsch, oder die Demo antwortet nicht (die Meldung nennt die Adresse); auf dem Server ist nichts geändert | siehe «Produktion einrichten und auf die Domain umschalten» |
| «/livez liefert … nicht 200» | Die Anwendung startet nicht, oder die Adresse in `LIVE_HOST_APP` ist nicht erreichbar | der Workflow hat schon zurückgerollt; Ursache im Log der Anwendung suchen (Zugang zum Server) |
| «App N ist nicht gesund» | Eine andere App der VPS antwortete vor dem Deploy dreimal (Abstand 30 Sekunden, je 15 Sekunden Wartezeit) nicht gesund (HTTP 403 der Länder-Sperre zählt als «gesperrt, nicht prüfbar»); auf dem Server ist nichts geändert | einmal nach zwei Minuten wiederholen (`gh run rerun <id>`). Scheitert es erneut: kein weiterer Deploy, die VPS prüfen |
| «App N ist nach dem Deploy nicht gesund» | Eine andere App antwortete nach dem Deploy dreimal nicht; der Workflow hat automatisch auf den vorherigen Stand zurückgerollt (die Datenbank bleibt auf dem neuen Schema) | nicht wiederholen, zuerst die VPS und die betroffene App prüfen |

## Produktion einrichten und auf die Domain umschalten
Gilt für die Instanz `live` (Spec 01: 3.1 und 3.3), noch nicht erprobt.

**Einrichten, ohne dass jemand etwas davon merkt:**

1. Im Infra-Repo sind `sponsorplatz-live` mit Deploy-Key, Domain und Sicherung eingetragen und ausgerollt.
2. Die Umgebung `produktion` im Repo verlangt eine Freigabe und enthält die Secrets `LIVE_…` (Tabelle unten).
3. Den Stand in der Demo deployen und prüfen, dann denselben Commit mit `instanz: live` deployen. Die Produktion läuft jetzt auf ihrer Prüfadresse `sponsorplatz-live.apps.urinet.ch`.
4. Dort prüfen: Anmeldung mit dem Verwaltungskonto, leere Datenbank, Sicherung der folgenden Nacht.

**DNS umstellen:**

1. A-Records von `sponsorplatz.ch` und `www` auf die VPS, AAAA-Records löschen; MX und TXT bleiben. Warten, bis beide Namen auf die VPS zeigen. AAAA prüft kein Workflow, also von Hand (`dig AAAA sponsorplatz.ch`).
2. Mit `instanz: live` deployen (kurz davor nicht mehrfach: jeder Versuch vor der Umstellung zählt beim Limit der Zertifikatsstelle). Erst damit holt der Reverse-Proxy die Zertifikate.
3. Im Browser prüfen: `sponsorplatz.ch` und `www.sponsorplatz.ch` haben ein gültiges Zertifikat, und die Domain verlangt den Vorschau-Zugang. Bis Schritt 5 prüft das kein Workflow.
4. Repo-Variable setzen: `gh variable set LIVE_HOST_APP --body sponsorplatz.ch`.
5. Nochmals mit `instanz: live` deployen. Links in E-Mails und in der Sitemap nennen jetzt die Domain. Geprüft werden nach Deploy und Rollback die Domain, die Weiterleitungen von `www` und `/sca` und weiterhin die Prüfadresse. Stimmen Zertifikat oder DNS der Domain nicht, bricht der Schritt «Domain vor dem Deploy» ab, bevor sich auf dem Server etwas ändert. Falsche Weiterleitungen oder ein fehlender Schutz fallen erst nach dem Deploy auf und lösen den Rollback aus.
6. Die externe Überwachung von `/livez` um `https://sponsorplatz.ch/livez` ergänzen.

Zurück geht es mit `gh variable delete LIVE_HOST_APP` und einem Deploy; danach die Domain wieder von Hand prüfen. Der Vorschau-Schutz bleibt von all dem unberührt, er hängt an `LIVE_SITE_MODE` zum Zeitpunkt des Deploys.

**Ist die Produktion schon öffentlich,** geht dieser Rückweg nur zusammen mit `gh variable set LIVE_SITE_MODE --body vorschau`: Öffentlich läuft sie nur auf der Domain, der Deploy bricht sonst ab. Die Seite ist dann für alle gesperrt, bis beide Variablen wieder stimmen.

Muss trotz eines Fehlers an der Domain dringend eine Korrektur live, gilt derselbe Rückweg: Variable löschen (öffentlich: auch auf `vorschau` stellen) und deployen. Ist die Domain wieder in Ordnung, die Variable erneut setzen und nochmals deployen.

Schritt 2 und 5 deployen meist denselben Commit. «Infomaniak Rollback» setzt dann zwar zurück, endet aber rot mit «derselbe Stand wie vorher», und Links zeigen wieder auf die Prüfadresse. In diesem Fall nicht zurückrollen, sondern den Rückweg oben nehmen.

## Rollback

Der Workflow rollt selbst zurück, wenn nach dem Umschalten eine Prüfung scheitert.

**Ein Rollback setzt die Images zurück, nicht die Datenbank.** Darum gilt für jede Migration: nur additiv. Eine Spalte kommt in einem Deploy dazu; die alte fällt frühestens im nächsten weg, wenn kein Rollback mehr auf sie angewiesen ist. Ein Upgrade von PostgreSQL läuft als eigener Deploy nach einer frischen Sicherung.

Von Hand zurückrollen, etwa wenn ein Fehler erst nach dem Deploy auffällt:

```sh
gh workflow run infomaniak-rollback.yml --ref main                    # Demo
gh workflow run infomaniak-rollback.yml --ref main -f instanz=live    # Produktion, mit Freigabe
gh run watch
```
Der Workflow «Infomaniak Rollback» setzt alle Dienste auf die Images des vorherigen Deploys zurück und prüft danach von aussen wie der Deploy (erprobt am 28.11.2026, Aufgabe 1.10). Zurück auf den aktuellen Stand kommt man mit einem neuen Deploy. Deploy und Rollback laufen nie gleichzeitig.

Welcher Stand läuft, zeigt der Kopf `X-App-Version` (kurzer Commit) der Antwort von `/livez`.

**Nach einem Wechsel von `LIVE_SITE_MODE` nicht zurückrollen:** Der Server stellt auch die Einstellungen des Vorgängers her. Die öffentliche Seite wäre wieder gesperrt, eine gesperrte wieder offen. Stattdessen die Variable setzen und deployen.

Ein Live-Lauf, der auf die Freigabe wartet, kann andere Deploys aufhalten. Nicht mehr gewollte Läufe ablehnen.

Beim allerersten Deploy gibt es keinen Vorgänger und damit keinen Rollback.

## Geheimnisse setzen und wechseln

Geheimnisse stehen nur als GitHub-Secrets im Repo und als Dateien auf dem Server. Sie gehören nie in eine Datei des Repos, in einen Chat oder in eine Befehlszeile.

```sh
gh secret set DB_PASSWORD        # fragt verdeckt
gh secret set PREVIEW_PASSWORD
```

Der Workflow prüft die Form jedes Werts, bevor er etwas an den Server schickt (`.github/scripts/schreibe_env.py`, Schritt «Geheimnisse und Variablen vorhanden»).

Die Produktion liest dieselben Namen mit dem Vorsatz `LIVE_` (`LIVE_DB_PASSWORD`, `LIVE_SITE_MODE` …), ihre Secrets liegen in der Umgebung `produktion` (`gh secret set LIVE_DB_PASSWORD --env produktion`). Der Deploy nimmt nie den Wert der Demo: Fehlt ein Pflichtwert, bricht er ab; sonst gilt der sichere Standard (Vorschau, keine Mails). Gemeinsam sind nur `INFOMANIAK_HOST`, `INFOMANIAK_KNOWN_HOSTS`, `INFOMANIAK_ANDERE_APPS_HEALTH`, `PREVIEW_USER` und `BETREIBER_…`.

**Personendaten und fremde Adressen sind Secrets, nie Variablen:** GitHub druckt die Variablen jedes Schritts ins Log, und die Logs sind öffentlich.

| Art | Name | Bemerkung |
| --- | --- | --- |
| Variable | `INFOMANIAK_HOST`, `INFOMANIAK_KNOWN_HOSTS` | Server und sein Host-Schlüssel; ohne `INFOMANIAK_HOST` läuft der Workflow nicht |
| Variable | `SITE_MODE` | `vorschau` (Standard) oder `oeffentlich`; `oeffentlich` gibt es nur für die Produktion (`LIVE_SITE_MODE`), die Demo lehnt es ab |
| Variable | `LIVE_HOST_APP` | nur Produktion, Hauptadresse: ohne Variable die Prüfadresse, sonst nur `sponsorplatz.ch`; siehe «Produktion einrichten und auf die Domain umschalten» |
| Variable | `SPONSORPLATZ_PROFILE` | nur Demo: `prod` (Standard) oder `prod,demo`; die Produktion läuft fest mit `prod` |
| Variable | `PREVIEW_USER` | Benutzer der Vorschau |
| Variable, Secret | `SMTP_HOST`, `SMTP_PORT` (Variablen), `SMTP_USER` (Secret) | optional: ohne sie bleibt der Mailversand aus |
| Variable | `MAIL_LIVE` | `false` (Standard) oder `true`; siehe «Mailversand» |
| Secret | `MAIL_TEST_EMPFAENGER` | optional: eine Adresse, an die Mails gehen, solange `MAIL_LIVE` aus ist |
| Secret | `BETREIBER_NAME`, `BETREIBER_ANSCHRIFT` | Pflicht für `LIVE_SITE_MODE=oeffentlich` (Spec 06 Req 2.2): ohne beide bricht der Deploy ab, und die App startet öffentlich nicht; Zeilen der Anschrift erscheinen mit «, » verbunden |
| Secret | `BETREIBER_UID`, `BETREIBER_KONTAKT` | optional: UID der Form `CHE-123.456.789`, Kontakt-Adresse (sonst verweist das Impressum aufs Kontaktformular) |
| Secret | `INFOMANIAK_ANDERE_APPS_HEALTH` | optional: Prüfadressen der anderen Apps, durch Leerzeichen getrennt. Die andere Instanz von Sponsorplatz gehört nicht hinein, die prüft der Workflow selbst |
| Secret | `INFOMANIAK_SSH_KEY` | Deploy-Key der App |
| Secret | `DB_PASSWORD` | 24 bis 128 Zeichen aus Buchstaben, Ziffern, Unterstrich, Punkt und Bindestrich |
| Secret | `PREVIEW_PASSWORD` | mindestens 12 Zeichen, ohne Anführungszeichen und Rückstrich |
| Secret | `SPONSORPLATZ_ADMIN_EMAIL` | erster Verwaltungszugang; in der Produktion Pflicht. Secret statt Variable, weil die Logs öffentlich sind |
| Secret | `ADMIN_PASSWORD` | mindestens 16 Zeichen; nötig, sobald `SPONSORPLATZ_ADMIN_EMAIL` gesetzt ist |
| Secret | `DROSSEL_SCHLUESSEL` | Pflicht, 32 bis 128 Zeichen aus Buchstaben und Ziffern (`openssl rand -hex 32`); Schlüssel für den Prüfwert der Client-Adresse in der Drosselung der öffentlichen Formulare |
| Secret | `SMTP_PASSWORD` | nötig, sobald `SMTP_HOST` gesetzt ist |

| Geheimnis | Wechsel |
| --- | --- |
| `PREVIEW_PASSWORD` | Secret neu setzen, Deploy auslösen. Wirkt sofort |
| `SMTP_PASSWORD` | zuerst im Postfach ändern, dann Secret setzen und deployen |
| `ADMIN_PASSWORD` | wirkt nur, solange es zur Adresse in `SPONSORPLATZ_ADMIN_EMAIL` kein Konto gibt. Eine andere Adresse legt ein zweites Verwaltungskonto an. Später ändert die Person ihr Passwort in der Anwendung |
| `DROSSEL_SCHLUESSEL` | jederzeit: Secret setzen, deployen. Die Zähler der laufenden Stunde beginnen dann neu |
| `DB_PASSWORD` | **nicht allein über das Secret.** PostgreSQL übernimmt das Passwort nur beim Anlegen der Datenbank. Wechsel: Passwort in der Datenbank ändern (`ALTER ROLE`), dann Secret setzen und deployen. Noch offen: als erprobter Ablauf beschreiben |
| Deploy-Key | neuen Key im Infra-Repo eintragen und ausrollen, dann `INFOMANIAK_SSH_KEY` setzen |

## Sicherung

- Die Anwendung schreibt jede Nacht um 02:00 einen Dump nach `/daten/sicherung/` und behält drei Tage.
- Die zentrale Sicherung (Site `sponsorplatz` in maintenance) holt das Volume `daten` täglich über den Sicherungszugang der VPS ab und legt es mit restic verschlüsselt ab. Bei mehreren Volumes gibt der Zugang nur `<app>_daten` heraus; das Volume `db` verlässt den Server nicht, der Dump genügt. In Betrieb seit 26. Dezember 2026; erste Sicherung und Restore-Probe bestanden (`protokoll-wiederherstellung.md`). Für die Produktion gilt dasselbe mit der Site `sponsorplatz-live`; noch offen, bis sie läuft.
- Die monatliche Restore-Probe von maintenance spielt den jüngsten Dump in ein leeres PostgreSQL 17 ein. Sie prüft die Endmarke, das Alter (höchstens 50 Stunden) und die Zahl der Tabellen.
- Ist der jüngste Dump älter als 26 Stunden, meldet die Überwachung das (siehe «Überwachung»).

## Überwachung
Eingerichtet mit Aufgabe 1.12; die Regeln liegen ausserhalb dieses Repos bei der Überwachung der VPS.

| Was | Wie | Meldung |
| --- | --- | --- |
| Container laufen | Überwachung der Container auf der VPS | Alarm, wenn ein Dienst der App nicht läuft |
| Seite von aussen erreichbar | externe Prüfung von `/livez` alle 5 Minuten | Mail und Push nach 10 Minuten ohne Antwort |
| Sicherung | Alter des jüngsten Dumps in `/daten/sicherung/` | Alarm über 26 Stunden |

Bei einer Meldung: zuerst `curl -sI https://sponsorplatz.apps.urinet.ch/livez` (Demo) oder `https://sponsorplatz-live.apps.urinet.ch/livez` (Produktion) aufrufen (200 und `X-App-Version`). Antwortet die Seite nicht und lief kurz vorher ein Deploy, zurückrollen; sonst die VPS prüfen.

## Mailversand
- Ohne `SMTP_HOST` verschickt die Plattform keine Mails.
- Mit `SMTP_HOST` und `MAIL_LIVE=false` (Standard) gehen Mails nur an den Test-Empfänger: zuerst den aus den Plattform-Einstellungen der Verwaltung, sonst `MAIL_TEST_EMPFAENGER`. Ist keiner gesetzt, wird die Mail übersprungen und nur im Log vermerkt.
- `MAIL_LIVE=true` schickt Mails an die echten Empfänger. Der Deploy lehnt das ab ohne `SMTP_HOST` und zusammen mit dem Profil `demo`, weil sonst Mails an die Adressen der Demo-Konten gingen. Darum geht es nur in der Produktion (`LIVE_MAIL_LIVE`), nach der Abnahme (Spec 06).
- Die Anwendung meldet beim Start im Log, ob der Live-Modus an ist.

## Wiederherstellung

Lokal erprobt mit `deploy/backup/wiederherstellung-lokal.sh`: Das Skript startet die Plattform mit Demodaten, wartet auf den Dump der Anwendung, spielt ihn in eine zweite, leere Installation ein, vergleicht die Zeilenzahlen der Kerntabellen und startet die Anwendung auf dem zurückgespielten Stand. Es braucht nur Docker.

Auf dem Server. `<app>` ist `sponsorplatz` für die Demo und `sponsorplatz-live` für die Produktion; **nie mischen**, sonst landen Demo-Konten mit bekannten Passwörtern in der Produktion. Diesen Weg erprobt die Wiederherstellungs-Probe der Abnahme 6.5 (`docs/abnahme/6.5-checkliste.md`, Abschnitt 3). Er schreibt in Live-Daten: Was seit dem Dump dazukam, geht verloren.

1. **Stand holen:** auf dem Mac mit den restic-Variablen aus dem README von maintenance den Snapshot wählen und als Archiv auf die VPS legen. Infra-README «Daten zurückspielen» zeigt den Aufruf mit `restic dump … latest:/tmp/hosting-ops/<app>/files/daten /`.
2. **Vorher sichern:** Den aktuellen Inhalt des Volumes `daten` als Archiv unter `/root` ablegen, wie im Infra-README.
3. **Anwendung stoppen:** nur den Dienst `app`, die Datenbank läuft weiter. Die Sperre `/srv/apps/<app>/.lock` halten, damit kein Deploy und keine Sicherung dazwischenkommt.
4. **Dump einspielen:** den jüngsten `sicherung/sponsorplatz_backup_*.sql` aus dem Archiv mit `psql -v ON_ERROR_STOP=1 -U sponsorplatz -d sponsorplatz` im Dienst `db` einspielen. Der Dump räumt bestehende Tabellen selbst ab (`--clean --if-exists`).
5. **Medien zurück:** `medien/` aus dem Archiv ins Volume `daten` kopieren und die Besitzer wie vorher setzen.
6. **Starten und prüfen:** `app` starten. Die Anwendung prüft beim Start das Schema gegen die Migrationen und startet nicht, wenn es nicht passt. Danach `/livez` mit 200, Anmeldung, ein Medienbild und die Zeilenzahlen der Kerntabellen gegen den Stand vor dem Ausfall, soweit bekannt.

Den genauen Ablauf auf dem Server führt Fabian aus; die Befehle stehen nicht in diesem öffentlichen Repo.

Ein Dump passt zu dem Stand der Anwendung, der ihn geschrieben hat, und zu jedem späteren. Zu einem älteren Stand passt er nur, solange die Migrationen dazwischen additiv waren.

## Vorschau und Öffentlichschalten

- `SITE_MODE=vorschau` (Standard): Die Seite verlangt den Vorschau-Zugang, Suchmaschinen sehen `noindex`. Der Deploy prüft beides.
- Das Profil `demo` legt Konten mit bekannten Passwörtern an, darunter eine Plattform-Verwaltung. Es darf nur hinter dem Vorschau-Schutz laufen. Der Deploy lehnt `oeffentlich` für die Demo ab und lässt das Profil `demo` in der Produktion nicht zu.
- Öffentlich wird nur die Produktion: nach der DNS-Umstellung (`LIVE_HOST_APP=sponsorplatz.ch`) und der Abnahme `LIVE_MAIL_LIVE=true` und `LIVE_SITE_MODE=oeffentlich` setzen und deployen (Spec 06, 6.6). Die Demo bleibt hinter dem Vorschau-Schutz.
