#!/usr/bin/env python3
"""Build the read-only databases that ship inside the apps from the text files in data/.

Output: build/catalog/generic.db (exercises and USDA foods) and build/catalog/off.db (Open Food
Facts, ODbL). They stay separate files because ODbL is a share-alike licence.
"""
import gzip
import json
import re
import sqlite3
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DATA = ROOT / "data"
SCHEMA = ROOT / "shared/src/commonMain/sqldelight/catalog/app/cadans/catalog/db/Catalog.sq"
OUT = ROOT / "build/catalog"
sys.path.insert(0, str(ROOT / "tools/drawings"))


def read(name):
    opener = gzip.open if name.endswith(".gz") else open
    with opener(DATA / name, "rt", encoding="utf-8") as f:
        for line in f:
            if line.strip() and not line.startswith("#"):
                yield line.rstrip("\n").split("\t")


def create(name):
    path = OUT / name
    path.unlink(missing_ok=True)
    db = sqlite3.connect(path)
    # The schema in Catalog.sq is the single source of truth.
    for statement in re.findall(r"^CREATE .*?;", SCHEMA.read_text(), re.S | re.M):
        db.execute(statement)
    db.execute("PRAGMA user_version = 1")
    return db


def packed(text):
    return json.dumps({k: float(v) for k, v in (p.split(":") for p in text.split(";"))}, separators=(",", ":"))


def translations(nl, fr, de):
    return json.dumps({"nl": nl, "fr": fr, "de": de}, ensure_ascii=False, separators=(",", ":")) if nl else None


def add_foods(db, rows):
    for number, row in enumerate(rows, 1):
        code, name, brand, grams, label, popularity, values, *names = row
        nl, fr, de = names if len(names) == 3 else ("", "", "")
        db.execute(
            "INSERT INTO food VALUES (?,?,?,?,?,?,?,?,?)",
            (number, code, name, translations(nl, fr, de), brand or None, float(grams) if grams else None,
             label or None, int(popularity), packed(values)),
        )
        words = " ".join(dict.fromkeys(filter(None, (name, nl, fr, de))))
        db.execute("INSERT INTO food_text(rowid, name, brand) VALUES (?,?,?)", (number, words, brand))


# How long a set of these usually lasts. Everything else is counted in repetitions, unless exercises_timed.tsv says otherwise.
SECONDS = {"Stretch": 30, "Carry": 40, "Cardio": 600}


def add_drawings(db):
    """The drawings from tools/drawings, and which one goes with the English name of an exercise."""
    import everything
    from pack import pack
    assert not everything.FAULTS, "Drawings that cannot be right:\n" + "\n".join(everything.FAULTS)
    numbers, of = {}, {}
    for name, drawing in everything.ALL.items():
        data = pack(drawing)
        if data not in numbers:
            numbers[data] = len(numbers) + 1
            db.execute("INSERT INTO drawing VALUES (?,?)", (numbers[data], data))
        of[name] = numbers[data]
    return of


def add_exercises(db):
    names = {row[0]: row[1:] for row in read("exercise_names.tsv")}
    timed = {row[0]: int(row[1]) for row in read("exercises_timed.tsv")}
    drawings = add_drawings(db)
    for row in [*read("exercises.tsv"), *read("exercises_own.tsv")]:
        row += [""] * (9 - len(row))
        key, name, category, level, compound, equipment, pattern, primary, secondary = row
        rank, en, nl, fr, de = names.pop(key, ("0", name, "", "", ""))
        db.execute(
            "INSERT INTO exercise VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?)",
            (key, en, translations(nl, fr, de), category, level, int(compound), equipment or None, pattern,
             primary, secondary, int(rank), timed.pop(key, SECONDS.get(pattern, 0)), drawings.pop(name, None)),
        )
    assert not names, f"Names without an exercise: {sorted(names)}"
    assert not timed, f"Seconds without an exercise: {sorted(timed)}"
    assert not drawings, f"Drawings without an exercise: {sorted(drawings)}"
    missing = [name for name, in db.execute("SELECT name FROM exercise WHERE drawing IS NULL")]
    assert not missing, f"Exercises without a drawing: {missing}"


def finish(db):
    db.execute("INSERT INTO food_text(food_text) VALUES ('optimize')")
    db.commit()
    db.execute("VACUUM")
    db.close()


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    generic = create("generic.db")
    add_exercises(generic)
    add_foods(generic, read("foods_generic.tsv.gz"))
    finish(generic)
    off = create("off.db")
    add_foods(off, read("foods_off.tsv.gz"))
    finish(off)
    for path in sorted(OUT.glob("*.db")):
        db = sqlite3.connect(path)
        counts = [db.execute(f"SELECT COUNT(*) FROM {t}").fetchone()[0] for t in ("exercise", "drawing", "food")]
        print(f"{path.name}: {counts[0]} exercises, {counts[1]} drawings, {counts[2]} foods, {path.stat().st_size / 1e6:.1f} MB")


if __name__ == "__main__":
    main()
