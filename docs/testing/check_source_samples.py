"""Offline T07 checks. Only the repository CSV and synthetic values are read."""
import csv
import unittest
from datetime import date, datetime, time
from pathlib import Path

CSV = Path(__file__).resolve().parents[1] / "requirements/examples/timetable-sample.csv"
COLUMNS = ["term_id", "course_id", "course_name", "date", "start_time", "end_time"]


def instant(text):
    value = datetime.fromisoformat(text.replace("Z", "+00:00"))
    if value.utcoffset() is None:
        raise ValueError("missing UTC offset")
    return value


def assignment(status, records, course):
    if status == 401:
        return "session"
    if status == 403:
        return "permission"
    if status != 200:
        return "unavailable"
    if not records:
        return "empty"
    for row in records:
        if row["course_id"] != course:
            return "outside scope"
        if not row["id"] or not row["name"].strip() or not row["html_url"]:
            return "missing field"
        if "due_at" not in row:
            return "missing field"
        if row["due_at"] is not None:
            instant(row["due_at"])
    return "sample only"


def occurrence(row):
    start, end = (time.fromisoformat(row[k]) for k in ("start_time", "end_time"))
    if start >= end:
        raise ValueError("invalid interval")
    return row["term_id"], row["course_id"], date.fromisoformat(row["date"]), start, end


def proposed_rows(records):
    """Check the four-column proposal separately from the approved sample."""
    seen = set()
    for row in records:
        if not all(row.get(k, "").strip() for k in ("recordId", "title", "startsAt", "endsAt")):
            raise ValueError("missing field")
        if row["recordId"] in seen:
            raise ValueError("duplicate recordId")
        if instant(row["startsAt"]) >= instant(row["endsAt"]):
            raise ValueError("invalid interval")
        seen.add(row["recordId"])
    return seen


class SourceSamples(unittest.TestCase):
    def test_canvas_scope_and_empty_results(self):
        self.assertEqual(assignment(401, [], 1), "session")
        self.assertEqual(assignment(403, [], 1), "permission")
        self.assertEqual(assignment(503, [], 1), "unavailable")
        self.assertEqual(assignment(200, [], 1), "empty")
        self.assertEqual(assignment(200, [{"course_id": 2}], 1), "outside scope")

    def test_canvas_null_missing_and_local_time(self):
        row = dict(id=7, course_id=1, name="示例作业", html_url="https://example.invalid/demo")
        self.assertEqual(assignment(200, [row], 1), "missing field")
        self.assertEqual(assignment(200, [dict(row, due_at=None)], 1), "sample only")
        self.assertEqual(instant("2026-12-01T00:00:00Z"), instant("2026-12-01T08:00:00+08:00"))
        with self.assertRaises(ValueError):
            assignment(200, [dict(row, due_at="2026-12-01T08:00:00")], 1)

    def test_current_six_columns(self):
        with CSV.open(encoding="utf-8-sig", newline="") as source:
            reader = csv.DictReader(source)
            self.assertEqual(reader.fieldnames, COLUMNS)
            rows = list(reader)
        self.assertEqual(len(rows), 4)
        self.assertEqual(rows[0], rows[3])
        self.assertEqual(len({occurrence(row) for row in rows}), 3)
        self.assertNotEqual(occurrence(rows[0]), occurrence(dict(rows[0], term_id="2027-fall")))
        self.assertNotEqual(occurrence(rows[0]), occurrence(dict(rows[0], course_id="OTHER")))
        with self.assertRaises(ValueError):
            occurrence(dict(rows[0], end_time=rows[0]["start_time"]))

    def test_proposed_format_only(self):
        row = dict(recordId="demo", title="示例课", startsAt="2026-12-01T08:00:00+08:00",
                   endsAt="2026-12-01T09:40:00+08:00")
        self.assertEqual(proposed_rows([row]), {"demo"})
        for key in row:
            with self.subTest(missing=key), self.assertRaises(ValueError):
                proposed_rows([{k: v for k, v in row.items() if k != key}])
        for bad in ([row, row], [dict(row, startsAt="2026-12-01T08:00:00")],
                    [dict(row, endsAt=row["startsAt"])]):
            with self.assertRaises(ValueError):
                proposed_rows(bad)


if __name__ == "__main__":
    unittest.main()
