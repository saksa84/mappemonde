"""Dessine les silhouettes des continents du menu à partir de la carte du jeu.

    python -X utf8 tools/build_icons.py      (nécessite numpy et shapely ; après build_world.py)

Sortie : app/src/main/res/drawable/ic_level_*.xml, une forme blanche que l'application teinte.
Chaque continent est projeté autour de son centre (azimutale équivalente de Lambert), le monde en Equal Earth.
"""
import json
import math
from pathlib import Path

import numpy as np
import shapely
from shapely.geometry import MultiPolygon, Polygon, box

ROOT = Path(__file__).resolve().parent.parent
GEO, OUT = ROOT / "app/src/main/assets/geo", ROOT / "app/src/main/res/drawable"
RADIUS = 63781.37
SIZE, MARGIN = 96, 3
# Continent : centre de la projection, puis cadre gardé (ouest, sud, est, nord).
VIEWS = {
    "EUROPE": ((15, 52), (-25, 34, 60, 72)),
    "ASIA": ((90, 30), (25, -11, 180, 78)),
    "AFRICA": ((18, 2), (-26, -36, 52, 38)),
    "AMERICA": ((-85, 10), (-170, -56, -10, 83.7)),
    "OCEANIA": ((150, -22), (110, -48, 180, 1)),
}


def lonlat(points):
    return np.column_stack([np.degrees(points[:, 0] / RADIUS), np.degrees(2 * np.arctan(np.exp(-points[:, 1] / RADIUS)) - math.pi / 2)])


def lambert(center):
    lon0, lat0 = map(math.radians, center)

    def project(points):
        lon, lat = np.radians(points[:, 0]) - lon0, np.radians(points[:, 1])
        k = np.sqrt(2 / (1 + math.sin(lat0) * np.sin(lat) + math.cos(lat0) * np.cos(lat) * np.cos(lon)))
        return np.column_stack([k * np.cos(lat) * np.sin(lon), -k * (math.cos(lat0) * np.sin(lat) - math.sin(lat0) * np.cos(lat) * np.cos(lon))])
    return project


def equal_earth(points):
    a1, a2, a3, a4 = 1.340264, -0.081106, 0.000893, 0.003796
    lon, t = np.radians(points[:, 0] - 11), np.arcsin(math.sqrt(3) / 2 * np.sin(np.radians(points[:, 1])))
    x = 2 * math.sqrt(3) * lon * np.cos(t) / (3 * (9 * a4 * t**8 + 7 * a3 * t**6 + 3 * a2 * t**2 + a1))
    return np.column_stack([x, -(a4 * t**9 + a3 * t**7 + a2 * t**3 + a1 * t)])


def region(shape):
    """Continent d'une dépendance (simple fond de carte dans le jeu), pour ne pas trouer les silhouettes."""
    x, y = shape.centroid.coords[0]
    return "AMERICA" if -170 < x < -30 and y > -58 else "AFRICA" if x < 60 and y < 30 else "OCEANIA" if x > 130 else "EUROPE"


def write(name, land, project, smallest):
    shape = shapely.transform(shapely.segmentize(land, 1), project)
    west, north, east, south = shape.bounds
    scale = (SIZE - 2 * MARGIN) / max(east - west, south - north)
    dx, dy = (SIZE - (east - west) * scale) / 2 - west * scale, (SIZE - (south - north) * scale) / 2 - north * scale
    shape = shapely.transform(shape, lambda p: p * scale + [dx, dy])
    # On soude les îles proches et on arrondit : à 50 dp, les détails fins ne feraient que du bruit.
    shape = shape.buffer(0.35).buffer(-0.2).simplify(0.25)
    parts = [p for p in getattr(shape, "geoms", [shape]) if p.area > smallest]
    rings = [r for p in parts for r in [p.exterior, *(i for i in p.interiors if Polygon(i).area > 2)]]
    path = "".join("M" + "L".join(f"{x:.1f},{y:.1f}" for x, y in r.coords[:-1]) + "z" for r in rings)
    (OUT / f"ic_level_{name.lower()}.xml").write_text(
        '<?xml version="1.0" encoding="utf-8"?>\n<!-- Produit par tools/build_icons.py : ne pas modifier à la main. -->\n'
        f'<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="{SIZE}dp" android:height="{SIZE}dp" '
        f'android:viewportWidth="{SIZE}" android:viewportHeight="{SIZE}">\n'
        f'    <path android:fillColor="#FFFFFF" android:fillType="evenOdd" android:pathData="{path}" />\n</vector>\n', encoding="utf-8", newline="\n")
    print(name, len(path), "caractères")


def main():
    continents = {c["id"]: c["continent"] for c in json.loads((GEO / "countries.json").read_text("utf-8"))["countries"]}
    world = json.loads((GEO / "world.geometry.json").read_text("utf-8"))
    land = {name: [] for name in VIEWS}
    for feature in world["features"] + world["context"]:
        rings = [[lonlat(np.array(r, float).reshape(-1, 2)) for r in p] for p in feature["polygons"]]
        shape = shapely.make_valid(MultiPolygon([Polygon(p[0], p[1:]) for p in rings]))
        land[continents[feature["id"]] if "id" in feature else region(shape)].append(shape)
        if feature.get("id") == "RU":   # la Sibérie complète la silhouette de l'Asie
            land["ASIA"].append(shape.intersection(box(60, 0, 180, 90)))
    merged = {name: shapely.union_all(shapes) for name, shapes in land.items()}
    for name, (center, frame) in VIEWS.items():
        write(name, merged[name].intersection(box(*frame)), lambert(center), 0.6)
    write("WORLD", shapely.union_all(list(merged.values())).intersection(box(-169, -56, 191, 83.7)), equal_earth, 0.5)


if __name__ == "__main__":
    main()
