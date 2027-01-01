#!/usr/bin/env bash
# Prüft von aussen, ob der Schutz der App nach Deploy oder Rollback greift.
# Wiederholt wird nur, wenn keine Antwort kommt (Zeitüberschreitung, Verbindungsfehler) oder der
# Reverse-Proxy 502/503/504 meldet: Ein Aussetzer der Verbindung soll keinen Rollback auslösen.
# Eine falsche Antwort (z.B. 200 statt 401) scheitert sofort, damit eine offene Vorschau nicht länger offen bleibt.
# Umgebung: HOST_APP, SITE_MODE (Standard vorschau), PREVIEW_USER, PREVIEW_PASSWORD; SCHUTZ_WWW für «vorab» und «weiterleitungen».
# «vorab» läuft vor dem Deploy: Sind Zertifikate, DNS oder HOST_APP falsch, ändert sich auf dem Server nichts.
# Der Zustand der Anwendung zählt dort nicht, sonst liesse sich eine abgestürzte nicht mehr reparieren.
# Aufruf: schutz_pruefen.sh deploy|rollback|vorab|weiterleitungen
set -u
umfang="${1:-}"
case "$umfang" in deploy|rollback|vorab|weiterleitungen) ;; *) echo "Aufruf: schutz_pruefen.sh deploy|rollback|vorab|weiterleitungen" >&2; exit 2 ;; esac
# Nur eigene Adressen: Der Vorschau-Zugang geht nie an einen anderen Server
if [ -z "${SCHUTZ_BASIS:-}" ]; then
  case "${HOST_APP:-}" in sponsorplatz.apps.urinet.ch|sponsorplatz-live.apps.urinet.ch|sponsorplatz.ch) ;; *)
    echo "::error::HOST_APP «${HOST_APP:-}» ist keine Adresse der Plattform"; exit 1 ;;
  esac
fi
basis="${SCHUTZ_BASIS:-https://${HOST_APP:?HOST_APP fehlt}}"
versuche="${SCHUTZ_VERSUCHE:-3}"
pause="${SCHUTZ_PAUSE:-10}"
fehler=0

umask 077
arbeit=$(mktemp -d); trap 'rm -rf "$arbeit"' EXIT
kopf="$arbeit/kopf"; zugang="$arbeit/zugang"

# hole <Bezeichnung> <curl-Argumente…>: setzt $ist; Kopfzeilen der Antwort liegen in $kopf
hole() {
  local name="$1" v; shift
  for v in $(seq 1 "$versuche"); do
    : > "$kopf"
    ist=$(curl -s -o /dev/null -D "$kopf" --max-time "${SCHUTZ_ZEITLIMIT:-15}" -w '%{http_code}' "$@") || ist=000
    case "$ist" in 000|502|503|504) ;; *) return 0 ;; esac
    echo "$name: Versuch $v von $versuche ohne Antwort der App (HTTP $ist)"
    if [ "$v" -lt "$versuche" ]; then sleep "$pause"; fi
  done
  # Weitere Prüfungen würden den Rollback nur verzögern
  echo "::error::$name → nach $versuche Versuchen keine Antwort der App (HTTP $ist)"
  exit 1
}

# erwarte <Code> <Bezeichnung> <curl-Argumente…>
erwarte() {
  local soll="$1" name="$2"; shift 2
  hole "$name" "$@"
  if [ "$ist" = "$soll" ]; then echo "ok: $name → $ist"
  else echo "::error::$name → $ist, erwartet $soll"; fehler=1; fi
}

# ziel <Bezeichnung> <Adresse>: Location der letzten Antwort. Der Code allein genügt nicht,
# auch die Anwendung leitet unbekannte Pfade weiter (zur Anmeldung).
ziel() {
  local ort
  ort=$(tr -d '\r' < "$kopf" | sed -n 's/^[Ll]ocation: *//p' | tail -n1)
  if [ "$ort" = "$2" ]; then echo "ok: $1 führt nach $2"
  else echo "::error::$1 führt nach «${ort}», erwartet $2"; fehler=1; fi
}

# server <Adresse>: IPv4 des antwortenden Servers, leer ohne Antwort oder ohne gültiges Zertifikat
server() {
  local v ip
  for v in $(seq 1 "$versuche"); do
    if ip=$(curl -4 -s -o /dev/null --max-time "${SCHUTZ_ZEITLIMIT:-15}" -w '%{remote_ip}' "$1/"); then
      echo "$ip"; return 0
    fi
    if [ "$v" -lt "$versuche" ]; then sleep "$pause"; fi
  done
}

echo "Geprüft wird $basis"
if [ "$umfang" = vorab ]; then
  vergleich="${SCHUTZ_VERGLEICH:-https://sponsorplatz.apps.urinet.ch}"
  soll="${SCHUTZ_SERVER:-$(server "$vergleich")}"
  if [ -z "$soll" ]; then
    echo "::error::$vergleich: keine Antwort oder kein gültiges Zertifikat, Vergleich mit der Domain nicht möglich"
    exit 1
  fi
  for adresse in "$basis" "${SCHUTZ_WWW:?SCHUTZ_WWW fehlt}"; do
    ist=$(server "$adresse")
    if [ -z "$ist" ]; then echo "::error::$adresse: keine Antwort oder kein gültiges Zertifikat"; fehler=1
    elif [ "$ist" != "$soll" ]; then echo "::error::$adresse zeigt nicht auf den Server der Plattform (DNS)"; fehler=1
    else echo "ok: $adresse hat ein gültiges Zertifikat und zeigt auf den Server der Plattform"; fi
  done
elif [ "$umfang" = weiterleitungen ]; then
  erwarte 301 "www" "${SCHUTZ_WWW:?SCHUTZ_WWW fehlt}/"; ziel "www" "https://sponsorplatz.ch/"
  erwarte 302 "/sca" "$basis/sca"; ziel "/sca" "https://sca.urinet.ch/"
elif [ "${SITE_MODE:-vorschau}" = vorschau ]; then
  # Zugang über eine Datei, nie in der Befehlszeile
  printf 'user = "%s:%s"\n' "${PREVIEW_USER:-}" "${PREVIEW_PASSWORD:-}" > "$zugang"
  erwarte 401 "/ ohne Zugang" "$basis/"
  if [ "$umfang" = deploy ]; then erwarte 401 "/login ohne Zugang" "$basis/login"; fi
  erwarte 200 "/ mit Zugang" -K "$zugang" "$basis/"
  if [ "$umfang" = deploy ]; then
    # Kopfzeilen der letzten Antwort («/ mit Zugang»)
    if grep -qi '^x-robots-tag:.*noindex' "$kopf"; then echo "ok: noindex gesetzt"
    else echo "::error::X-Robots-Tag: noindex fehlt in der Vorschau"; fehler=1; fi
    # Actuator liegt nicht auf dem Anwendungs-Port: ohne Anmeldung an der Anwendung folgt die Weiterleitung zum Login
    erwarte 302 "Actuator mit Zugang" -K "$zugang" "$basis/actuator/prometheus"
  fi
else
  erwarte 200 "/" "$basis/"
  if [ "$umfang" = deploy ]; then
    # Die Domain soll in Suchmaschinen, die Prüfadresse nie
    noindex=nein; if grep -qi '^x-robots-tag:.*noindex' "$kopf"; then noindex=ja; fi
    soll=ja; if [ "${HOST_APP:-}" = sponsorplatz.ch ]; then soll=nein; fi
    if [ "$noindex" = "$soll" ]; then echo "ok: noindex $noindex"
    else echo "::error::X-Robots-Tag noindex: $noindex, erwartet $soll"; fehler=1; fi
    erwarte 302 "Actuator" "$basis/actuator/prometheus"
  fi
fi
exit "$fehler"
