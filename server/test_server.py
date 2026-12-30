import tempfile
import unittest
from pathlib import Path

from app import create_app, load_stations


class CentralServerTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.db_path = Path(self.tmp.name) / "test.db"
        self.app = create_app(db_path=self.db_path)
        self.app.config["TESTING"] = True
        self.client = self.app.test_client()

    def tearDown(self):
        self.tmp.cleanup()

    def test_station_dataset_has_36_unique_operating_stations_with_gaps(self):
        stations = load_stations()
        self.assertEqual(len(stations), 36)
        codes = [s["code"] for s in stations]
        self.assertEqual(len(set(codes)), 36)
        self.assertEqual(codes[0], "PY01")
        self.assertEqual(codes[-1], "PY41")
        for omitted in ("PY02", "PY25", "PY26", "PY30", "PY35"):
            self.assertNotIn(omitted, codes)

    def test_duplicate_send_is_ignored_idempotently(self):
        payload = {
            "id": "TX-DUP-0001",
            "card_number": "9990123412341234",
            "station_code": "PY23",
            "type": "EXIT",
            "fare_sen": 210,
            "timestamp": "2026-12-30T08:15:00Z",
        }
        first = self.client.post("/api/transactions", json=payload)
        self.assertEqual(first.status_code, 201)
        self.assertEqual(first.get_json()["accepted_ids"], ["TX-DUP-0001"])

        second = self.client.post("/api/transactions", json=payload)
        self.assertEqual(second.status_code, 200)
        self.assertEqual(second.get_json()["accepted_ids"], [])
        self.assertEqual(second.get_json()["duplicate_ids"], ["TX-DUP-0001"])

        listed = self.client.get("/api/transactions").get_json()
        self.assertEqual(listed["count"], 1)

    def test_unknown_station_code_is_rejected(self):
        bad = {
            "id": "TX-BAD-0001",
            "card_number": "9990123412341234",
            "station_code": "PY02",
            "type": "ENTRY",
            "fare_sen": 0,
            "timestamp": "2026-12-30T08:15:00Z",
        }
        resp = self.client.post("/api/transactions", json=bad)
        self.assertEqual(resp.status_code, 400)
        self.assertEqual(resp.get_json()["status"], "rejected")

    def test_batch_handles_accepted_duplicate_and_rejected(self):
        batch = {
            "transactions": [
                {
                    "id": "TX-B1",
                    "card_number": "99900001",
                    "station_code": "PY01",
                    "type": "ENTRY",
                    "fare_sen": 0,
                    "timestamp": "2026-12-30T08:00:00Z",
                },
                {
                    "id": "TX-B1",
                    "card_number": "99900001",
                    "station_code": "PY01",
                    "type": "ENTRY",
                    "fare_sen": 0,
                    "timestamp": "2026-12-30T08:00:00Z",
                },
                {
                    "id": "TX-B2",
                    "card_number": "99900001",
                    "station_code": "PY25",
                    "type": "EXIT",
                    "fare_sen": 150,
                    "timestamp": "2026-12-30T08:10:00Z",
                },
            ]
        }
        resp = self.client.post("/api/transactions/batch", json=batch)
        self.assertEqual(resp.status_code, 200)
        data = resp.get_json()
        self.assertEqual(data["accepted_ids"], ["TX-B1"])
        self.assertEqual(data["duplicate_ids"], ["TX-B1"])
        self.assertEqual(len(data["rejected"]), 1)

    def test_summary_and_web_dashboard_cover_all_36_stations(self):
        self.client.post(
            "/api/transactions",
            json={
                "id": "TX-SUM-1",
                "card_number": "99900099",
                "station_code": "PY03",
                "type": "EXIT",
                "fare_sen": 135,
                "timestamp": "2026-12-30T09:00:00Z",
            },
        )
        summary = self.client.get("/api/summary").get_json()
        self.assertEqual(len(summary["stations"]), 36)
        self.assertEqual(summary["total_exits"], 1)
        self.assertEqual(summary["total_revenue_sen"], 135)
        py03 = next(s for s in summary["stations"] if s["code"] == "PY03")
        self.assertEqual(py03["exits"], 1)
        self.assertEqual(py03["revenue_rm"], "RM1.35")

        html = self.client.get("/")
        self.assertEqual(html.status_code, 200)
        text = html.get_data(as_text=True)
        self.assertIn("Kwasa Damansara", text)
        self.assertIn("Putrajaya Sentral", text)
        self.assertIn("demo fare, not official", text)


if __name__ == "__main__":
    unittest.main()
