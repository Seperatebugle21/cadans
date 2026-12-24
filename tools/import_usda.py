#!/usr/bin/env python3
"""Turn USDA SR Legacy (public domain, CC0) into data/foods_generic.tsv.gz.

Usage: import_usda.py FoodData_Central_sr_legacy_food_json_2018-04.json
Common foods get a short name in every app language from data/generic_names.tsv.
"""
import gzip
import json
import re
import sys
from pathlib import Path

DATA = Path(__file__).resolve().parent.parent / "data"
# USDA nutrient id -> key. Units in the source already match the stored units.
IDS = {
    1008: "kcal", 1003: "protein", 1005: "carbs", 1004: "fat", 1079: "fiber", 2000: "sugar", 1258: "satfat",
    1093: "sodium", 1106: "vita", 1165: "vitb1", 1166: "vitb2", 1167: "vitb3", 1175: "vitb6", 1190: "vitb9",
    1178: "vitb12", 1162: "vitc", 1114: "vitd", 1109: "vite", 1185: "vitk", 1087: "calcium", 1089: "iron",
    1090: "magnesium", 1092: "potassium", 1095: "zinc",
}
UNITS = {"kcal": "kcal", "protein": "g", "carbs": "g", "fat": "g", "fiber": "g", "sugar": "g", "satfat": "g"}
UG = {"vita", "vitb9", "vitb12", "vitd", "vitk"}
SKIP = re.compile(r"infant formula|babyfood|alaska native|navajo|\(hopi\)|apache|shoshone", re.I)


def compact(value):
    return f"{value:.3f}".rstrip("0").rstrip(".") or "0"


def main():
    names = {}
    for line in (DATA / "generic_names.tsv").read_text().splitlines():
        if not line.startswith("#"):
            cells = line.split("\t")
            names[int(cells[0])] = cells[1:]
    foods = json.load(open(sys.argv[1]))["SRLegacyFoods"]
    rows = []
    for food in foods:
        curated = names.pop(food["fdcId"], None)
        if not curated and SKIP.search(food["description"]):
            continue
        values = {}
        for item in food["foodNutrients"]:
            key = IDS.get(item["nutrient"]["id"])
            if key is None or item.get("amount") is None:
                continue
            unit = UNITS.get(key, "µg" if key in UG else "mg")
            assert item["nutrient"]["unitName"].replace("μ", "µ") == unit, (key, item["nutrient"])
            values[key] = item["amount"]
        if not {"kcal", "protein", "carbs", "fat"} <= values.keys():
            continue
        en, nl, fr, de, grams, portion, *cooking = curated or (
            re.sub(r"\s*\(Includes foods for USDA's.*?\)", "", food["description"]), "", "", "", "", "")
        # Who types "rice" ate it cooked, so the dry one comes after it. What is mostly for recipes comes after both.
        popularity = 0 if not curated else 40000 if cooking else 50000 if en.endswith(", dry") else 100000
        rows.append((
            f"usda{food['fdcId']}", en, "", grams, portion, str(popularity),
            ";".join(f"{k}:{compact(values[k])}" for k in IDS.values() if k in values), nl, fr, de,
        ))
    assert not names, f"Not found in the USDA file: {names}"
    rows.sort()
    out = DATA / "foods_generic.tsv.gz"
    with open(out, "wb") as raw, gzip.GzipFile(filename="", fileobj=raw, mode="wb", mtime=0) as target:
        for row in rows:
            target.write(("\t".join(row) + "\n").encode())
    print(f"{len(rows)} foods, {out.stat().st_size / 1e6:.1f} MB")


if __name__ == "__main__":
    main()
