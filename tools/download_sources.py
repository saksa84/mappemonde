"""Télécharge les sources à des versions fixées dans tools/raw (ignoré par Git).

    python -X utf8 tools/download_sources.py
"""
import concurrent.futures
import json
import urllib.request
from pathlib import Path

RAW = Path(__file__).resolve().parent / "raw"
NATURAL_EARTH = "https://raw.githubusercontent.com/nvkelso/natural-earth-vector/v5.1.2/geojson"
FLAGS = "https://raw.githubusercontent.com/hampusborgos/country-flags/c09927e63705529bbf59ca6684cd9b23225dddad/svg"


def fetch(url, target):
    if not target.exists():
        request = urllib.request.Request(url, headers={"User-Agent": "geo-quiz-build/0.1"})
        target.write_bytes(urllib.request.urlopen(request, timeout=300).read())


def main():
    (RAW / "flags").mkdir(parents=True, exist_ok=True)
    for name in ("ne_10m_admin_0_countries.geojson", "ne_10m_populated_places.geojson"):
        fetch(f"{NATURAL_EARTH}/{name}", RAW / name)
    data = Path(__file__).resolve().parent.parent / "app/src/main/assets/geo/countries.json"
    ids = [c["id"] for c in json.loads(data.read_text(encoding="utf-8"))["countries"]]
    with concurrent.futures.ThreadPoolExecutor(8) as pool:
        list(pool.map(lambda i: fetch(f"{FLAGS}/{i.lower()}.svg", RAW / "flags" / f"{i}.svg"), ids))
    print(f"OK : 2 cartes et {len(ids)} drapeaux")


if __name__ == "__main__":
    main()
