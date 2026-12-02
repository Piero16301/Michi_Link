# Michi Link Firmware (`firmware`)

Embedded C++ / Arduino firmware for the two hardware nodes in the Michi Link ecosystem:

1. **Collar Node (`collar_t114/`)**: **Heltec T114** (Nordic **nRF52840** ARM Cortex-M4F + **Semtech SX1262** LoRa + **Quectel L76K** GNSS).
2. **Home Base Station (`base_esp32/`)**: **Heltec WiFi LoRa 32 V3** (**ESP32-S3** + **Semtech SX1262** LoRa + **SSD1306** 128×64 OLED).

Both nodes communicate over a 915 MHz LoRa Point-to-Point (P2P) link using an identical 23-byte packed binary struct (`MinimalCollarPacket`).

---

## Internal Architecture

```mermaid
flowchart TB
    subgraph COLLAR ["Collar Node: firmware/collar_t114/"]
        direction TB
        C_CFG["config.h\nRF params, pins, GNSS windows & backoff"]
        C_PKT["packet.h\nMinimalCollarPacket (23 bytes)"]
        C_INO["collar_t114.ino\n• setup() & loop()\n• gpsWake() / gpsSleep()\n• gpsUartResume() / gpsUartSuspend()\n• gpsWaitFreshFix() & gpsFeedFor()\n• readBatteryMilliVolts() & shutdownLowBattery()"]
        C_CFG --> C_INO
        C_PKT --> C_INO
    end

    subgraph BASE ["Base Station: firmware/base_esp32/"]
        direction TB
        B_PKT["packet.h\nMinimalCollarPacket (23 bytes)"]
        B_INO["base_esp32.ino\n• setup() & loop()\n• setFlag() (DIO1 RX ISR)\n• batteryMvToPct()\n• updateOLED()\n• reconnectMQTT()"]
        B_PKT --> B_INO
    end

    C_INO -->|"915 MHz LoRa P2P\nSF7 · BW 125 kHz · CR 4/5 · +22 dBm"| B_INO
```

---

## Directory Structure

```text
firmware/
├── base_esp32/
│   ├── base_esp32.ino        # ESP32-S3 LoRa RX, OLED diagnostics, WiFi & TLS MQTT client
│   └── packet.h              # 23-byte MinimalCollarPacket layout
├── collar_t114/
│   ├── collar_t114.ino       # nRF52840 power management, GNSS acquisition & LoRa TX
│   ├── config.h              # Pin mappings, RF settings, GNSS windows & battery thresholds
│   ├── packet.h              # Identical 23-byte MinimalCollarPacket layout
│   └── historial_bateria.csv # Empirical LiPo discharge measurements
└── README.md
```

---

## 1. Collar Node (`collar_t114`)

### Key Functions (`collar_t114.ino`)

| Function | Responsibility |
| :--- | :--- |
| `setup()` | Initializes serial/debug, battery ADC, SX1262 LoRa radio (`915.0 MHz`, `SF7`, `BW 125 kHz`, `CR 4/5`, `+22 dBm`, `1.8 V` TCXO), and performs initial GNSS cold-start acquisition (`GPS_BOOT_TIMEOUT_MS = 120s`) with ephemeris settle (`GPS_BOOT_SETTLE_MS = 30s`). |
| `loop()` | Executes the periodic wake-acquire-transmit-sleep cycle every `INTERVAL_MS` (`120000 ms`): wakes GNSS, runs adaptive fix/probe/refresh windows, reads battery voltage, packs `MinimalCollarPacket`, transmits via LoRa, performs periodic ephemeris maintenance (`GPS_EPH_MAINT_CYCLES = 45`), and suspends peripherals. |
| `gpsWake()` / `gpsSleep()` | Controls the Quectel L76K hardware `STANDBY` pin (`GPS_STANDBY_PIN = 34`, `P1.02`) and pairs it with UART resume/suspend. |
| `gpsUartResume()` / `gpsUartSuspend()` | Safely powers down `Serial2` and precharges `GPS_UART_TX_PIN` (`37`) `HIGH` before sleeping to prevent spurious falling edges from waking the L76K. |
| `gpsWaitFreshFix(uint32_t windowMs)` | Polls NMEA sentences via `TinyGPSPlus` until a fresh fix is acquired with `hdop <= GPS_MAX_HDOP` (`10.0`) or `windowMs` expires. |
| `gpsFeedFor(uint32_t ms)` | Keeps feeding NMEA bytes to `TinyGPSPlus` for ephemeris download/maintenance windows. |
| `readBatteryMilliVolts()` | Enables the divider control pin (`PIN_BAT_ADC_CTL = 6`), samples `PIN_BAT_ADC` (`4`) using `BAT_AMPLIFY` (`5.10f`), and returns battery voltage in mV. |
| `shutdownLowBattery()` | Enters nRF52840 System OFF (wakeable via `USER_BUTTON_PIN = 42`) after 3 consecutive readings below `BAT_CRITICAL_MV` (`3350 mV`) to protect the LiPo cell. |

### Adaptive Indoor GNSS Backoff (`config.h`)
- **Normal Window (`GPS_WINDOW_MS = 42s`)**: Exits early as soon as a valid fix is obtained.
- **Refresh / Probe Windows**: After `GPS_MISSES_BEFORE_REFRESH` (`2`) consecutive misses, enters exponential backoff (`GPS_REFRESH_COOLDOWN_MIN = 3` up to `GPS_REFRESH_COOLDOWN_MAX = 12` cycles) using shorter `GPS_PROBE_WINDOW_MS` (`20s`) probes between `GPS_REFRESH_WINDOW_MS` (`90s`) full refreshes.

---

## 2. Base Station (`base_esp32`)

### Key Functions (`base_esp32.ino`)

| Function | Responsibility |
| :--- | :--- |
| `setup()` | Configures SSD1306 128×64 OLED, connects to WiFi, synchronizes NTP time, initializes TLS `WiFiClientSecure` + `PubSubClient` MQTT with Last Will and Testament (`mascotas/{id}/status`), and starts SX1262 continuous RX with DIO1 interrupt. |
| `loop()` | Maintains WiFi/MQTT connectivity (`reconnectMQTT()`), processes `packetReceived` flag, reads 23-byte `MinimalCollarPacket` frames, computes RSSI/SNR and sequence `packets_lost_gap` (handling `uint16_t` rollover), updates OLED, and publishes JSON to `mascotas/{collar_id}/telemetria` (QoS 1). |
| `setFlag()` | `IRAM_ATTR` interrupt service routine triggered on SX1262 `DIO1` when a LoRa frame arrives. |
| `batteryMvToPct(uint16_t mv)` | Piecewise linear LiPo discharge curve mapping millivolts (`3000 mV` → `0%` to `4160 mV` → `100%`) to battery percentage. |
| `updateOLED(...)` | Renders WiFi/MQTT status, collar ID, coordinates, RSSI/SNR, and battery metrics on the 0.96" SSD1306 display. |
| `reconnectMQTT()` | Reconnects to HiveMQ Cloud (`port 8883` TLS) and publishes `"online"` to the LWT status topic. |

---

## 3. Shared Binary Protocol (`packet.h`)

Both `collar_t114/packet.h` and `base_esp32/packet.h` define an identical little-endian `__attribute__((packed))` 23-byte struct:

| Field | Type | Size | Description |
| :--- | :--- | :--- | :--- |
| `collar_id` | `uint64_t` | 8 B | Unique 64-bit collar identifier (formatted as 16-char hex). |
| `seq` | `uint16_t` | 2 B | Incremental sequence number for packet-loss gap detection. |
| `lat_scaled` | `int32_t` | 4 B | Latitude × `10,000,000`. |
| `lon_scaled` | `int32_t` | 4 B | Longitude × `10,000,000`. |
| `alt_m` | `int16_t` | 2 B | Altitude in meters. |
| `battery_mv` | `uint16_t` | 2 B | Battery voltage in millivolts. |
| `gps_flags` | `uint8_t` | 1 B | Bit 7: valid fix (`GPS_FLAG_FIX_MASK = 0x80`); Bits 0–6: satellite count (`GPS_FLAG_SATS_MASK = 0x7F`). |
