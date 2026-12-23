# language: de
@spec-02
Funktionalität: Beispiel-Vorteilsseite als Template
  Die bisherige Beispielseite ist ohne Anmeldung über die Plattform erreichbar.

  @req-10.1
  Szenario: Beide Beispielseiten liefern dieselbe Vorlage ohne Anmeldung
    Angenommen ich vergleiche die Beispiel-Vorteilsseiten "/kunde" und "/kunde/"
    Dann liefern beide Pfade denselben vollständigen Inhalt

  @req-10.2
  Szenario: Die bisherigen Deep-Links bleiben erreichbar
    Angenommen ich öffne die Beispiel-Vorteilsseite "/kunde/?kunde=ja"
    Dann ist die Beispielseite ohne Anmeldung erreichbar

  @req-10.3
  Szenario: Das Beratungsformular weist auf die fehlende Übermittlung hin
    Angenommen ich öffne die Beispiel-Vorteilsseite "/kunde/"
    Dann sagt das Formular, dass es nichts übermittelt

  @req-10.4
  Szenario: Die Beispielseite wird nicht indexiert
    Angenommen ich öffne die Beispiel-Vorteilsseite "/kunde/"
    Dann ist die Beispielseite als Beispiel und noindex gekennzeichnet
