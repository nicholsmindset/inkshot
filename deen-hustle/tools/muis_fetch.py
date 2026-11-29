#!/usr/bin/env python3
"""Download MUIS "Muslim Prayer Timetable" datasets from data.gov.sg and write bundled assets.

FR-01. Output: data/src/main/assets/muis/<year>.json (one object per day, 24-hour times) plus
data/src/main/assets/muis/manifest.json (dataset id, name, last-updated date, row count).

Standard library only. Run from the deen-hustle/ folder:

    python3 tools/muis_fetch.py                 # every yearly timetable in the MUIS collection
    python3 tools/muis_fetch.py --year 2026     # one year
    python3 tools/muis_fetch.py --check         # validate the bundled files, no network

Validation (any failure aborts without writing): 365/366 rows, one row per calendar date,
HH:MM 24-hour times, and Subuh < Syuruk < Zohor < Asar < Maghrib < Isyak on every day.
"""

from __future__ import annotations

import argparse
import calendar
import datetime as dt
import json
import re
import sys
import time
import urllib.parse
import urllib.request
from pathlib import Path

COLLECTION_ID = "2312"  # data.gov.sg collection "Muslim Prayer Timetables" (MUIS)
KNOWN_DATASETS = {2026: "d_d441e7242e78efc566024dd5b0d9829c"}  # used if the catalogue is unreachable
CATALOGUE = "https://api-production.data.gov.sg/v2/public/api"
DATASTORE = "https://data.gov.sg/api/action/datastore_search"
PRAYERS = ["subuh", "syuruk", "zohor", "asar", "maghrib", "isyak"]
SOURCE_COLUMNS = {"subuh": "Subuh", "syuruk": "Syuruk", "zohor": "Zohor",
                  "asar": "Asar", "maghrib": "Maghrib", "isyak": "Isyak"}
# Times in the afternoon/evening when a source uses 12-hour clock without AM/PM.
PM_PRAYERS = {"asar", "maghrib", "isyak"}

ROOT = Path(__file__).resolve().parent.parent
ASSET_DIR = ROOT / "data" / "src" / "main" / "assets" / "muis"
USER_AGENT = "deen-hustle-muis-fetch/1.0"


class ValidationError(Exception):
    pass


def get_json(url: str, retries: int = 4) -> dict:
    req = urllib.request.Request(url, headers={"User-Agent": USER_AGENT, "Accept": "application/json"})
    for attempt in range(retries):
        try:
            with urllib.request.urlopen(req, timeout=60) as resp:
                return json.load(resp)
        except urllib.error.HTTPError as e:  # data.gov.sg rate-limits with 429
            if e.code == 429 and attempt < retries - 1:
                time.sleep(5 * (attempt + 1))
                continue
            raise
    raise RuntimeError("unreachable")


def discover_datasets() -> dict[int, dict]:
    """Map year -> dataset metadata for every 'Muslim Prayer Timetable <year>' in the collection."""
    url = f"{CATALOGUE}/collections/{COLLECTION_ID}/metadata?withDatasetMetadata=true"
    data = get_json(url)["data"]
    found = {}
    for meta in data.get("datasetMetadata", []):
        m = re.fullmatch(r"Muslim Prayer Timetable (\d{4})", meta.get("name", "").strip())
        if m:
            found[int(m.group(1))] = meta
    return found


def fetch_records(dataset_id: str) -> list[dict]:
    records, offset = [], 0
    while True:
        query = urllib.parse.urlencode({"resource_id": dataset_id, "limit": 500, "offset": offset})
        result = get_json(f"{DATASTORE}?{query}")["result"]
        batch = result["records"]
        records.extend(batch)
        offset += len(batch)
        if not batch or offset >= result.get("total", 0):
            return records


def normalise_time(raw: str, prayer: str) -> str:
    """Return HH:MM (24-hour). Accepts '5:30', '05:30', '5.30', '5 30', and 12-hour without suffix."""
    m = re.fullmatch(r"\s*(\d{1,2})\s*[:.\s]\s*(\d{2})\s*", str(raw))
    if not m:
        raise ValidationError(f"{prayer}: unparseable time {raw!r}")
    hour, minute = int(m.group(1)), int(m.group(2))
    if prayer in PM_PRAYERS and hour < 12:
        hour += 12
    elif prayer == "zohor" and hour < 11:  # 1:05 means 13:05
        hour += 12
    if not (0 <= hour <= 23 and 0 <= minute <= 59):
        raise ValidationError(f"{prayer}: out-of-range time {raw!r}")
    return f"{hour:02d}:{minute:02d}"


def normalise_date(raw: str) -> str:
    raw = str(raw).strip()
    for fmt in ("%Y-%m-%d", "%d/%m/%Y", "%d-%m-%Y", "%d %b %Y", "%d %B %Y"):
        try:
            return dt.datetime.strptime(raw, fmt).date().isoformat()
        except ValueError:
            pass
    raise ValidationError(f"unparseable date {raw!r}")


def convert(records: list[dict]) -> list[dict]:
    rows = []
    for rec in records:
        row = {"date": normalise_date(rec["Date"])}
        for p in PRAYERS:
            row[p] = normalise_time(rec[SOURCE_COLUMNS[p]], p)
        rows.append(row)
    rows.sort(key=lambda r: r["date"])
    return rows


def validate(rows: list[dict], year: int) -> None:
    expected_days = 366 if calendar.isleap(year) else 365
    if len(rows) != expected_days:
        raise ValidationError(f"{year}: expected {expected_days} rows, got {len(rows)}")
    expected = [dt.date(year, 1, 1) + dt.timedelta(days=i) for i in range(expected_days)]
    actual = [r["date"] for r in rows]
    if actual != [d.isoformat() for d in expected]:
        missing = sorted({d.isoformat() for d in expected} - set(actual))
        dupes = sorted({d for d in actual if actual.count(d) > 1})
        raise ValidationError(f"{year}: dates wrong (missing={missing[:5]}, duplicates={dupes[:5]})")
    for r in rows:
        times = [r[p] for p in PRAYERS]
        for p, t in zip(PRAYERS, times):
            if not re.fullmatch(r"([01]\d|2[0-3]):[0-5]\d", t):
                raise ValidationError(f"{r['date']}: {p} not HH:MM 24-hour: {t!r}")
        if times != sorted(times) or len(set(times)) != len(times):
            raise ValidationError(f"{r['date']}: times not strictly ascending: {times}")


def write_year(year: int, rows: list[dict]) -> Path:
    ASSET_DIR.mkdir(parents=True, exist_ok=True)
    path = ASSET_DIR / f"{year}.json"
    # One row per line keeps diffs reviewable when MUIS revises a date.
    body = ",\n".join("  " + json.dumps(r, separators=(",", ":")) for r in rows)
    path.write_text("[\n" + body + "\n]\n", encoding="utf-8")
    return path


def update_manifest(entries: dict[int, dict]) -> None:
    path = ASSET_DIR / "manifest.json"
    manifest = json.loads(path.read_text(encoding="utf-8")) if path.exists() else {}
    manifest["source"] = "MUIS Muslim Prayer Timetable, data.gov.sg (Singapore Open Data Licence)"
    manifest["collectionId"] = COLLECTION_ID
    years = manifest.get("years", {})
    for year, entry in entries.items():
        years[str(year)] = entry
    manifest["years"] = dict(sorted(years.items()))
    path.write_text(json.dumps(manifest, indent=2) + "\n", encoding="utf-8")


def check_bundled() -> int:
    files = sorted(ASSET_DIR.glob("[0-9][0-9][0-9][0-9].json"))
    if not files:
        print(f"No bundled timetables in {ASSET_DIR}", file=sys.stderr)
        return 1
    for f in files:
        validate(json.loads(f.read_text(encoding="utf-8")), int(f.stem))
        print(f"OK  {f}")
    return 0


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--year", type=int, action="append", help="year to fetch (repeatable); default: all")
    ap.add_argument("--check", action="store_true", help="validate bundled files only (no network)")
    ap.add_argument("--out-dir", type=Path, help="write here instead of the app assets (e.g. test fixtures)")
    args = ap.parse_args()

    global ASSET_DIR
    if args.out_dir:
        ASSET_DIR = args.out_dir.resolve()

    if args.check:
        return check_bundled()

    try:
        catalogue = discover_datasets()
    except Exception as e:  # fall back to the dataset ids we already know
        print(f"warning: catalogue lookup failed ({e}); using known dataset ids", file=sys.stderr)
        catalogue = {y: {"datasetId": d, "name": f"Muslim Prayer Timetable {y}"} for y, d in KNOWN_DATASETS.items()}

    # App assets bundle current/future years; older years are only useful as test fixtures (--out-dir).
    years = args.year or sorted(y for y in catalogue if y >= 2026)
    print("Available on data.gov.sg:", ", ".join(str(y) for y in sorted(catalogue)) or "none")
    entries = {}
    for year in years:
        meta = catalogue.get(year)
        if meta is None:
            print(f"{year}: not published on data.gov.sg yet — skipped", file=sys.stderr)
            continue
        rows = convert(fetch_records(meta["datasetId"]))
        validate(rows, year)
        path = write_year(year, rows)
        entries[year] = {
            "datasetId": meta["datasetId"],
            "name": meta.get("name"),
            "lastUpdatedAt": meta.get("lastUpdatedAt"),
            "fetchedOn": dt.date.today().isoformat(),
            "rows": len(rows),
        }
        print(f"OK  {year}: {len(rows)} rows -> {path}")
    if entries:
        update_manifest(entries)
    return 0 if entries else 1


if __name__ == "__main__":
    try:
        sys.exit(main())
    except ValidationError as e:
        print(f"VALIDATION FAILED: {e}", file=sys.stderr)
        sys.exit(2)
