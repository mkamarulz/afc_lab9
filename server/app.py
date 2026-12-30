#!/usr/bin/env python3
"""
PY Station Sync - Central Fare Collection Server (Teaching Demo)

Flask + SQLite server that receives gate transactions from the Android app,
enforces idempotency on transaction IDs, rejects unknown station codes,
summarises entries/exits/revenue across all 36 operating stations, and
serves a clean HTML dashboard at "/".

Mock data only. Demo fare rules are NOT official fares.
"""

from __future__ import annotations

import json
import os
import sqlite3
from datetime import datetime, timezone
from pathlib import Path
from typing import Any

from flask import Flask, jsonify, render_template_string, request

BASE_DIR = Path(__file__).resolve().parent
STATIONS_PATH = BASE_DIR / "stations.json"
DEFAULT_DB_PATH = BASE_DIR / "fare_central.db"
VALID_TYPES = {"ENTRY", "EXIT"}


def load_stations(path: Path = STATIONS_PATH) -> list[dict[str, str]]:
    with path.open("r", encoding="utf-8") as fh:
        data = json.load(fh)
    if not isinstance(data, list) or len(data) != 36:
        raise ValueError(f"Expected exactly 36 stations in {path}, got {len(data)}")
    seen: set[str] = set()
    for item in data:
        code = item.get("code", "")
        name = item.get("name", "")
        if not code or not name or code in seen:
            raise ValueError(f"Invalid or duplicate station entry: {item}")
        seen.add(code)
    return data


def format_rm(fare_sen: int) -> str:
    safe_sen = max(0, int(fare_sen))
    return f"RM{safe_sen // 100}.{safe_sen % 100:02d}"


DASHBOARD_TEMPLATE = """<!doctype html>
<html lang="en">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1" />
  <title>PY Station Sync — Central Dashboard</title>
  <style>
    :root {
      --bg: #f4f6f9;
      --surface: #ffffff;
      --ink: #0f172a;
      --muted: #475569;
      --border: #e2e8f0;
      --amber: #f59e0b;
      --amber-bg: #fffbeb;
      --amber-ink: #b45309;
      --green: #059669;
    }
    * { box-sizing: border-box; }
    body {
      margin: 0;
      font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
      background: var(--bg);
      color: var(--ink);
      line-height: 1.45;
    }
    header {
      background: var(--ink);
      color: #fff;
      padding: 20px 24px;
    }
    .wrap {
      max-width: 1080px;
      margin: 0 auto;
    }
    .header-row {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      justify-content: space-between;
      gap: 12px;
    }
    h1 {
      margin: 0;
      font-size: 22px;
      letter-spacing: -0.02em;
    }
    .subtitle {
      margin: 4px 0 0;
      font-size: 13px;
      color: #94a3b8;
    }
    .pill {
      display: inline-block;
      background: var(--amber);
      color: var(--ink);
      font-weight: 700;
      font-size: 11px;
      padding: 4px 10px;
      border-radius: 999px;
      text-transform: uppercase;
      letter-spacing: 0.04em;
    }
    main {
      padding: 20px 24px 40px;
    }
    .kpis {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(180px, 1fr));
      gap: 12px;
      margin-bottom: 18px;
    }
    .kpi {
      background: var(--surface);
      border: 1px solid var(--border);
      border-radius: 14px;
      padding: 14px 16px;
    }
    .kpi .label {
      font-size: 11px;
      font-weight: 600;
      color: var(--muted);
      text-transform: uppercase;
      letter-spacing: 0.05em;
    }
    .kpi .value {
      margin-top: 6px;
      font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
      font-size: 24px;
      font-weight: 700;
    }
    .note {
      background: var(--amber-bg);
      border: 1px solid #fcd34d;
      color: var(--amber-ink);
      border-radius: 12px;
      padding: 12px 14px;
      font-size: 13px;
      margin-bottom: 18px;
    }
    .card {
      background: var(--surface);
      border: 1px solid var(--border);
      border-radius: 16px;
      overflow: hidden;
    }
    .card-head {
      display: flex;
      justify-content: space-between;
      align-items: center;
      padding: 14px 16px;
      border-bottom: 1px solid var(--border);
      gap: 12px;
    }
    .btn {
      background: var(--ink);
      color: #fff;
      border: none;
      border-radius: 10px;
      padding: 8px 14px;
      font-size: 13px;
      font-weight: 600;
      text-decoration: none;
      cursor: pointer;
    }
    .table-wrap {
      overflow-x: auto;
    }
    table {
      width: 100%;
      border-collapse: collapse;
      font-size: 14px;
    }
    th, td {
      text-align: left;
      padding: 10px 14px;
      border-bottom: 1px solid var(--border);
    }
    th {
      background: #f8fafc;
      font-size: 11px;
      text-transform: uppercase;
      letter-spacing: 0.05em;
      color: var(--muted);
    }
    td.num, th.num {
      text-align: right;
      font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
    }
    .code {
      display: inline-block;
      background: var(--amber-bg);
      color: var(--amber-ink);
      font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
      font-weight: 700;
      font-size: 12px;
      padding: 2px 8px;
      border-radius: 6px;
    }
    tr.active-row td.num.rev {
      color: var(--green);
      font-weight: 700;
    }
    .muted { color: var(--muted); }
  </style>
</head>
<body>
  <header>
    <div class="wrap header-row">
      <div>
        <h1>PY Station Sync — Central System</h1>
        <p class="subtitle">Teaching demo of station-to-central fare collection sync • 36 operating stations • mock data only</p>
      </div>
      <span class="pill">demo fare, not official</span>
    </div>
  </header>
  <main class="wrap">
    <section class="kpis">
      <div class="kpi">
        <div class="label">Operating Stations</div>
        <div class="value">{{ stations|length }}</div>
      </div>
      <div class="kpi">
        <div class="label">Total Entries</div>
        <div class="value">{{ total_entries }}</div>
      </div>
      <div class="kpi">
        <div class="label">Total Exits</div>
        <div class="value">{{ total_exits }}</div>
      </div>
      <div class="kpi">
        <div class="label">Demo Revenue</div>
        <div class="value">{{ total_revenue_rm }}</div>
      </div>
    </section>

    <div class="note">
      <strong>Teaching Demo Note:</strong> All fares use integer sen with the demo formula (RM1.20 + RM0.15 per stop by list position, capped at RM6.00; entry RM0.00).
      Accepting taps offline without live balance checks risks overdrafts, double-spending/cloned card reuse, delayed hotlist blocking, and reconciliation delays.
    </div>

    <div class="card">
      <div class="card-head">
        <div>
          <strong>Station Summary (All 36 Operating Stations)</strong>
          <div class="muted" style="font-size:12px;">Total stored records: {{ total_records }} • Duplicate IDs ignored • Unknown codes rejected</div>
        </div>
        <a class="btn" href="/">Refresh</a>
      </div>
      <div class="table-wrap">
        <table>
          <thead>
            <tr>
              <th>#</th>
              <th>Code</th>
              <th>Station Name</th>
              <th class="num">Entries</th>
              <th class="num">Exits</th>
              <th class="num">Revenue (RM)</th>
              <th class="num">Sen</th>
            </tr>
          </thead>
          <tbody>
            {% for row in stations %}
            <tr class="{% if row.entries > 0 or row.exits > 0 %}active-row{% endif %}">
              <td class="muted">{{ "%02d"|format(loop.index) }}</td>
              <td><span class="code">{{ row.code }}</span></td>
              <td>{{ row.name }}</td>
              <td class="num">{{ row.entries }}</td>
              <td class="num">{{ row.exits }}</td>
              <td class="num rev">{{ row.revenue_rm }}</td>
              <td class="num muted">{{ row.revenue_sen }}</td>
            </tr>
            {% endfor %}
          </tbody>
        </table>
      </div>
    </div>
  </main>
</body>
</html>
"""


def create_app(db_path: str | Path | None = None) -> Flask:
    app = Flask(__name__)
    stations = load_stations()
    valid_codes = {s["code"] for s in stations}
    resolved_db = Path(db_path or os.environ.get("PY_SERVER_DB", str(DEFAULT_DB_PATH)))
    app.config["DB_PATH"] = str(resolved_db)
    app.config["STATIONS"] = stations
    app.config["VALID_CODES"] = valid_codes

    def get_conn() -> sqlite3.Connection:
        conn = sqlite3.connect(app.config["DB_PATH"])
        conn.row_factory = sqlite3.Row
        return conn

    def init_db() -> None:
        resolved_db.parent.mkdir(parents=True, exist_ok=True)
        with get_conn() as conn:
            conn.execute(
                """
                CREATE TABLE IF NOT EXISTS transactions (
                    id TEXT PRIMARY KEY,
                    card_number TEXT NOT NULL,
                    station_code TEXT NOT NULL,
                    type TEXT NOT NULL CHECK(type IN ('ENTRY', 'EXIT')),
                    fare_sen INTEGER NOT NULL CHECK(fare_sen >= 0),
                    timestamp TEXT NOT NULL,
                    origin_station_code TEXT,
                    received_at TEXT NOT NULL
                )
                """
            )
            conn.commit()

    init_db()

    def validate_transaction(raw: Any) -> tuple[dict[str, Any] | None, str | None]:
        if not isinstance(raw, dict):
            return None, "Transaction must be a JSON object"

        tx_id = raw.get("id")
        card_number = raw.get("card_number")
        station_code = raw.get("station_code")
        tx_type = raw.get("type")
        fare_sen = raw.get("fare_sen")
        timestamp = raw.get("timestamp")
        origin_code = raw.get("origin_station_code")

        if not isinstance(tx_id, str) or not tx_id.strip():
            return None, "Missing or invalid 'id'"
        if not isinstance(card_number, str) or not card_number.strip():
            return None, "Missing or invalid 'card_number'"
        if not isinstance(station_code, str) or station_code.strip().upper() not in valid_codes:
            return None, f"Unknown station_code '{station_code}'"
        if not isinstance(tx_type, str) or tx_type.strip().upper() not in VALID_TYPES:
            return None, f"Invalid type '{tx_type}' (expected ENTRY or EXIT)"
        if isinstance(fare_sen, bool) or not isinstance(fare_sen, int) or fare_sen < 0:
            return None, "fare_sen must be a non-negative integer"
        norm_type = tx_type.strip().upper()
        if norm_type == "ENTRY" and fare_sen != 0:
            return None, "ENTRY transaction fare_sen must be 0"
        if not isinstance(timestamp, str) or not timestamp.strip():
            return None, "Missing or invalid 'timestamp'"
        norm_origin: str | None = None
        if origin_code is not None and str(origin_code).strip() != "":
            candidate = str(origin_code).strip().upper()
            if candidate not in valid_codes:
                return None, f"Unknown origin_station_code '{origin_code}'"
            norm_origin = candidate

        return {
            "id": tx_id.strip(),
            "card_number": card_number.strip(),
            "station_code": station_code.strip().upper(),
            "type": norm_type,
            "fare_sen": fare_sen,
            "timestamp": timestamp.strip(),
            "origin_station_code": norm_origin,
        }, None

    def store_records(items: list[Any]) -> tuple[list[str], list[str], list[dict[str, Any]]]:
        accepted_ids: list[str] = []
        duplicate_ids: list[str] = []
        rejected: list[dict[str, Any]] = []
        now_iso = datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")

        with get_conn() as conn:
            for item in items:
                cleaned, err = validate_transaction(item)
                raw_id = item.get("id") if isinstance(item, dict) else None
                if err is not None or cleaned is None:
                    rejected.append({"id": raw_id, "reason": err or "Invalid payload"})
                    continue

                cur = conn.execute(
                    """
                    INSERT OR IGNORE INTO transactions
                        (id, card_number, station_code, type, fare_sen, timestamp, origin_station_code, received_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    (
                        cleaned["id"],
                        cleaned["card_number"],
                        cleaned["station_code"],
                        cleaned["type"],
                        cleaned["fare_sen"],
                        cleaned["timestamp"],
                        cleaned["origin_station_code"],
                        now_iso,
                    ),
                )
                if cur.rowcount == 1:
                    accepted_ids.append(cleaned["id"])
                else:
                    duplicate_ids.append(cleaned["id"])
            conn.commit()
        return accepted_ids, duplicate_ids, rejected

    def build_summary() -> dict[str, Any]:
        counts: dict[str, dict[str, int]] = {
            s["code"]: {"entries": 0, "exits": 0, "revenue_sen": 0}
            for s in stations
        }
        with get_conn() as conn:
            rows = conn.execute(
                """
                SELECT station_code,
                       SUM(CASE WHEN type = 'ENTRY' THEN 1 ELSE 0 END) AS entries,
                       SUM(CASE WHEN type = 'EXIT' THEN 1 ELSE 0 END) AS exits,
                       SUM(fare_sen) AS revenue_sen
                FROM transactions
                GROUP BY station_code
                """
            ).fetchall()
            total_records = conn.execute("SELECT COUNT(*) FROM transactions").fetchone()[0]

        for r in rows:
            code = r["station_code"]
            if code in counts:
                counts[code]["entries"] = int(r["entries"] or 0)
                counts[code]["exits"] = int(r["exits"] or 0)
                counts[code]["revenue_sen"] = int(r["revenue_sen"] or 0)

        summary_rows = []
        total_entries = 0
        total_exits = 0
        total_revenue_sen = 0
        for s in stations:
            c = counts[s["code"]]
            total_entries += c["entries"]
            total_exits += c["exits"]
            total_revenue_sen += c["revenue_sen"]
            summary_rows.append(
                {
                    "code": s["code"],
                    "name": s["name"],
                    "entries": c["entries"],
                    "exits": c["exits"],
                    "revenue_sen": c["revenue_sen"],
                    "revenue_rm": format_rm(c["revenue_sen"]),
                }
            )
        return {
            "stations": summary_rows,
            "total_entries": total_entries,
            "total_exits": total_exits,
            "total_revenue_sen": total_revenue_sen,
            "total_revenue_rm": format_rm(total_revenue_sen),
            "total_records": int(total_records),
            "note": "demo fare, not official",
        }

    @app.get("/api/health")
    def health():
        with get_conn() as conn:
            tx_count = conn.execute("SELECT COUNT(*) FROM transactions").fetchone()[0]
        return jsonify(
            {
                "status": "ok",
                "station_count": len(stations),
                "transaction_count": int(tx_count),
            }
        )

    @app.get("/api/stations")
    def list_stations():
        return jsonify({"count": len(stations), "stations": stations})

    @app.post("/api/transactions")
    def receive_transactions():
        body = request.get_json(silent=True)
        if body is None:
            return jsonify({"status": "error", "error": "Invalid JSON body"}), 400

        if isinstance(body, dict) and "transactions" in body:
            tx_list = body["transactions"]
            if not isinstance(tx_list, list):
                return jsonify({"status": "error", "error": "'transactions' must be a list"}), 400
            accepted, duplicates, rejected = store_records(tx_list)
            return jsonify(
                {
                    "status": "ok",
                    "accepted_ids": accepted,
                    "duplicate_ids": duplicates,
                    "rejected": rejected,
                }
            ), 200

        accepted, duplicates, rejected = store_records([body])
        if rejected:
            return jsonify(
                {
                    "status": "rejected",
                    "accepted_ids": accepted,
                    "duplicate_ids": duplicates,
                    "rejected": rejected,
                }
            ), 400

        http_status = 201 if accepted else 200
        return jsonify(
            {
                "status": "ok",
                "accepted_ids": accepted,
                "duplicate_ids": duplicates,
                "rejected": rejected,
            }
        ), http_status

    @app.post("/api/transactions/batch")
    def receive_batch():
        body = request.get_json(silent=True)
        if not isinstance(body, dict) or not isinstance(body.get("transactions"), list):
            return jsonify({"status": "error", "error": "Expected JSON object with 'transactions' list"}), 400
        accepted, duplicates, rejected = store_records(body["transactions"])
        return jsonify(
            {
                "status": "ok",
                "accepted_ids": accepted,
                "duplicate_ids": duplicates,
                "rejected": rejected,
            }
        ), 200

    @app.get("/api/transactions")
    def list_transactions():
        station_filter = request.args.get("station_code", "").strip().upper()
        with get_conn() as conn:
            if station_filter:
                if station_filter not in valid_codes:
                    return jsonify({"status": "error", "error": f"Unknown station_code '{station_filter}'"}), 400
                rows = conn.execute(
                    """
                    SELECT id, card_number, station_code, type, fare_sen, timestamp, origin_station_code, received_at
                    FROM transactions
                    WHERE station_code = ?
                    ORDER BY timestamp DESC, id DESC
                    """,
                    (station_filter,),
                ).fetchall()
            else:
                rows = conn.execute(
                    """
                    SELECT id, card_number, station_code, type, fare_sen, timestamp, origin_station_code, received_at
                    FROM transactions
                    ORDER BY timestamp DESC, id DESC
                    """
                ).fetchall()

        txs = [dict(r) for r in rows]
        return jsonify({"count": len(txs), "transactions": txs})

    @app.get("/api/summary")
    def get_summary():
        return jsonify(build_summary())

    @app.get("/")
    def dashboard():
        return render_template_string(DASHBOARD_TEMPLATE, **build_summary())

    return app


app = create_app()


if __name__ == "__main__":
    host = os.environ.get("HOST", "0.0.0.0")
    port = int(os.environ.get("PORT", "5000"))
    # Debug mode off by default; enable locally via FLASK_DEBUG=1 if desired.
    app.run(host=host, port=port, debug=False)
