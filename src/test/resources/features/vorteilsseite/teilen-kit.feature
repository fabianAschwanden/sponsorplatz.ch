# language: de
@spec-02
Funktionalität: Teilen-Kit einer Vorteilsseite
  Vorstandsmitglieder mit Bearbeitungsrecht verteilen die freigegebene Vorteilsseite.

  @req-6.1
  Szenario: Link, Chat, Mail und Plakat stehen im Kit bereit
    Angenommen eine Vorteilsseite mit Bearbeitungsrecht besteht
    Wenn das Teilen-Kit geöffnet wird
    Dann enthält es den Link, den Chat-Text, die Mail-Vorlage und ein A4-Plakat mit QR-Code

  @req-6.2
  Szenario: Alle Teilen-Materialien nennen Verein und Vorteilsseiten-Adresse
    Angenommen eine freigegebene Vorteilsseite mit Vereinsname besteht
    Wenn das Teilen-Kit erzeugt wird
    Dann nennen Link, Chat-Text, Mail-Vorlage und Plakat den Verein und die Adresse der Vorteilsseite

  @req-6.3
  Szenario: Ein Entwurf wird als nicht zu verteilen gekennzeichnet
    Angenommen eine noch nicht freigegebene Vorteilsseite besteht
    Wenn das Teilen-Kit geöffnet und das Plakat erzeugt wird
    Dann warnen Kit und Plakat vor dem Verteilen
