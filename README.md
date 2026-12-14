# Jessys Geburtstage 🎂🐾

Die schönste Geburtstags-App für Lieblingsmenschen, Katzen und alle anderen Fellnasen –
gebaut mit Kotlin, Jetpack Compose und dem neuen **Material 3 Expressive** Design von Android 16.

## Highlights

- **Menschen, Katzen, Hunde & andere Tiere** (Kaninchen, Meerschweinchen, Vögel, Pferde …)
- **Steckbrief & Fun Facts**: Sternzeichen mit Element & Eigenschaften, chinesisches Tierkreiszeichen,
  Menschenjahre (Katze nach AAHA-Formel, Hund nach Größe, andere Tiere nach Lebenserwartung),
  Lebensphase, Geburtsstein, Geburtsblume, Mondphase bei Geburt, Wochentag, Generation,
  Tage auf der Welt, Herzschläge, nächster Tage-Meilenstein, halber Geburtstag, „Gotcha Day“
- **Gewichts- & Größentagebuch** mit animiertem Verlaufsdiagramm und Trend
- **Geschenkideen-Checkliste**, Notizen, Lieblingsdinge, Tierarzt, Chipnummer, Allergien …
- **Live-Countdown**, Konfetti am Geburtstag, Jahreskalender mit Monats-Heatmap
- **Erinnerungen** (am Tag, 1/3/7/14/30 Tage vorher) mit Foto in der Benachrichtigung
- **Material 3 Expressive**: morphende Formen, Wavy-Progress, Connected Button Groups,
  FAB-Menü, Floating Toolbar, Shared-Element-Übergänge, Predictive Back, Material You optional
- **Backup ohne API**:
  - Auto-Backup in eine selbst gewählte Datei (z. B. **Google Drive** über die Android-Dateiauswahl)
  - Automatische Kopie unter `Download/Jessys Geburtstage/`
  - Android-Systembackup ins Google-Konto
  - Export / Import (Zusammenführen oder Ersetzen) / Teilen

## Build

GitHub Actions (`.github/workflows/android.yml`) baut bei jedem Push eine signierte Release-APK
(Artefakt **Jessys-Geburtstage-APK**). Für dauerhaft gleiche Signatur können optional die Secrets
`SIGNING_KEYSTORE_BASE64`, `SIGNING_STORE_PASSWORD` und `SIGNING_KEY_ALIAS` gesetzt werden.

Toolchain: AGP 9.5, Gradle 9.9, Kotlin 2.3, Compose BOM 2026.12, compileSdk 37.2, minSdk 26.

Screenshot-Test (Robolectric + Roborazzi): `gradle :app:testDebugUnitTest` → `app/build/screens/`.
