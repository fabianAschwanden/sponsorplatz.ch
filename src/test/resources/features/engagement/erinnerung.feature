# language: de
@spec-04
Funktionalität: Erinnerung vor dem Ablauf

  @req-3.1
  Szenario: Eine Erinnerung erreicht Sponsor-Mitglieder mit Bearbeitungsrecht, nicht den Verein
    Angenommen eine neue Paket-Anfrage mit Gegenleistungen vorliegt
    Und das Engagement endet in 90 Tagen und ein Vereinsmitglied kann es bearbeiten
    Wenn der Verein die Paket-Anfrage annimmt
    Und die Mail-Erfassung geleert wird
    Und die tägliche Erinnerung läuft
    Und die tägliche Erinnerung läuft
    Dann erhält jedes Sponsor-Mitglied mit Bearbeitungsrecht genau eine Erinnerung und der Verein keine

  @req-3.2
  Szenario: Eine fehlgeschlagene E-Mail wird erneut versucht, ohne die Benachrichtigung zu duplizieren
    Angenommen eine neue Paket-Anfrage mit Gegenleistungen vorliegt
    Und das Engagement endet in 90 Tagen und ein Vereinsmitglied kann es bearbeiten
    Wenn der Verein die Paket-Anfrage annimmt
    Und die Mail-Erfassung geleert wird
    Und der Mail-Versand an alle Empfänger fehlschlägt
    Und die tägliche Erinnerung läuft
    Dann bleibt eine Plattform-Benachrichtigung und es ist keine E-Mail versandt
    Wenn der Mail-Versand wieder funktioniert
    Wenn die tägliche Erinnerung erneut läuft
    Dann ist die Plattform-Benachrichtigung einmal vorhanden und eine E-Mail versandt
