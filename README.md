# Pawgress

Pawgress ist ein lokales Trainingstagebuch für Android. Jedes Profil hat ein eigenes laufendes Training und eine eigene Historie. Die App funktioniert ohne Konto und Internet.

## Ausprobieren

1. Profil anlegen. Auf **Heute** siehst du deine Woche und das letzte Training. **Training planen** öffnet die freie Auswahl. Alternativ einen Schnellstart antippen und die Übungsfolge anpassen.
2. Übungen in der gewünschten Reihenfolge antippen. Die Pfeile verschieben sie, das Kreuz entfernt sie aus der Auswahl. Erst **Training starten** startet die Uhr.
3. Den ersten Satz eintragen. Das Gewicht bezieht sich bei der Langhantel auf das Gesamtgewicht, bei Kurzhanteln auf eine Hantel. Bei Klimmzügen ohne Zusatzgewicht 0 kg eintragen.
4. **Satz bestätigen** startet die gewählte Satzpause. Die nächste Eingabe enthält gegebenenfalls einen Vorschlag aus einem vergleichbaren Arbeitssatz. Erst die Bestätigung zählt.
5. Über **Übung hinzufügen** das Training erweitern. In der Übungsfolge links oder über der Eingabe die nächste Übung wählen. Einen bestätigten Satz antippen, um ihn zu korrigieren oder im laufenden Training zu löschen.
6. Mit **Pausieren** die Trainingsdauer anhalten. Die Satzpause läuft weiter. Bei geöffneter Ansicht gibt es am Pausenende haptisches Feedback, sofern das Gerät es unterstützt. Unter **Profile → Pausenmeldungen** kannst du zusätzlich Android-Benachrichtigungen aktivieren. Im Energiesparmodus können sie verspätet eintreffen. Nach einem Geräteneustart die App erneut öffnen.
7. Über **Heute** kannst du das Training verlassen und jederzeit mit **Zum Training** zurückkehren. **Beenden** zeigt nach dem ersten bestätigten Satz die Zusammenfassung. **Training speichern** übernimmt bestätigte Sätze in die Historie.

Die Übungsbibliothek wird auf diesem Gerät gemeinsam genutzt. Änderungen an eigenen Übungen gelten für neue Einträge. Frühere Trainings behalten ihre Bezeichnung und Erfassungsmethode.

Die Nummer neben dem Profilnamen unterscheidet gleichnamige Profile. Alle Personen am entsperrten Gerät können zwischen den Profilen wechseln.

## Zusammen trainieren

Über **Training planen → + Partner** kannst du ein weiteres Profil anlegen. Bereits angelegte Profile erscheinen neben **Allein**. Wähle die Personen aus, die gemeinsam beginnen sollen. Jede Person erhält eine eigene Kopie der Übungsfolge. Die Profilkarten im Training zeigen den nächsten Satz und die Restpause. Du kannst direkt wechseln oder **Auto-Wechsel** aktivieren. **Rückgängig** öffnet den zuletzt bestätigten Satz wieder im richtigen Profil. Jede Person beendet ihr Training separat.

**Vorlage speichern** merkt sich die ausgewählten Übungen, ihre Reihenfolge, die Satzpause und Zielnotizen im aktiven Profil. Auf **Heute** kannst du eine Vorlage vor dem nächsten Start anpassen und als neue Variante speichern. Eine persönliche Gerätenotiz bleibt bei der jeweiligen Übung im eigenen Profil.

## Ausdauer und Trends

Joggen, Rudern und Radfahren lassen sich einzeln starten oder mit Krafttraining kombinieren. Die App berechnet aus Metern, Minuten und Sekunden die Geschwindigkeit sowie beim Laufen die Pace pro Kilometer und beim Rudern pro 500 Meter. Die angezeigte Trainingsdauer entspricht mindestens der Summe der erfassten Ausdauerzeiten.

Unter **Trends** findest du deine Gewichtsmessungen, Kraftrekorde und Bestzeiten für gleiche Strecken. Bei mehreren Gewichtsmessungen an einem Tag zählt die letzte für den Durchschnitt. Tage ohne Messwert bleiben unberücksichtigt. Tippe auf eine Messung oder einen Satz im Verlauf, um den Eintrag zu korrigieren.

## Daten auf dem Gerät

Diese Testversion hat keine Serververbindung. **Profile → Alle Profile sichern** exportiert eine unverschlüsselte JSON-Datei mit allen lokalen Profilen, laufenden und abgeschlossenen Trainings, Vorlagen, Notizen und Messungen. Bewahre die Datei geschützt und getrennt vom Tablet auf. Beim ersten Start einer leeren Installation kannst du vor der Profilanlage **Sicherung wiederherstellen** wählen. Bestehende Daten werden nicht überschrieben. Das Dateilimit beträgt 32 MiB.

**Aktives Profil als CSV** exportiert abgeschlossene Sätze, Ausdaueretappen und Körpergewicht für die Auswertung. Eine vollständige Wiederherstellung ist nur aus der JSON-Datei möglich. Ohne externe Sicherung gehen Daten bei Deinstallation oder Geräteverlust verloren.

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
