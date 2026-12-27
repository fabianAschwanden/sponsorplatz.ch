# Protokoll: erste Wiederherstellungs-Probe (Spec 01, Aufgabe 1.11)

Stand der Vorschau mit Demodaten, 26. und 27. Dezember 2026. Durchgeführt von Claude im Auftrag von Fabian.
Server-Angaben und Befehle mit Zugangsdaten stehen nicht in diesem öffentlichen Repo.

## 1. Abholen und Ablegen (Req 7.3)

| Schritt | Ergebnis |
| --- | --- |
| Sicherungszugang der VPS für `sponsorplatz` einmal von Hand aufgerufen | gibt nur das Volume `daten` heraus (`medien/`, `sicherung/`), das Volume `db` nicht |
| App und Datenbank während der Kopie | pausiert, danach knapp eine Minute «unhealthy», dann wieder gesund; `/livez` 200 |
| Lauf «Backup Hosting» von maintenance, nur Site `sponsorplatz` | grün, Snapshot `2fa3b60e`, 26 Dateien, 4.2 MiB, verschlüsselt mit restic |

## 2. Restore-Probe von maintenance (Req 7.4, Teil 1)

| Prüfung | Ergebnis |
| --- | --- |
| Snapshot zurückgeholt und mit dem Live-Stand verglichen | 26 identisch, 0 geändert, 0 neu, 0 gelöscht (Medien vollständig) |
| Jüngster Dump | `sponsorplatz_backup_20261226_020000.sql`, 20 h alt (Grenze 50 h), Endmarke vorhanden |
| Dump in ein leeres PostgreSQL 17 eingespielt | 53 von 53 Tabellen |

## 3. Anwendung auf der Kopie (Req 7.4, Teil 2)

Der Dump vom 27. Dezember 2026, 02:00, lokal in eine leere Installation aus `deploy/infomaniak/compose.yml`
eingespielt (Image von `main`, `328804c`, Profil `prod`), danach die Anwendung gestartet.

| Prüfung | Ergebnis |
| --- | --- |
| Zeilenzahlen aller 53 Tabellen laut Dump gegen die Kopie | gleich |
| Kerntabellen | `organisation` 11, `projekt` 11, `sponsoring_paket` 12, `sponsoring_anfrage` 7, `engagement` 5, `medien_asset` 22, `lead` 0 |
| Schema | Flyway: «Successfully validated 77 migrations», «Schema "public" is up to date», keine Migration nötig |
| Anwendung | gesund auf dem zurückgespielten Stand |
| Dauer | Einspielen und Start 32 s |

Die lokale Kopie und der Dump wurden danach gelöscht.

## Noch offen

Die Wiederherstellung auf dem Server selbst (README, «Wiederherstellung») übt die Abnahme 6.5, Abschnitt 3.
