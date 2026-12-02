# Michi Link Notification Sender (`notification_sender`)

Standalone **Node.js** CLI utility for dispatching test push notifications to `michi_link_mobile` and `michi_link_wearos` via **Firebase Cloud Messaging (FCM)** using the **Firebase Admin SDK**. Supports targeting **Topics** (collar IDs) or **Direct Device Tokens** across all three notification severity channels (`CRITICAL`, `WARNING`, `INFO`).

---

## Internal Architecture

```mermaid
flowchart TB
    CLI["index.js CLI Entrypoint\n• Interactive Mode (readline)\n• Direct CLI Flags (--topic, --token, --severity)"]
    AUTH["initFirebase()\n1. serviceAccountKey.json\n2. GOOGLE_APPLICATION_CREDENTIALS\n3. Application Default Credentials (ADC)"]
    CFG["SEVERITY_CONFIG\n• CRITICAL → michi_critical_channel (max)\n• WARNING  → michi_warning_channel (high)\n• INFO     → michi_info_channel (default)"]
    FCM["Firebase Admin Messaging\nadmin.messaging().send()"]

    CLI --> AUTH --> FCM
    CLI --> CFG --> FCM
```

---

## Prerequisites & Installation

1. Install **Node.js** (`>= 18.0`).
2. Obtain a Firebase service account private key from **Firebase Console → Project Settings → Service Accounts → Generate new private key**, and save it as `notification_sender/serviceAccountKey.json` (ignored by Git) or set `GOOGLE_APPLICATION_CREDENTIALS`.
3. Install dependencies:

```bash
cd notification_sender
npm install
```

---

## Usage Modes

### 1. Interactive Mode (Recommended)

```bash
npm start
```

Prompts step-by-step for:
1. Target type: **Topic** (Collar ID, e.g. `COLLAR_9E2B4A1F8C3D2E5A`) or **Device Token**.
2. Severity level:
   - `[1] CRITICAL` (`michi_critical_channel`, max priority & alarm sound)
   - `[2] WARNING` (`michi_warning_channel`, high priority)
   - `[3] INFO` (`michi_info_channel`, normal priority)
3. Default template or custom title/body text.

### 2. Direct CLI Mode

- **Send by Topic (Collar):**
  ```bash
  node index.js --topic=COLLAR_9E2B4A1F8C3D2E5A --severity=CRITICAL
  ```
- **Send by Device Token:**
  ```bash
  node index.js --token=YOUR_FCM_TOKEN --severity=WARNING --device-id=COLLAR_9E2B4A1F8C3D2E5A
  ```
- **Send with Custom Title and Body:**
  ```bash
  node index.js --topic=COLLAR_9E2B4A1F8C3D2E5A --severity=INFO --title="Michi is home" --body="Michi returned to the safe zone."
  ```
- **Show CLI Help:**
  ```bash
  node index.js --help
  ```

---

## Mobile App Behavior

| App State | Behavior |
| :--- | :--- |
| **Foreground** | Handled by `flutter_local_notifications`, displaying a heads-up banner with sound and vibration. |
| **Background / Terminated** | Displayed by the OS in the system notification tray using the configured Android/iOS channel. |
| **On Tap** | Deep-links directly to the alerts/history screen for the matching `device_id`. |
