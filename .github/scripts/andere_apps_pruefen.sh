#!/usr/bin/env bash
# Prüft die Health-Adressen der anderen Apps der VPS (Leerzeichen-getrennt in $ANDERE_APPS).
# Eine App gilt erst als nicht gesund, wenn sie mehrmals hintereinander nicht antwortet:
# ein einzelner Aussetzer der Verbindung von GitHub zur VPS soll keinen Rollback auslösen.
# Adressen erscheinen nie im Log (das Repo und seine Logs sind öffentlich).
# HTTP 403 heisst: Traefik antwortet, die App sperrt aber den Runner (Länder-Sperre geo-ch,
# GitHub-Runner stehen nicht in der Schweiz). Das zählt als «gesperrt, nicht prüfbar», nicht als krank.
# Aufruf: andere_apps_pruefen.sh ["<Zusatz zur Meldung, z.B. nach dem Deploy>"]
set -u
zusatz="${1:-}"
versuche="${ANDERE_APPS_VERSUCHE:-3}"
pause="${ANDERE_APPS_PAUSE:-30}"
fehler=0; nr=0
for url in ${ANDERE_APPS:-}; do
  nr=$((nr + 1)); ok=0
  for v in $(seq 1 "$versuche"); do
    status=$(curl -sS -o /dev/null -w '%{http_code}' --max-time 15 "$url" 2>/dev/null) || true
    case "$status" in
      2??|3??) ok=1; break ;;
      403) ok=2; break ;;
    esac
    echo "App $nr: Versuch $v von $versuche ohne gesunde Antwort (HTTP ${status:-000})"
    if [ "$v" -lt "$versuche" ]; then sleep "$pause"; fi
  done
  if [ "$ok" -eq 1 ]; then echo "ok: App $nr"
  elif [ "$ok" -eq 2 ]; then echo "::notice::App $nr gesperrt (HTTP 403, Länder-Sperre), nicht prüfbar"
  else echo "::error::App $nr ist${zusatz:+ $zusatz} nicht gesund"; fehler=1; fi
done
exit "$fehler"
