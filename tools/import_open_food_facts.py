#!/usr/bin/env python3
"""Turn the Open Food Facts CSV export into data/foods_off.tsv.gz.

Usage: import_open_food_facts.py en.openfoodfacts.org.products.csv.gz

Keeps every Belgian product plus popular products from neighbouring countries, and rejects rows
whose numbers cannot be right. Values are never repaired or filled in.
"""
import gzip
import re
import sys
from pathlib import Path

OUT = Path(__file__).resolve().parent.parent / "data" / "foods_off.tsv.gz"
HOME = "en:belgium"
NEIGHBOURS = ("en:netherlands", "en:france", "en:germany", "en:luxembourg")
NEIGHBOUR_MIN_SCANS = 15

# column -> (key, factor from grams to the stored unit)
MACROS = {
    "energy-kcal_100g": ("kcal", 1), "proteins_100g": ("protein", 1),
    "carbohydrates_100g": ("carbs", 1), "fat_100g": ("fat", 1),
}
LABEL = {
    "fiber_100g": ("fiber", 1), "sugars_100g": ("sugar", 1), "saturated-fat_100g": ("satfat", 1),
    "sodium_100g": ("sodium", 1e3),
}
MICROS = {
    "vitamin-a_100g": ("vita", 1e6), "vitamin-b1_100g": ("vitb1", 1e3), "vitamin-b2_100g": ("vitb2", 1e3),
    "vitamin-pp_100g": ("vitb3", 1e3), "vitamin-b6_100g": ("vitb6", 1e3), "vitamin-b9_100g": ("vitb9", 1e6),
    "vitamin-b12_100g": ("vitb12", 1e6), "vitamin-c_100g": ("vitc", 1e3), "vitamin-d_100g": ("vitd", 1e6),
    "vitamin-e_100g": ("vite", 1e3), "vitamin-k_100g": ("vitk", 1e6), "calcium_100g": ("calcium", 1e3),
    "iron_100g": ("iron", 1e3), "magnesium_100g": ("magnesium", 1e3), "potassium_100g": ("potassium", 1e3),
    "zinc_100g": ("zinc", 1e3),
}


def number(text):
    try:
        value = float(text)
    except ValueError:
        return None
    return value if 0 <= value < 1e6 else None


def digits(text):
    return len(text.lower().split("e")[0].replace(".", "").strip("0"))


def compact(value):
    return f"{value:.2f}".rstrip("0").rstrip(".") if value < 100 else f"{value:.0f}"


def clean(text):
    return re.sub(r"\s+", " ", text.replace("&quot;", '"').replace("&amp;", "&")).strip()


def nutrients(cell):
    """Returns the nutrient map, or None when the row is not trustworthy."""
    out = {}
    for column, (key, factor) in MACROS.items():
        value = number(cell(column))
        if value is None:
            return None
        out[key] = value * factor
    fiber = number(cell("fiber_100g")) or 0
    if out["protein"] + out["carbs"] + out["fat"] > 105 or out["kcal"] > 920:
        return None
    computed = 4 * out["protein"] + 4 * out["carbs"] + 9 * out["fat"] + 2 * fiber
    # Alcohol and polyols carry energy that the macros do not show, hence the generous margin.
    if abs(computed - out["kcal"]) > max(40, 0.25 * out["kcal"]):
        return None
    for column, (key, factor) in LABEL.items():
        value = number(cell(column))
        if value is not None and digits(cell(column)) <= 5:
            out[key] = value * factor
    if out.get("sugar", 0) > out["carbs"] + 0.5 or out.get("satfat", 0) > out["fat"] + 0.5:
        return None
    # Most micronutrients in the export are computed from the ingredient list. Those show up with
    # many decimals; one such value makes the whole set an estimate, so none of it is kept.
    declared = {c: cell(c) for c in MICROS if cell(c)}
    if declared and all(digits(text) <= 3 for text in declared.values()):
        for column, text in declared.items():
            value = number(text)
            if value:
                key, factor = MICROS[column]
                out[key] = value * factor
    return out


def main():
    kept = seen = 0
    with gzip.open(sys.argv[1], "rt", encoding="utf-8", errors="replace") as source:
        header = source.readline().rstrip("\n").split("\t")
        index = {name: i for i, name in enumerate(header)}
        rows = []
        for line in source:
            if "en:belgium" not in line and not any(c in line for c in NEIGHBOURS):
                continue
            cells = line.rstrip("\n").split("\t")
            if len(cells) != len(header):
                continue

            def cell(name):
                return cells[index[name]]

            scans = int(number(cell("unique_scans_n")) or 0)
            countries = cell("countries_tags").split(",")
            belgian = HOME in countries
            if not belgian and not (scans >= NEIGHBOUR_MIN_SCANS and any(c in countries for c in NEIGHBOURS)):
                continue
            seen += 1
            name = clean(cell("product_name"))
            code = cell("code")
            if len(name) < 2 or not re.fullmatch(r"\d{8,14}", code):
                continue
            if "100g-energy" in cell("data_quality_errors_tags"):
                continue
            values = nutrients(cell)
            if values is None:
                continue
            serving = number(cell("serving_quantity"))
            if serving is not None and not 1 <= serving <= 1500:
                serving = None
            rows.append((
                code, name[:120], clean(cell("brands").split(",")[0])[:60],
                compact(serving) if serving else "", clean(cell("serving_size"))[:40] if serving else "",
                # Belgian products rank ahead of equally popular foreign ones.
                str(scans * (4 if belgian else 1)),
                ";".join(f"{k}:{compact(v)}" for k, v in values.items()),
            ))
            kept += 1
    rows.sort()
    with open(OUT, "wb") as raw, gzip.GzipFile(filename="", fileobj=raw, mode="wb", mtime=0) as target:
        for row in rows:
            target.write(("\t".join(row) + "\n").encode())
    print(f"{seen} candidates, {kept} kept, {OUT.stat().st_size / 1e6:.1f} MB")


if __name__ == "__main__":
    main()
