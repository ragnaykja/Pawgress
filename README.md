# Pawgress

Pawgress ist ein lokales Trainingstagebuch für Android. Im ersten Entwicklungsstand kannst du mehrere Profile anlegen, Bankdrücken protokollieren und abgeschlossene Einheiten je Profil ansehen.

## Ausprobieren

1. Profil anlegen und **Training starten** wählen.
2. Gesamtgewicht in Kilogramm und Wiederholungen eingeben. **Satz bestätigen** speichert den Satz und öffnet die nächste Eingabe.
3. Das Training später fortsetzen oder über **Training abschließen** in die Historie übernehmen. Ein offener Eingabeentwurf zählt nicht als absolvierter Satz.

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
