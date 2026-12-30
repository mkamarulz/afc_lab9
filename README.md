# PY Station Sync

A teaching demo of **station-to-central-system fare collection communication** for the MRT Putrajaya Line using a native **Android app (Kotlin, Jetpack Compose, Material 3, Room, Retrofit, WorkManager, DataStore)** and a **Python Flask + SQLite** central server.

> **Disclaimer:** Mock data only. No official MRT logos, branding, or live fare tables are used. All calculated fares are explicitly labeled **"demo fare, not official"**.

---

## Station Dataset (36 Operating Stations)

Both the Android app (`app/src/main/assets/stations.json`) and the Flask server (`server/stations.json`) load the **exact same 36 operating stations in line order**:

`PY01` Kwasa Damansara, `PY03` Kampung Selamat, `PY04` Sungai Buloh, `PY05` Damansara Damai, `PY06` Sri Damansara Barat, `PY07` Sri Damansara Sentral, `PY08` Sri Damansara Timur, `PY09` Metro Prima, `PY10` Kepong Baru, `PY11` Jinjang, `PY12` Sri Delima, `PY13` Kampung Batu, `PY14` Kentonmen, `PY15` Jalan Ipoh, `PY16` Sentul Barat, `PY17` Titiwangsa, `PY18` Hospital Kuala Lumpur, `PY19` Raja Uda, `PY20` Ampang Park, `PY21` Persiaran KLCC, `PY22` Conlay, `PY23` Tun Razak Exchange, `PY24` Chan Sow Lin, `PY27` Kuchai, `PY28` Taman Naga Emas, `PY29` Sungai Besi, `PY31` Serdang Raya Utara, `PY32` Serdang Raya Selatan, `PY33` Serdang Jaya, `PY34` UPM, `PY36` Taman Equine, `PY37` Putra Permai, `PY38` 16 Sierra, `PY39` Cyberjaya Utara, `PY40` Cyberjaya City Centre, `PY41` Putrajaya Sentral.

The numbering gaps (`PY02`, `PY25`, `PY26`, `PY30`, `PY35`) are intentional and rejected by the server if submitted.

---

## Demo Fare Formula (`demo fare, not official`)

All fares are stored and transmitted as **integer sen** (avoiding floating-point rounding bugs):

- **Entry tap (`ENTRY`)**: `0` sen (`RM0.00`)
- **Exit tap (`EXIT`)**: `min(600, 120 + 15 × abs(exitIndex − entryIndex))` sen
  - Base fare: `RM1.20` (`120` sen)
  - Per station travelled: `RM0.15` (`15` sen)
  - Cap: `RM6.00` (`600` sen)
  - Station count uses **list position** (`0..35`), NOT numeric code subtraction. For example, `PY01` (index 0) → `PY03` (index 1) is **1 stop** (`135` sen / `RM1.35`), not 2 stops.

---

## Message Format (JSON REST Contract)

### Single Transaction (`POST /api/transactions`)

```json
{
  "id": "TX-A1B2C3D4E5F6",
  "card_number": "9990482190341122",
  "station_code": "PY23",
  "type": "EXIT",
  "fare_sen": 435,
  "timestamp": "2026-12-30T08:15:30Z",
  "origin_station_code": "PY01"
}
```

### Batch Upload (`POST /api/transactions/batch` or `POST /api/transactions`)

```json
{
  "transactions": [
    {
      "id": "TX-A1B2C3D4E5F6",
      "card_number": "9990482190341122",
      "station_code": "PY01",
      "type": "ENTRY",
      "fare_sen": 0,
      "timestamp": "2026-12-30T08:00:00Z"
    }
  ]
}
```

### Response

```json
{
  "status": "ok",
  "accepted_ids": ["TX-A1B2C3D4E5F6"],
  "duplicate_ids": [],
  "rejected": []
}
```

| Endpoint | Method | Purpose |
| --- | --- | --- |
| `/` | `GET` | Simple web dashboard showing entries, exits, and revenue for all 36 stations |
| `/api/health` | `GET` | Server health, station count (`36`), and stored transaction count |
| `/api/stations` | `GET` | Returns the exact 36 operating stations |
| `/api/transactions` | `POST` | Stores single object or `{"transactions": [...]}` batch; ignores duplicate IDs; rejects unknown station codes (`HTTP 400` for single rejected record) |
| `/api/transactions/batch` | `POST` | Stores a batch and returns `accepted_ids`, `duplicate_ids`, and `rejected` |
| `/api/transactions` | `GET` | Lists stored transactions (optional `?station_code=PY23`) |
| `/api/summary` | `GET` | Entries, exits, `revenue_sen`, and `revenue_rm` for all 36 stations |

---

## How to Run the Flask Central Server

```bash
cd server
python3 -m venv .venv
source .venv/bin/activate   # Windows: .venv\Scripts\activate
pip install -r requirements.txt
python3 app.py
```

The server listens on `http://0.0.0.0:5000` and automatically creates `server/fare_central.db` (SQLite).
Open `http://127.0.0.1:5000/` in a browser to view the 36-station summary table.

### Running Server Tests

```bash
cd server
python3 -m unittest test_server.py -v
```

---

## Connecting the Android App

- **Android Emulator:** Use `http://10.0.2.2:5000/` (default in the app). `10.0.2.2` is the emulator's special alias for the host computer's `localhost`.
- **Real Phone (same Wi-Fi):** Find your computer's LAN IP address (e.g., `192.168.1.42`) and set the server URL in the app's **Server** settings sheet to `http://192.168.1.42:5000/`. Make sure your firewall allows inbound TCP port `5000`.

### Debug-Only Cleartext HTTP

Plain `http://` traffic is permitted **only in `debug` builds** via:
- `app/src/debug/res/xml/network_security_config.xml` (`cleartextTrafficPermitted="true"`)
- `app/src/debug/AndroidManifest.xml`

Release builds use `app/src/main/res/xml/network_security_config.xml` (`cleartextTrafficPermitted="false"`), requiring HTTPS.

---

## How to Run Android Tests

```bash
./gradlew :app:testDebugUnitTest
```

Included tests:
- `StationDataTest`: verifies exactly 36 stations, exact order, unique codes, omitted gap codes excluded, and list-position fare calculation (including cap at RM6.00 and Entry = 0 sen).
- `DuplicateSyncAndOfflineTest` (Robolectric + in-memory Room): verifies duplicate ID sends are handled idempotently, offline mode queues records in Room until reconnected, comparison flags `MATCHED` / `MISSING_ON_SERVER` / `MISSING_LOCAL` / `MISMATCHED`, and unknown station codes (`PY02`) are marked failed when rejected.

---

## Architecture Highlights

1. **Write-Ahead Local Durability (Room first):** Every manual tap and every tap in **"Generate 5 journeys"** is saved to Room (`gate_transactions`) with `sync_status = PENDING` *before* any network call is scheduled.
2. **Surviving App Restarts (WorkManager):** Unsent rows are synced by `SyncWorker` (`CoroutineWorker`) with `NetworkType.CONNECTED` constraints and exponential backoff retry. On startup (`StationSyncApp.onCreate`), pending records re-enqueue automatically if online.
3. **Idempotency:** Each transaction has a unique `id`. The server uses `id TEXT PRIMARY KEY` with `INSERT OR IGNORE`, so retries after timeouts never double-count revenue.
4. **Reconciliation (Compare Screen):** Fetches `/api/transactions` and diffs every record by `id` against local Room rows, flagging missing and mismatched records field by field.

---

## Risk Note: Not Checking Card Balances While Offline

When a transit gate accepts taps while disconnected from the central system (offline mode) without validating live account balances, operators face several real-world risks:

- **Overdrafts & Unrecoverable Negative Balances:** A card with insufficient funds can complete one or more journeys before the central ledger discovers the shortfall.
- **Double-Spending & Cloned Cards:** The same balance (or a cloned token) can be tapped at multiple disconnected stations before updates propagate.
- **Delayed Hotlist / Blacklist Blocking:** Lost, stolen, or suspended cards cannot be blocked instantly while stations are offline.
- **Revenue Reconciliation Delays:** Central dashboards and settlement reports lag behind real ridership until station queues successfully sync.

Production fare-collection systems mitigate this using cryptographic stored-value cards, strict offline tap limits/caps, signed hotlist caches, periodic reconciliation, and risk-bounded post-pay authorization.
