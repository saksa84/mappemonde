"""Produit les données de Mappemonde : pays, capitales et carte du monde.

    python -X utf8 tools/build_world.py      (nécessite numpy et shapely 2.1 ou plus)

Entrées dans tools/raw (voir docs/data-sources.md) : Natural Earth 5.1.2, pays et villes au 1:10 000 000.
Sorties dans app/src/main/assets/geo : countries.json et world.geometry.json.
"""
import json
import math
from pathlib import Path

import numpy as np
import shapely
from shapely.affinity import translate
from shapely.geometry import MultiPolygon, Point, Polygon, shape

ROOT = Path(__file__).resolve().parent.parent
RAW, OUT = ROOT / "tools/raw", ROOT / "app/src/main/assets/geo"
UNIT_KM, EARTH_KM = 0.1, 6378.137
LON_MIN, LON_MAX, LAT_MIN, LAT_MAX = -180, 212, -58, 83.7
TOLERANCE = 80      # simplification des grands pays, en unités de carte
SMALL_KM2 = 6000    # en dessous, le contour reste détaillé
REACH_KM = 150      # toucher la mer près d'une île d'un petit État insulaire le sélectionne

NAMES = {"CN": "Chine", "VN": "Vietnam", "FM": "Micronésie", "VA": "Vatican", "SV": "Salvador"}
# Pays dont la capitale ou sa graphie est précisée ici : nom, puis position si Natural Earth ne l'a pas.
CAPITALS = {
    "AG": "Saint John's", "BJ": "Porto-Novo", "BO": "Sucre", "CI": "Yamoussoukro", "CL": "Santiago",
    "KI": "Tarawa-Sud", "KZ": "Astana", "KW": "Koweït", "LK": "Sri Jayewardenepura Kotte", "MD": "Chisinau",
    "PS": "Ramallah", "SZ": "Mbabane", "TO": "Nuku'alofa", "TW": "Taipei", "TZ": "Dodoma", "UA": "Kyiv",
    "VA": "Vatican", "ZA": "Pretoria", "AE": "Abou Dabi", "ST": "São Tomé", "US": "Washington",
    "BI": ("Gitega", 29.925, -3.427), "GQ": ("Ciudad de la Paz", 10.823, 1.589),
    "NR": ("Yaren", 166.921, -0.548), "SS": ("Djouba", 31.6, 4.85),
}
# Ville de Natural Earth à utiliser quand il en propose plusieurs (ou sous un autre nom).
PLACE = {"BJ": "Porto-Novo", "BO": "Sucre", "CI": "Yamoussoukro", "CL": "Santiago", "IL": "Jerusalem", "JP": "Tokyo",
         "LK": "Sri Jayawardenepura Kotte", "MA": "Rabat", "MM": "Naypyidaw", "MY": "Kuala Lumpur", "NG": "Abuja",
         "NL": "Amsterdam", "PH": "Manila", "PS": "Ramallah", "SZ": "Mbabane", "TZ": "Dodoma", "ZA": "Pretoria"}
NOTES = {
    "BO": "Sucre est la capitale constitutionnelle ; le gouvernement siège à La Paz.",
    "CI": "Abidjan reste le principal centre économique.",
    "GQ": "Capitale depuis le décret du 2 janvier 2026 ; auparavant Malabo.",
    "ID": "Le transfert vers Nusantara est prévu, mais Jakarta reste la capitale.",
    "IL": "Capitale proclamée par Israël ; ce statut n'est pas reconnu par la plupart des pays.",
    "LK": "Colombo est la capitale économique.",
    "MY": "Le gouvernement siège à Putrajaya.",
    "NL": "Le gouvernement siège à La Haye.",
    "NR": "Nauru n'a pas de capitale officielle ; ses institutions sont à Yaren.",
    "PS": "Siège de l'administration ; Jérusalem-Est est revendiquée comme capitale.",
    "SZ": "Lobamba est la capitale royale et législative.",
    "TW": "Statut contesté : reconnu par une dizaine d'États environ.",
    "XK": "Indépendance reconnue par une partie des États seulement.",
    "ZA": "Trois capitales : Pretoria (exécutif), Le Cap (parlement) et Bloemfontein (justice).",
}
# Territoires rattachés au pays indiqué ; les autres dépendances sont un simple fond de carte.
MERGED = {"SOL": "SO", "CYN": "CY", "CNM": "CY", "KAB": "KZ", "USG": "CU", "BRI": "BR", "HKG": "CN", "MAC": "CN", "ALD": "FI"}
CONTINENTS = {"Europe": "EUROPE", "Asia": "ASIA", "Africa": "AFRICA", "Americas": "AMERICA", "Oceania": "OCEANIA"}


def mercator(lon, lat):
    lat = max(min(lat, 85.0), -85.0)
    return EARTH_KM * math.radians(lon) / UNIT_KM, -EARTH_KM * math.log(math.tan(math.pi / 4 + math.radians(lat) / 2)) / UNIT_KM


def polygons(geometry):
    if geometry.geom_type == "Polygon":
        return [geometry]
    return [p for g in getattr(geometry, "geoms", []) for p in polygons(g)]


def shift(key, region, lon):
    """Déplacement en longitude : le Pacifique est réuni à droite de la carte, sans coupure à 180°."""
    if key == "RU" or region == "Oceania":
        return 360 if lon < -155 or (key == "KI" and lon < 0) else 0
    return -360 if key == "US" and lon > 0 else 0


def area_km2(geometry):
    """Surface réelle approchée d'une géométrie projetée : on retire l'agrandissement de Mercator."""
    total = 0
    for p in polygons(geometry):
        lat = 2 * math.atan(math.exp(-p.centroid.y * UNIT_KM / EARTH_KM)) - math.pi / 2
        total += p.area * UNIT_KM ** 2 * math.cos(lat) ** 2
    return total


def main():
    flags = {f.stem for f in (RAW / "flags").glob("*.svg")}
    raw = json.loads((RAW / "ne_10m_admin_0_countries.geojson").read_text(encoding="utf-8"))["features"]
    window = shapely.box(*(lambda a, b: (a[0], a[1], b[0], b[1]))(mercator(LON_MIN, LAT_MAX), mercator(LON_MAX, LAT_MIN)))
    parts, info, codes = {}, {}, {}
    for f in raw:
        p = f["properties"]
        a3, iso = p["ADM0_A3"], p["ISO_A2_EH"]
        if a3 == "ATA":
            continue
        own = iso in flags and a3 not in MERGED and p["TYPE"] not in ("Lease", "Dependency")
        key = iso if own else MERGED.get(a3, "~" + a3)
        if own:
            info[key] = p
            codes[a3] = key
        for poly in polygons(shape(f["geometry"])):
            c = poly.representative_point()
            # Natural Earth dessine la Crimée avec la Russie ; l'ONU la reconnaît comme ukrainienne.
            owner = "UA" if key == "RU" and 32 < c.x < 36.7 and 44 < c.y < 46.3 else key
            parts.setdefault(owner, []).append(translate(poly, shift(key, p["REGION_UN"], c.x)))
    assert set(info) == flags, set(info) ^ flags

    keys = sorted(parts)
    merged = [shapely.make_valid(shapely.union_all(parts[k])) for k in keys]
    projected = [shapely.make_valid(shapely.transform(g, lambda a: np.array([mercator(x, y) for x, y in a]))) for g in merged]
    small = {k for k, g in zip(keys, projected) if k in info and area_km2(g) < SMALL_KM2}
    coarse = dict(zip(keys, shapely.coverage_simplify(projected, TOLERANCE)))
    # Petits pays détaillés : on ajuste les voisins simplifiés à leur vraie frontière, sans trou ni recouvrement.
    fine = {k: g.simplify(1 if area_km2(g) < 1000 else 4) for k, g in zip(keys, projected) if k in small}
    for k, g in fine.items():
        for n in keys:
            if n not in small and coarse[n].distance(coarse[k] if not coarse[k].is_empty else g) < 1:
                coarse[n] = shapely.union_all([coarse[n], coarse[k]]).difference(g)
        coarse[k] = g

    capitals = {}
    for f in json.loads((RAW / "ne_10m_populated_places.geojson").read_text(encoding="utf-8"))["features"]:
        p = f["properties"]
        iso = codes.get(p["ADM0_A3"])
        if not iso or not p["FEATURECLA"].startswith("Admin-0"):
            continue
        if p["NAME"] == PLACE.get(iso) or (iso not in PLACE and p["FEATURECLA"] == "Admin-0 capital"):
            assert iso not in capitals, (iso, p["NAME"])
            capitals[iso] = (p["NAME_FR"], *f["geometry"]["coordinates"])

    countries, features, context, points = [], [], [], 0
    for k in keys:
        limit = 5 if k in small else 1500
        kept = []
        everything = sorted(polygons(shapely.make_valid(coarse[k]).intersection(window)), key=lambda p: -p.area)
        for i, p in enumerate(everything):
            if i and p.area < limit:
                continue
            holes = [h for h in p.interiors if Polygon(h).area > (0.5 if k in ("IT", "ZA") else 500)]
            rings = [list(r.coords)[:-1] for r in (p.exterior, *holes)]
            digits = 1 if k in small else None
            kept.append([[round(c, digits) for xy in ring for c in xy] for ring in rings])
        points += sum(len(r) // 2 for p in kept for r in p)
        if k not in info:
            if kept:
                context.append({"polygons": kept})
            continue
        p = info[k]
        custom = CAPITALS.get(k)
        if isinstance(custom, tuple):
            name, lon, lat = custom
        else:
            name, lon, lat = capitals[k]
            name = custom or name
        x, y = mercator(lon + shift(k, p["REGION_UN"], lon), lat)
        original = projected[keys.index(k)]
        gap = original.distance(Point(x, y)) * UNIT_KM
        if gap > 5:
            print(f"  à vérifier : {name} ({k}) est à {gap:.0f} km de son pays")
        largest = max(polygons(coarse[k]), key=lambda q: q.area)
        lab = shapely.maximum_inscribed_circle(largest, tolerance=max(1, math.sqrt(largest.area) / 100)).coords[0]
        feature = {"id": k, "label": [round(c, 1) for c in lab], "capital": [round(x, 1), round(y, 1)], "polygons": kept}
        islands = area_km2(original) < 30000 and all(original.distance(o) > 100 for q, o in zip(keys, projected) if q in info and q != k)
        if islands:
            feature["reach"] = round(REACH_KM / UNIT_KM)
        features.append(feature)
        entity = {"id": k, "name": NAMES.get(k, p["NAME_FR"]), "capital": name, "continent": CONTINENTS[p["REGION_UN"]]}
        if k in NOTES:
            entity["note"] = NOTES[k]
        countries.append(entity)

    OUT.mkdir(parents=True, exist_ok=True)
    row = lambda o: json.dumps(o, ensure_ascii=False, separators=(",", ":"))
    (OUT / "countries.json").write_text('{"schemaVersion":1,"countries":[\n' + ",\n".join(map(row, countries)) + "\n]}\n", encoding="utf-8", newline="\n")
    head = {"schemaVersion": 1, "projection": "Mercator sphérique", "unitKm": UNIT_KM, "bounds": [round(c) for c in window.bounds], "maxZoom": 1500}
    (OUT / "world.geometry.json").write_text(row(head)[:-1] + ',"features":[\n' + ",\n".join(map(row, features)) + '\n],"context":[\n'
                                             + ",\n".join(map(row, context)) + "\n]}\n", encoding="utf-8", newline="\n")
    size = (OUT / "world.geometry.json").stat().st_size // 1024
    print(f"{len(countries)} pays ({len(small)} petits), {len(context)} territoires de fond, {points} sommets, {size} Ko")
    print("États insulaires :", " ".join(f["id"] for f in features if "reach" in f))
    for c in CONTINENTS.values():
        print(c, sum(e["continent"] == c for e in countries))
    print("; ".join(f"{e['name']}={e['capital']}" for e in countries))


if __name__ == "__main__":
    main()
