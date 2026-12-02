# Michi Link Mobile (`michi_link_mobile`)

[![Flutter](https://img.shields.io/badge/Flutter-3.50+-02569B?logo=flutter&logoColor=white)](https://flutter.dev)
[![Dart](https://img.shields.io/badge/Dart-3.14+-0175C2?logo=dart&logoColor=white)](https://dart.dev)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)
[![Analysis](https://img.shields.io/badge/Style-Very%20Good%20Analysis-blueviolet.svg)](https://pub.dev/packages/very_good_analysis)

Cross-platform **Flutter** mobile application for real-time satellite tracking, LoRa RF telemetry monitoring, geofence alerts, historical breadcrumb playback, and Wear OS synchronization for cats wearing a Michi Link collar.

---

## Internal Architecture

The app follows a **Feature-First** architecture with unidirectional **BLoC / Cubit** state management and **GetIt** dependency injection (`ServiceFactory` switching cleanly between `Environment.mock` and `Environment.prod`):

```mermaid
flowchart TB
    ENTRY["main.dart & bootstrap.dart\n• Environment selection (mock / prod)\n• Global BlocObserver & Crashlytics"]

    subgraph CORE ["Core Layer (lib/app/)"]
        direction TB
        DI["global/app_dependencies.dart\nGetIt + ServiceFactory"]
        CUBIT["cubit/AppCubit\nTheme, Locale, Seed Color & Active Collar"]
        ROUTER["global/app_routes.dart\nGoRouter Navigation"]
        SRV["services/\nDatabase · LocalStorage · Notification\nWearableSync · Analytics · Crash · Performance"]
        REPO["repositories/\nFirestore · Hive CE (hive_ce_flutter) · Mock"]
        DI --> SRV --> REPO
    end

    subgraph FEATURES ["Feature Modules (lib/)"]
        direction LR
        HOME["home/\nGoogle Maps, Breed SVG Markers\nTelemetry Panel & Geofence"]
        COLLARS["collars/\nCollar Pairing, Editing & Config"]
        HIST["history/\nBreadcrumb Polylines & Timeline"]
        NOTIF["notifications/\nFCM Center & Alert Logs"]
        SETT["settings/\nLanguage, Theme & Units"]
    end

    ENTRY --> CORE
    CORE --> FEATURES
```

---

## Directory Structure

```text
lib/
├── app/                  # Core configuration, DI, models, repositories & services
│   ├── cubit/            # AppCubit & AppState (language, theme, base color, selected collar)
│   ├── global/           # GetIt (app_dependencies.dart), GoRouter (app_routes.dart), enums
│   ├── models/           # Immutable models (CollarModel, HistoryRecord, AlertRecord, etc.)
│   ├── repositories/     # Firestore, Hive CE (HiveLocalStorageRepository), DeviceInfo, Mocks
│   ├── services/         # DatabaseService, LocalStorageService, NotificationService, WearableSyncService
│   └── view/             # AppPage & AppView root wrappers
├── collars/              # Collar pairing, editing & geofence configuration
├── history/              # Historical telemetry queries & map polyline playback
├── home/                 # Main dashboard (Google Maps, custom cat markers & live telemetry)
├── l10n/                 # ARB localization templates (en / es) and generated classes
├── notifications/        # Alert history & severity filtering
├── settings/             # Theme, seed color, font family & language preferences
├── bootstrap.dart        # BLoC observer, Firebase & error boundary setup
├── firebase_options.dart # Generated Firebase platform options
└── main.dart             # Entrypoint
```

---

## Key Capabilities & Internal Services

- **Reactive Telemetry (`DatabaseService` / `FirestoreDatabaseRepository`)**: Subscribes directly to Cloud Firestore `collars/{id}` snapshots, `history/` trajectories, and `alerts/` logs without polling.
- **Local Persistence (`LocalStorageService` / `HiveLocalStorageRepository`)**: Backed by **`hive_ce`** (`^2.24.0`) and **`hive_ce_flutter`** (`^2.6.0`) to persist language, theme mode, Material 3 Expressive seed color, font family, linked collar IDs, and active collar selection offline.
- **Push Notifications (`NotificationService`)**: Configures `firebase_messaging` and `flutter_local_notifications` across three Android/iOS channels (`michi_critical_channel`, `michi_warning_channel`, `michi_info_channel`) with deep linking to collar alerts.
- **Wear OS Companion Sync (`WearableSyncService`)**: Synchronizes linked collars, active selection, and language to `michi_link_wearos` over Android's Wearable Data Layer (`MethodChannel`) and suppresses duplicate phone notifications when the Wear OS app is active.
- **Material 3 Expressive UI (`expressive_kit`)**: Dynamic tonal palettes, custom SVG breed avatars (10 breeds) rendered to Google Maps `BitmapDescriptor` markers, and bilingual (`en` / `es`) runtime localization.

---

## Quick Start & Commands

1. Ensure Flutter (`>= 3.50.0`), Dart (`>= 3.14.0 < 4.0.0`), Google Maps API keys, and `google-services.json` / `GoogleService-Info.plist` are configured.
2. Run setup and verification:

| Command | Description |
| :--- | :--- |
| `flutter pub get` | Installs dependencies (`hive_ce`, `flutter_bloc`, `expressive_kit`, Firebase, etc.). |
| `flutter gen-l10n` | Generates typed localization classes from `lib/l10n/arb/*.arb`. |
| `flutter run` | Launches the app on a connected device or emulator (`Environment.mock` or `Environment.prod` in `lib/main.dart`). |
| `flutter analyze` | Runs static analysis (`very_good_analysis` and `bloc_lint`). |
| `flutter test` | Executes all unit and widget tests (`mocktail`, `bloc_test`). |
| `flutter test --coverage` | Generates LCOV coverage report at `coverage/lcov.info`. |
| `flutter build appbundle --release` | Builds Android App Bundle (AAB) for Play Store release. |

---

## Related Documentation

- Global architecture & ADRs: [`../README.md`](../README.md)
- Companion Wear OS app: [`../michi_link_wearos/README.md`](../michi_link_wearos/README.md)
