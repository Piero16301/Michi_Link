# Michi Link Wear OS (`michi_link_wearos`)

Native **Wear OS** companion application (targeting **Android 17 / API 37**) built with **Kotlin**, **Jetpack Compose for Wear OS**, and **Material 3 Expressive** (`androidx.wear.compose:compose-material3`) for real-time pet tracking directly from a smartwatch.

---

## Internal Architecture

```mermaid
flowchart TB
    subgraph UI ["Presentation Layer (ui/)"]
        ACT["MainActivity & MichiWearApp\nNavigation & AppEnvironment (MOCK / PROD)"]
        VM["MichiWearViewModel\nStateFlow & Reactive Subscriptions"]
        MAP["MapScreen\nDark M3 Maps, Rotary Zoom\nCurvedClockPill & WearMarkerBuilder"]
        LIST["CatsListScreen\nTransformingLazyColumn Selector"]
        EMPTY["NoCollarScreen\nEmpty / Pairing Prompt"]
        ACT --> VM
        VM --> MAP
        VM --> LIST
        VM --> EMPTY
    end

    subgraph DATA ["Data & Sync Layer (data/)"]
        REPO["CollarRepository / MockCollarRepository"]
        FS["FirestoreRepository\nLive collars/{id} Snapshots"]
        DS["CollarsDataStore\nLocal Linked Collars Cache"]
        WDL["WearDataLayerRepository &\nDataLayerListenerService\n(/michi_link/collars_sync, collar_added, collar_removed)"]
        REPO --> FS
        REPO --> DS
        WDL --> DS
    end

    subgraph PUSH ["Notifications (service/ & data/remote/)"]
        FCM["MichiWearMessagingService\nTopic Subscribe / Unsubscribe\nNO_BRIDGING Local Alerts"]
        WNR["WearNotificationRepository"]
        FCM --> WNR
    end

    VM --> REPO
    WDL -->|"Updates FCM Topics"| FCM
```

---

## Directory Structure

```text
michi_link_wearos/app/src/
├── main/
│   ├── assets/cats/                     # 10 SVG cat breed avatars shared with mobile
│   ├── kotlin/com/pmorales/michi/link/
│   │   ├── config/AppConfig.kt          # AppEnvironment.MOCK vs AppEnvironment.PROD
│   │   ├── data/
│   │   │   ├── local/                   # CollarsDataStore
│   │   │   ├── mock/                    # MockCollarData
│   │   │   ├── model/                   # CollarModel, CollarCoords, CollarConfig, CatBreed, etc.
│   │   │   ├── remote/                  # FirestoreRepository, WearNotificationRepository
│   │   │   ├── repository/              # CollarRepository, MockCollarRepository
│   │   │   └── wearable/                # DataLayerConstants, DataLayerListenerService, WearDataLayerRepository
│   │   ├── service/                     # MichiWearMessagingService (FCM)
│   │   ├── ui/
│   │   │   ├── components/              # CatBreedSvgImage, CurvedClockPill, WearMarkerBuilder
│   │   │   ├── screens/                 # MapScreen, CatsListScreen, NoCollarScreen
│   │   │   ├── theme/                   # Color, Theme, MapStyles (DARK_M3)
│   │   │   ├── MichiWearApp.kt
│   │   │   └── MichiWearViewModel.kt
│   │   ├── MainActivity.kt
│   │   └── MichiWearApplication.kt
│   └── res/                             # Localized strings (en, es, de, fr, it, pt)
└── test/kotlin/com/pmorales/michi/link/
    └── ModelMappingTest.kt              # Unit tests for Firestore/domain model mapping
```

---

## Key Features & Functions

1. **Real-Time Map (`MapScreen`)**:
   - Styled with Material 3 Expressive dark map styling (`MapStyles.DARK_M3`).
   - Renders custom SVG cat breed markers (`WearMarkerBuilder` + `CatBreedSvgImage`), the home base station marker, and the safe-zone perimeter circle (`maxDistanceM`).
   - Includes a curved top clock capsule (`CurvedClockPill`), quick pet-list button, GPS center button, and rotary crown zoom (`onRotaryScrollEvent`).
2. **Pet Selector (`CatsListScreen`)**:
   - Built with `ScreenScaffold`, `TransformingLazyColumn`, `SurfaceTransformation`, `ListHeader`, and `FilledTonalButton` pills to switch the active collar.
3. **Cloud Firestore & Dual Environments (`AppConfig`)**:
   - `AppEnvironment.PROD` reads `collars/{deviceId}` in real time via `FirestoreRepository` using the exact same schema as `michi_link_mobile`.
   - `AppEnvironment.MOCK` uses `MockCollarRepository` with static pets for standalone UI testing without Play Services or Firestore.
4. **Wearable Data Layer Synchronization (`DataLayerListenerService` & `WearDataLayerRepository`)**:
   - Shares `applicationId` (`com.pmorales.michi.link`) with `michi_link_mobile` for direct `DataClient`, `MessageClient`, and `CapabilityClient` communication.
   - Syncs collar additions (`/michi_link/collars_sync`, `/michi_link/collar_added`) and removals (`/michi_link/collar_removed`) automatically, subscribing or unsubscribing the watch from each collar's FCM topic.
5. **Deduplicated Push Notifications (`MichiWearMessagingService`)**:
   - Declares `com.google.android.wearable.notificationBridgeMode = NO_BRIDGING` and `setLocalOnly(true)`.
   - Reports watch presence via capability (`michi_link_wear_app`) and `/michi_link/wear_status` so `michi_link_mobile` delegates FCM alerts to the watch when active, avoiding duplicate notifications.

---

## Commands

| Command | Description |
| :--- | :--- |
| `./gradlew testDebugUnitTest` | Runs Kotlin unit tests (`ModelMappingTest`). |
| `./gradlew assembleDebug` | Builds the debug APK for a Wear OS emulator or physical watch. |
| `./gradlew lint` | Runs Android Lint checks. |
