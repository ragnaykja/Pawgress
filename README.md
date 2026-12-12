# Pawgress

Pawgress ist ein lokales Trainingstagebuch für Android. Jedes Profil hat ein eigenes laufendes Training und eine eigene Historie. Die App funktioniert ohne Konto und Internet.

## Ausprobieren

1. Profil anlegen. Auf **Heute** siehst du deine Woche und das letzte Training. **Training planen** öffnet die freie Auswahl. Alternativ einen Schnellstart antippen und die Übungsfolge anpassen.
2. Übungen in der gewünschten Reihenfolge antippen. Die Pfeile verschieben sie, das Kreuz entfernt sie aus der Auswahl. Erst **Training starten** startet die Uhr.
3. Den ersten Satz eintragen. Das Gewicht bezieht sich bei der Langhantel auf das Gesamtgewicht, bei Kurzhanteln auf eine Hantel. Bei Klimmzügen ohne Zusatzgewicht 0 kg eintragen.
4. **Satz bestätigen** startet die gewählte Satzpause. Die nächste Eingabe enthält gegebenenfalls einen Vorschlag aus einem vergleichbaren Arbeitssatz. Erst die Bestätigung zählt.
5. Über **Übung hinzufügen** das Training erweitern. In der Übungsfolge links oder über der Eingabe die nächste Übung wählen. Einen bestätigten Satz antippen, um ihn zu korrigieren oder im laufenden Training zu löschen.
6. Mit **Pausieren** die Trainingsdauer anhalten. Die Satzpause läuft weiter. Bei geöffneter Ansicht gibt es am Pausenende haptisches Feedback, sofern das Gerät es unterstützt. Im Hintergrund gibt es keine Benachrichtigung.
7. Über **Heute** kannst du das Training verlassen und jederzeit mit **Zum Training** zurückkehren. **Beenden** zeigt nach dem ersten bestätigten Satz die Zusammenfassung. **Training speichern** übernimmt bestätigte Sätze in die Historie.

Die Übungsbibliothek wird auf diesem Gerät gemeinsam genutzt. Änderungen an eigenen Übungen gelten für neue Einträge. Frühere Trainings behalten ihre Bezeichnung und Erfassungsmethode.

Die Nummer neben dem Profilnamen unterscheidet gleichnamige Profile. Alle Personen am entsperrten Gerät können zwischen den Profilen wechseln.

**Entwicklungsversion für Testdaten.** Es gibt noch keinen Export oder Serverabgleich. Bei Deinstallation oder Geräteverlust gehen die lokalen Daten verloren.

## Entwicklung

Das Projekt unter `android/` verwendet Kotlin, Jetpack Compose und Room. Benötigt werden ein JDK 17 oder 21, das Android SDK mit Plattform 36 und für Gerätetests ein separates Testgerät oder ein Emulator ab API 26. Den SDK-Pfad über `ANDROID_HOME` oder die lokale Datei `android/local.properties` setzen.

```sh
cd android
./gradlew assembleDebug testDebugUnitTest lintDebug
```

Der Instrumentierungslauf installiert und entfernt die Testanwendung und kann dabei lokale App-Daten löschen. Nur auf einem leeren Testsystem ausführen.

```sh
./gradlew connectedDebugAndroidTest
./gradlew installDebug
```

Das Room-Schema ist unter `android/app/schemas/` versioniert. Die Datenbanktests prüfen unter anderem das erneute Öffnen, doppelte Bestätigung, Profiltrennung und das Zurückrollen eines fehlgeschlagenen Schreibvorgangs.
