# Geburtstags-App 🎂🐾

Eine moderne Android-Geburtstags-App für Menschen und Katzen – gebaut mit Kotlin, Jetpack Compose und Material 3.

## Highlights

- Menschen- und Katzengeburtstage getrennt verwalten
- Hochwertige Material-3-Oberfläche mit Dynamic Color auf unterstützten Samsung-/Android-Geräten
- Fotos, Notizen, Beziehungen, Geschenkideen und Lieblingsdinge
- Katzenprofil mit Rasse, Gewicht, Farbe, Geschlecht, Lieblingsfutter, Tierarzt, Mikrochip und Adoptionstag
- Katzenalter inkl. ungefährer Umrechnung in Menschenjahre
- Automatische Sternzeichen-Anzeige
- Countdown bis zum nächsten Geburtstag und Altersberechnung
- Lokale Erinnerungen per Android-Benachrichtigung
- Kalenderintegration über den Android-Systemkalender
- Offline-first: Daten bleiben lokal auf dem Gerät
- GitHub Actions erzeugt eine installierbare Debug-APK als Artefakt

## Technik

- Kotlin
- Jetpack Compose
- Material 3
- Android WorkManager
- Android Photo Picker
- minSdk 26, targetSdk 35

## Build

Der Workflow `.github/workflows/android.yml` baut automatisch bei Pushes auf `main` und kann zusätzlich manuell über **Actions → Build Android APK → Run workflow** gestartet werden.
