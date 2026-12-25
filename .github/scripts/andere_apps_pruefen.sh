#!/usr/bin/env bash
# Prüft die Health-Adressen der anderen Apps der VPS (Leerzeichen-getrennt in $ANDERE_APPS).
# Eine App gilt erst als nicht gesund, wenn sie mehrmals hintereinander nicht antwortet:
# ein einzelner Aussetzer der Verbindung von GitHub zur VPS soll keinen Rollback auslösen.
# Adressen erscheinen nie im Log (das Repo und seine Logs sind öffentlich).
# Aufruf: andere_apps_pruefen.sh ["<Zusatz zur Meldung, z.B. nach dem Deploy>"]
set -u
zusatz="${1:-}"
versuche="${ANDERE_APPS_VERSUCHE:-3}"
pause="${ANDERE_APPS_PAUSE:-30}"
fehler=0; nr=0
for url in ${ANDERE_APPS:-}; do
  nr=$((nr + 1)); ok=0
  for v in $(seq 1 "$versuche"); do
    if curl -fsS -o /dev/null --max-time 15 "$url" 2>/dev/null; then ok=1; break; else code=$?; fi
    echo "App $nr: Versuch $v von $versuche ohne Antwort (curl $code)"
    if [ "$v" -lt "$versuche" ]; then sleep "$pause"; fi
  done
  if [ "$ok" -eq 1 ]; then echo "ok: App $nr"; else echo "::error::App $nr ist${zusatz:+ $zusatz} nicht gesund"; fehler=1; fi
done
exit "$fehler"
