#!/usr/bin/env python3
"""Turn the Open Food Facts CSV export into two files in data/.

Usage: import_open_food_facts.py en.openfoodfacts.org.products.csv.gz

foods_off.tsv.gz: the products that somebody can search by name. Every Belgian product plus popular
products from neighbouring countries.
barcodes_off.tsv.xz: everything else that a scanner can come across in Europe, with only the values
of the label. Of Belgian, Dutch and Luxembourgish products without usable values only the name is
kept, so that somebody who adds the values does not have to type that.

Rows whose numbers cannot be right are rejected. Values are never repaired or filled in.
"""
import gzip
import itertools
import lzma
import multiprocessing
import re
import sys
from pathlib import Path

DATA = Path(__file__).resolve().parent.parent / "data"
OUT = DATA / "foods_off.tsv.gz"
OUT_CODES = DATA / "barcodes_off.tsv.xz"
HOME = "en:belgium"
NEIGHBOURS = ("en:netherlands", "en:france", "en:germany", "en:luxembourg")
NEIGHBOUR_MIN_SCANS = 15

# Every product of these countries, and those of the rest of Europe that somebody scanned in the last year.
NEAR = {HOME, *NEIGHBOURS}
EUROPE = {f"en:{name}" for name in (
    "austria", "switzerland", "united-kingdom", "ireland", "spain", "portugal", "italy", "poland", "denmark", "sweden",
    "norway", "finland", "czech-republic", "slovakia", "slovenia", "hungary", "romania", "bulgaria", "croatia", "greece",
    "turkey", "morocco",
)}
NAMED = {HOME, "en:netherlands", "en:luxembourg"}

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


def can_be_scanned(code):
    """Whether the last digit fits the others. Shops give out codes that start with 2 themselves, so those mean something else everywhere."""
    padded = code.zfill(14)
    total = sum(int(digit) * (3 if place % 2 == 0 else 1) for place, digit in enumerate(padded[:13]))
    return int(code) >= 10**6 and (10 - total % 10) % 10 == int(padded[13]) and not (padded[0] == "0" and padded[1] == "2")


def searchable(cell, scans, countries, values):
    belgian = HOME in countries
    if values is None or not belgian and not (scans >= NEIGHBOUR_MIN_SCANS and any(c in countries for c in NEIGHBOURS)):
        return None
    serving = portion(cell)
    return (
        cell("code"), clean(cell("product_name"))[:120], clean(cell("brands").split(",")[0])[:60],
        compact(serving) if serving else "", clean(cell("serving_size"))[:40] if serving else "",
        # Belgian products rank ahead of equally popular foreign ones.
        str(scans * (4 if belgian else 1)),
        ";".join(f"{k}:{compact(v)}" for k, v in values.items()),
    )


def portion(cell):
    serving = number(cell("serving_quantity"))
    return serving if serving is not None and 1 <= serving <= 1500 else None


def short(value, decimals):
    if value is None:
        return ""
    text = f"{value:.{decimals}f}"
    return text.rstrip("0").rstrip(".") if decimals else text


def scannable(cell, scans, countries, values):
    if not can_be_scanned(cell("code")):
        return None
    if values is None:
        if not countries & NAMED:
            return None
        values = {}
    elif not (countries & NEAR or scans >= 1 and countries & EUROPE):
        return None
    serving = portion(cell)
    return (
        int(cell("code")), clean(cell("product_name"))[:60], clean(cell("brands").split(",")[0])[:30], compact(serving) if serving else "",
        short(values.get("kcal"), 0), *(short(values.get(k), 1) for k in ("protein", "carbs", "fat", "sugar", "satfat", "fiber")), short(values.get("sodium"), 0),
    )


def read(lines):
    """Both rows of every line, each None when the product does not belong in that file."""
    out = []
    for line in lines:
        cells = line.rstrip("\n").split("\t")
        if len(cells) != len(INDEX) or "en:" not in line:
            continue

        def cell(name):
            return cells[INDEX[name]]

        countries = set(cell("countries_tags").split(","))
        if not countries & (NEAR | EUROPE) or not re.fullmatch(r"\d{8,14}", cell("code")) or len(clean(cell("product_name"))) < 2:
            continue
        scans = int(number(cell("unique_scans_n")) or 0)
        values = None if "100g-energy" in cell("data_quality_errors_tags") else nutrients(cell)
        out.append((searchable(cell, scans, countries, values), scannable(cell, scans, countries, values)))
    return out


INDEX = {}


def main():
    rows, codes = [], {}
    with gzip.open(sys.argv[1], "rt", encoding="utf-8", errors="replace") as source:
        header = source.readline().rstrip("\n").split("\t")
        with multiprocessing.Pool(initializer=INDEX.update, initargs=({name: i for i, name in enumerate(header)},)) as pool:
            for part in pool.imap(read, iter(lambda: list(itertools.islice(source, 4000)), [])):
                rows += [row for row, _ in part if row]
                codes.update((code[0], code) for row, code in part if code and not row)
    rows.sort()
    for row in rows:
        codes.pop(int(row[0]), None)
    with open(OUT, "wb") as raw, gzip.GzipFile(filename="", fileobj=raw, mode="wb", mtime=0) as target:
        for row in rows:
            target.write(("\t".join(row) + "\n").encode())
    with lzma.open(OUT_CODES, "wb", preset=6) as target:
        for code in sorted(codes):
            target.write(("\t".join(map(str, codes[code])) + "\n").encode())
    for path, count in ((OUT, len(rows)), (OUT_CODES, len(codes))):
        print(f"{path.name}: {count} products, {path.stat().st_size / 1e6:.1f} MB")


if __name__ == "__main__":
    main()
