# Havn (IncidentReporter) — Native Android App

Native Android counterpart to the Havn / IncidentReporter iOS app, built with **Kotlin**, **Jetpack Compose**, and **Material Design 3 (Material You)**.

---

## Android Material 3 Design Approach

Rather than porting iOS visual metaphors directly, the Android app follows **Material Design 3** guidelines:

- **Material You & Semantic Safety Palette**: Built around Havn's brand teal (`#0D9488` light / `#2DD4BF` dark) with M3 tonal surface containers (`surfaceContainerLow` → `surfaceContainerHighest`), optional Android 12+ **Dynamic Color**, and high-contrast semantic safety tokens (`safe`, `caution`, `warning`, `danger`, `police`, `partner`).
- **Edge-to-Edge Navigation**: Uses `enableEdgeToEdge()`, Material 3 `NavigationBar` with pill active indicators for top-level destinations (**Map**, **Alerts**, **My Page**), and `TopAppBar` + predictive back navigation for sub-screens (**Safety Preferences**, **Settings**).
- **Android Map Ergonomics**: Top pill Search Bar (`Safe route…`) + 1-tap `AssistChip` for Home, right-edge `SmallFloatingActionButton` controls (Layers & My Location), and bottom-end Material 3 FAB stack (`ExtendedFloatingActionButton` for **Report Danger** + tonal `FloatingActionButton` for **Safety Toolkit**).
- **M3 Components**: `ModalBottomSheet` with drag handles, `SingleChoiceSegmentedButtonRow`, `FilterChip`, `ListItem`, `OutlinedTextField`, `PullToRefreshBox`, and native Android Telecom-style full-screen **Fake Call** UI.

---

## Tech Stack

- **UI**: Jetpack Compose + Material 3 + Material Icons Extended + Navigation Compose
- **Maps & Routing**: OpenStreetMap (`osmdroid`, zero API key required) + OSRM walking routes + Nominatim place search
- **Local Persistence**: Room (SQLite), DataStore Preferences, EncryptedSharedPreferences (`androidx.security:security-crypto`)
- **Networking**: OkHttp + Kotlinx Serialization consuming:
  - Swedish Police API (`https://polisen.se/api/events`)
  - SL Public Transport, Deviations & Journey Planner (`transport.integration.sl.se`, `deviations.integration.sl.se`, `journeyplanner.integration.sl.se`)
  - Supabase REST, GoTrue Auth, RPCs, and Storage (`voice-memos` bucket)
- **Device Services**: FusedLocationProviderClient, BiometricPrompt (Walk With Me disarm), TextToSpeech + RingtoneManager (Discreet Fake Call), MediaRecorder/MediaPlayer (AAC `.m4a` Voice Memos), SensorManager Accelerometer (Shake-to-Trigger), NotificationCompat channels, and Android Per-App Language API (`en` / `sv`).

---

## Getting Started

1. Open the `android/` directory in **Android Studio** (Ladybug / 2024.2+ with JDK 17 and Android SDK 35).
2. Let Gradle sync dependencies (no API keys required to run the map, Swedish Police API, SL transit APIs, or OSRM routing).
3. Run the `:app` configuration on an Android emulator or physical device (API 26+).
4. Run unit tests via:
   ```bash
   ./gradlew testDebugUnitTest
   ```
