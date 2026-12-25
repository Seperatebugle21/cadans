#!/usr/bin/env python3
"""Work out the usual values of everyday foods that the American tables do not have, such as speculoos or skyr.

Usage: import_staples.py [key ...]

Reads data/staples.tsv (names in four languages and the words to look for) and the two extracts of Open Food Facts,
and writes data/foods_staples.tsv: per food the middle value of all products whose name fits. The result is derived from
Open Food Facts, so it goes into off.db and falls under the ODbL. Prints how much the products differ, to check by eye.
With keys it only prints those.
"""
import bisect
import gzip
import lzma
import multiprocessing
import re
import statistics
import sys
import unicodedata
from pathlib import Path

DATA = Path(__file__).resolve().parent.parent / "data"
KEYS = ("kcal", "protein", "carbs", "fat", "sugar", "satfat", "fiber", "sodium")
LEAST = 5


def plain(text):
    text = unicodedata.normalize("NFD", text.lower().replace("œ", "oe").replace("ß", "ss"))
    return "".join(c for c in text if not unicodedata.combining(c))


def products():
    """Name and values of every product, each combination once: many shops sell the same thing."""
    seen = set()
    with gzip.open(DATA / "foods_off.tsv.gz", "rt") as source:
        for line in source:
            cells = line.rstrip("\n").split("\t")
            values = dict(pair.split(":") for pair in cells[6].split(";"))
            seen.add((plain(cells[1]), tuple(values.get(key, "") for key in KEYS)))
    with lzma.open(DATA / "barcodes_off.tsv.xz", "rt") as source:
        for line in source:
            cells = line.rstrip("\n").split("\t")
            kcal, protein, carbs, fat, sugar, satfat, fiber, sodium = cells[4:12]
            if kcal:
                seen.add((plain(cells[1]), (kcal, protein, carbs, fat, sugar, satfat, fiber, sodium)))
    return sorted(seen)


def middle(texts, least):
    numbers = [float(text) for text in texts if text]
    return statistics.median(numbers) if len(numbers) >= least else None


def fitting(row):
    """The products that belong to one food. A word has to begin and end where the name has a word."""
    words, without = row[7], row[8] if len(row) > 8 else ""
    without = re.compile(without) if without else None
    wanted = re.compile(rf"(?m)(?<![a-z0-9])(?:{words})(?![a-z0-9])")
    lines = sorted({bisect.bisect_right(STARTS, match.start()) - 1 for match in wanted.finditer(NAMES[0])})
    return [FOUND[number] for number in lines if not (without and without.search(FOUND[number][0]))]


FOUND, NAMES, STARTS = [], [], []


def main():
    FOUND.extend(products())
    NAMES.append("\n".join(name for name, _ in FOUND))
    STARTS.extend([0, *(match.end() for match in re.finditer("\n", NAMES[0]))])
    foods = [line.split("\t") for line in (DATA / "staples.tsv").read_text().splitlines() if not line.startswith("#")]
    only = sys.argv[1:]
    if only:
        foods = [food for food in foods if food[0] in only]
    rows = []
    with multiprocessing.get_context("fork").Pool() as pool:
        for food, fits in zip(foods, pool.imap(fitting, foods)):
            key, en, nl, fr, de, grams, label = food[:7]
            if len(fits) < LEAST:
                print(f"{key:18} only {len(fits)}")
                continue
            values = {name: middle([v[place] for _, v in fits], LEAST) for place, name in enumerate(KEYS)}
            low, _, high = statistics.quantiles([float(v[0]) for _, v in fits], n=4)
            print(f"{key:18} {len(fits):5}  {values['kcal']:.0f} ({low:.0f}-{high:.0f})  "
                  + " ".join("-" if values[k] is None else f"{values[k]:g}" for k in KEYS[1:]) + "  | "
                  + " / ".join(name for name, _ in fits[:: max(1, len(fits) // 4)][:4]))
            rows.append((f"staple-{key}", en, "", grams, label, "45000",
                         ";".join(f"{name}:{value:.1f}".removesuffix(".0") for name, value in values.items() if value is not None), nl, fr, de))
    if not only:
        (DATA / "foods_staples.tsv").write_text("".join("\t".join(row) + "\n" for row in rows))
    print(f"{len(rows)} foods")


if __name__ == "__main__":
    main()
