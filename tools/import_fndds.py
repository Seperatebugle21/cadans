#!/usr/bin/env python3
"""Turn USDA FNDDS (what Americans eat, public domain) and data/dishes.tsv into data/foods_dishes.tsv.gz.

Usage: import_fndds.py surveyDownload.json

Dishes and ingredients from dishes.tsv get a name in every app language. Of the recipes in it the values are worked out from
their ingredients. The other foods of FNDDS come along with their English name, except what is only American or not a food
that somebody looks for. Run import_usda.py first: the recipes use its foods.
"""
import gzip
import json
import re
import sys

from import_usda import DATA, IDS, compact

MACROS = ("kcal", "protein", "carbs", "fat", "fiber", "sugar", "satfat", "sodium")
# What cooking hardly changes. How much of the vitamins a recipe loses is not known, so those stay out.
KEPT = (*MACROS, "calcium", "iron", "magnesium", "potassium", "zinc")
SKIP_KIND = re.compile(r"baby|formula|human milk|not included|nutritional bev|protein and nutritional|sandwich|water$|diet |fluid", re.I)
SKIP = re.compile(
    r"\bNFS\b|\bNS as\b|school|from restaurant|fast food|from frozen|from canned|canned, cooked|from pre-cooked|from dry mix|frozen meal|puerto rican|"
    r"nutrisystem|weight watchers|lean cuisine|slim|reconstituted|for use (on|with)|no added fat|fat added|made with (oil|butter|margarine|animal|cooking|coating|creamer|non)|"
    r"\bwith (butter|margarine|oil|creamer)|\(.*\)|fat free|lowfat|low fat|reduced fat|nonfat|light\b|diet\b|decaf|low sodium|reduced sodium|dietetic|not further|"
    r"baked or|all types|lettuce,? (and|&)|skin (not )?eaten|coating (not )?eaten|lean only|lean and fat|enriched|fortified|flavored$|other than|"
    r"excluding|including|ready-to-heat|topping from|additional ingredients|mexican style|; |creamed chipped|vegetable oil and|pressurized", re.I)
UNITS = {"piece", "slice", "portion", "glass", "cup", "can", "tablespoon", "teaspoon", "scoop"}


def row(code, en, names, grams, portion, popularity, values):
    return (code, en, "", str(grams), portion, str(popularity), ";".join(f"{k}:{compact(values[k])}" for k in IDS.values() if k in values), *names)


def usual_portion(food):
    """The first real measure that FNDDS gives, such as a cup or a slice."""
    for portion in sorted(food["foodPortions"], key=lambda p: p["sequenceNumber"]):
        if portion["gramWeight"] and not re.search(r"not specified|guideline", portion["portionDescription"], re.I):
            return compact(portion["gramWeight"]), portion["portionDescription"][:40]
    return "", ""


def cooked(recipe, known, name):
    parts, weight = recipe.removeprefix("mix:").split(">")
    totals, whole = {}, 0
    for part in parts.split(";"):
        food, grams = part.rsplit("=", 1)
        assert food in known, f"{name}: no food {food}"
        whole += float(grams)
        for key in KEPT:
            if key in known[food]:
                totals.setdefault(key, []).append((known[food][key], float(grams)))
    # A value counts when nearly everything in the recipe has it.
    values = {key: sum(v * g for v, g in found) / float(weight) for key, found in totals.items() if sum(g for _, g in found) >= 0.9 * whole}
    assert set(MACROS[:4]) <= values.keys(), name
    return values


def main():
    known = {}
    with gzip.open(DATA / "foods_generic.tsv.gz", "rt") as source:
        for line in source:
            cells = line.rstrip("\n").split("\t")
            known[cells[1]] = {k: float(v) for k, v in (pair.split(":") for pair in cells[6].split(";"))}
    foods = {}
    for food in json.load(open(sys.argv[1]))["SurveyFoods"]:
        values = {IDS[n["nutrient"]["id"]]: n["amount"] for n in food["foodNutrients"] if n["nutrient"]["id"] in IDS and n.get("amount") is not None}
        if set(MACROS[:4]) <= values.keys():
            foods[str(food["foodCode"])] = (food, values)
            known["@" + str(food["foodCode"])] = values
    dishes = [line.split("\t") for line in (DATA / "dishes.tsv").read_text().splitlines() if line and not line.startswith("#")]
    rows, used = [], set()
    # The recipes may use the other dishes, so those come first.
    for source, en, nl, fr, de, grams, portion in sorted(dishes, key=lambda dish: dish[0].startswith("mix:")):
        assert portion in UNITS, (en, portion)
        assert en not in used, f"Twice: {en}"
        used.add(en)
        if source.startswith("mix:"):
            code, values = "dish-" + re.sub(r"[^a-z]+", "-", en.lower()).strip("-"), cooked(source, known, en)
        else:
            code, values = f"fndds{source}", foods.pop(source)[1]
        known[en] = values
        rows.append(row(code, en, (nl, fr, de), grams, portion, 45000, values))
    named = len(rows)
    taken = {name.lower() for name in known}
    for code, (food, values) in foods.items():
        name = food["description"]
        if SKIP.search(name) or SKIP_KIND.search(food["wweiaFoodCategory"]["wweiaFoodCategoryDescription"]) or name.lower() in taken:
            continue
        rows.append(row(f"fndds{code}", name, ("", "", ""), *usual_portion(food), 0, values))
    rows.sort()
    assert len({cells[0] for cells in rows}) == len(rows)
    out = DATA / "foods_dishes.tsv.gz"
    with open(out, "wb") as raw, gzip.GzipFile(filename="", fileobj=raw, mode="wb", mtime=0) as target:
        for cells in rows:
            target.write(("\t".join(cells) + "\n").encode())
    print(f"{named} dishes with a name in every language, {len(rows) - named} more in English, {out.stat().st_size / 1e6:.1f} MB")


if __name__ == "__main__":
    main()
