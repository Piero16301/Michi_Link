# Michi Link Backend Suscriptor (`backend_suscriptor`)

Concurrent **Go 1.27+** ingestion microservice and synthetic telemetry simulator for Michi Link. The primary daemon (`cmd/ingester`) runs as a `systemd` service (`michi-link.service`) on a Google Cloud Compute Engine `e2-micro` VM, bridging **HiveMQ Cloud (MQTT over TLS)**, **Cloud Firestore**, and **Firebase Cloud Messaging (FCM)**.

---

## Internal Architecture

```mermaid
flowchart TB
    subgraph CMD ["Binaries (cmd/)"]
        ING["cmd/ingester/main.go\n• IngestService\n• handleTelemetry() / handleStatus()\n• evaluateAlertTransitions()\n• GeodesicDistanceWGS84()\n• sendPushNotification()\n• startOfflineWatchdog()"]
        SIM["cmd/simulator/main.go\n• Synthetic MQTT publisher\n• simularPaso() & haversineDistance()\n• enviarTodasLasAlertas()"]
    end

    subgraph MODELS ["Shared Domain (internal/models/)"]
        MOD["models.go\n• TelemetryPayload & StatusPayload\n• CollarDoc, HistoryEntry & AlertRecord\n• AlertPayload & CollarConfig"]
    end

    subgraph CLOUD ["External Services"]
        MQTT["HiveMQ Cloud (TLS :8883)\nmascotas/+/telemetria\nmascotas/+/status"]
        FS[("Cloud Firestore\ncollars/{id}\n├── history/ (15d TTL)\n└── alerts/ (15d TTL)")]
        FCM["Firebase Cloud Messaging\nBilingual ES/EN Push Alerts"]
    end

    MOD --> ING
    MOD --> SIM
    SIM -->|"Publishes test frames"| MQTT
    MQTT -->|"Paho MQTT Subscriber"| ING
    ING -->|"Atomic Transactions"| FS
    ING -->|"Severity Channels"| FCM
```

---

## Directory Structure

```text
backend_suscriptor/
├── cmd/
│   ├── ingester/
│   │   ├── main.go       # Production MQTT subscriber, WGS-84 engine, Firestore & FCM
│   │   └── main_test.go  # Unit & integration tests for geodesy and transitions
│   └── simulator/
│       ├── main.go       # Synthetic MQTT telemetry & alert load simulator
│       └── main_test.go  # Simulator unit tests
├── internal/
│   └── models/
│       ├── models.go     # Shared MQTT JSON payloads & Firestore document structs
│       └── models_test.go
├── deploy.sh             # Cross-compile & systemd deployment script for GCP VM
├── go.mod                # Go 1.27 module definition
├── go.sum
└── README.md
```

---

## Core Components & Functions

### 1. Ingestion Daemon (`cmd/ingester/main.go`)

`IngestService` holds the Firestore client, FCM messaging client, `projectID`, and `collarIntervalSec` (default `120 s`, configurable via `COLLAR_INTERVAL_SEC`).

| Function | Responsibility |
| :--- | :--- |
| `main()` | Loads `.env` via `godotenv`, initializes Firestore (ADC) and Firebase Admin Messaging, creates `IngestService`, starts `startOfflineWatchdog`, connects to HiveMQ Cloud over TLS, and subscribes to `mascotas/+/telemetria` and `mascotas/+/status`. |
| `handleTelemetry()` | Unmarshals incoming MQTT telemetry JSON, computes WGS-84 distance from `base_coords` when available, runs an atomic Firestore transaction to update `collars/{id}` (live state, packet loss stats), appends a `history/` document with 15-day `expire_at` TTL, and evaluates alert transitions. |
| `evaluateAlertTransitions()` | Compares incoming state against the previous `CollarDoc` to emit alerts only on genuine state transitions (geofence breach/recovery, battery critical/low/recovery, weak LoRa RSSI `< -115 dBm`, GPS fix lost/recovered). |
| `isRecoveryAlert()` | Classifies recovery alert types (`GEOFENCE_RECOVERY`, `BATTERY_RECOVERY`, `GPS_FIX_RECOVERED`) so `has_active_alert` and `last_alert` are updated accurately. |
| `handleStatus()` | Processes LWT and online/offline presence payloads on `mascotas/+/status` and updates `is_online` in Firestore. |
| `sendPushNotification()` | Dispatches FCM topic messages (`/topics/{collar_id}`) mapped to `michi_critical_channel`, `michi_warning_channel`, or `michi_info_channel`. |
| `buildLocalizedNotification()` | Generates localized Spanish (`es`) and English (`en`) notification titles and bodies based on `notif_language`, severity, alert type, pet name, and metric value. |
| `startOfflineWatchdog()` | Background goroutine that periodically scans `collars` and marks collars offline (`is_online = false`) when `last_seen` exceeds `2 × collarIntervalSec`. |
| `GeodesicDistanceWGS84()` | Computes ellipsoidal surface distance in meters using WGS-84 parameters (`wgs84A = 6378137.0 m`, `wgs84F = 1 / 298.257223563`). |

### 2. Synthetic Telemetry Simulator (`cmd/simulator/main.go`)

Publishes realistic or stress-test MQTT frames without requiring physical LoRa hardware:
- `simularPaso()`: Simulates collar movement, coordinates, battery drain, and radio metrics using `haversineDistance()`.
- `enviarTodasLasAlertas()` / `dispararAlerta()`: Triggers all supported alert types and severities on demand.
- `publishStatus()`: Publishes `"online"` / `"offline"` presence frames.

---

## Configuration & Commands

Create a `.env` file in `backend_suscriptor/`:

```ini
GCP_PROJECT_ID=your-firebase-project-id
HIVEMQ_BROKER=ssl://your-broker.s1.eu.hivemq.cloud:8883
HIVEMQ_USER=your-mqtt-username
HIVEMQ_PASS=your-mqtt-password
COLLAR_INTERVAL_SEC=120
```

| Command | Description |
| :--- | :--- |
| `go mod tidy` | Downloads and tidies Go module dependencies. |
| `go run ./cmd/ingester` | Runs the ingestion service locally (requires ADC or `GOOGLE_APPLICATION_CREDENTIALS`). |
| `go run ./cmd/simulator` | Runs the synthetic MQTT telemetry simulator. |
| `go test -v ./...` | Executes all unit tests across `ingester`, `simulator`, and `models`. |
| `go test -coverprofile=coverage.out ./cmd/ingester` | Measures test coverage for the ingestion and geofencing engine. |
| `go build -ldflags="-s -w" -o backend_suscriptor ./cmd/ingester` | Builds a stripped production binary. |
| `./deploy.sh` | Deploys the compiled binary and restarts `michi-link.service` on the GCP VM. |
