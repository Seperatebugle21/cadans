#!/usr/bin/env python3
"""Build the read-only databases that ship inside the apps from the text files in data/.

Output: build/catalog/generic.db (exercises and USDA foods) and build/catalog/off.db (Open Food
Facts, ODbL). They stay separate files because ODbL is a share-alike licence.

When build/catalog/shared.json exists, the products that people added themselves go along too.
tools/fetch_products.py gets that file from the server.
"""
import collections
import gzip
import json
import lzma
import re
import sqlite3
import sys
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DATA = ROOT / "data"
SCHEMA = ROOT / "shared/src/commonMain/sqldelight/catalog/app/cadans/catalog/db/Catalog.sq"
OUT = ROOT / "build/catalog"
sys.path.insert(0, str(ROOT / "tools/drawings"))
from guides import Guides  # noqa: E402


def read(name):
    opener = {".gz": gzip.open, ".xz": lzma.open}.get(Path(name).suffix, open)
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
    rows = [row + [""] * (9 - len(row)) for row in [*read("exercises.tsv"), *read("exercises_own.tsv")]]
    # What we added ourselves stands next to its drawing.
    from register import OWN
    for *row, seconds in OWN.values():
        rows.append(row)
        if seconds is not None:
            timed[row[0]] = seconds
    guides = Guides()
    for row in rows:
        key, name, category, level, compound, equipment, pattern, primary, secondary = row
        rank, en, nl, fr, de = names.pop(key, ("0", name, "", "", ""))
        db.execute(
            "INSERT INTO exercise VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
            (key, en, translations(nl, fr, de), category, level, int(compound), equipment or None, pattern,
             primary, secondary, int(rank), timed.pop(key, SECONDS.get(pattern, 0)), drawings.pop(name, None),
             guides.of(name, category), name if name != en else None),
        )
    assert not names, f"Names without an exercise: {sorted(names)}"
    assert not timed, f"Seconds without an exercise: {sorted(timed)}"
    assert not drawings, f"Drawings without an exercise: {sorted(drawings)}"
    missing = [name for name, in db.execute("SELECT name FROM exercise WHERE drawing IS NULL")]
    assert not missing, f"Exercises without a drawing: {missing}"
    guides.check()
    for key, texts in guides.rows():
        db.execute("INSERT INTO guide VALUES (?,?)", (key, json.dumps(texts, ensure_ascii=False, separators=(",", ":"))))


# How many products go in one block. The app unpacks a whole block to read one of them.
BLOCK = 256


def add_barcodes(db):
    """More than a million products that only the scanner finds, packed so that they fit on a phone. Pack.kt reads this."""
    rows = [(int(row[0]), row[1:]) for row in read("barcodes_off.tsv.xz")]
    # Words that come back often, so that every block can point to them instead of repeating them.
    words = collections.Counter(word for _, row in rows[::7] for word in re.findall(r"\S+ ?", f"{row[0]}\n{row[1]}"))
    often = sorted(words.items(), key=lambda x: (-x[1] * (len(x[0]) - 2), x[0]))[:3600]
    dictionary = "".join(word for word, _ in reversed(often)).encode()[-32000:]
    db.execute("INSERT INTO extra VALUES ('words', ?)", (dictionary,))
    db.execute("INSERT INTO extra VALUES ('barcodes', ?)", (str(len(rows)).encode(),))
    for start in range(0, len(rows), BLOCK):
        block = rows[start:start + BLOCK]
        codes = [code for code, _ in block]
        steps = "\n".join(str(b - a) for a, b in zip(codes[:1] + codes, codes))
        # Column by column, because the same kind of text next to each other packs better.
        text = "\x01".join([steps, *("\n".join(column) for column in zip(*(row for _, row in block)))])
        packer = zlib.compressobj(9, zlib.DEFLATED, -15, 9, zlib.Z_DEFAULT_STRATEGY, dictionary)
        db.execute("INSERT INTO pack VALUES (?,?)", (codes[0], packer.compress(text.encode()) + packer.flush()))


def add_shared(db):
    path = OUT / "shared.json"
    if not path.exists():
        return 0
    products = json.loads(path.read_text(encoding="utf-8"))
    db.execute("INSERT INTO extra VALUES ('shared', ?)", (json.dumps(products, ensure_ascii=False, separators=(",", ":")).encode(),))
    return len(products)


def add_kitchen(db):
    """What recipes call the foods, so that Kitchen.kt can read a line such as "2 el olijfolie"."""
    rows = [(row + [""] * 6)[:6] for row in read("kitchen.tsv")]
    named = {code for code, in db.execute("SELECT code FROM food WHERE translations IS NOT NULL")}
    seen = set()
    for code, measures, *words in rows:
        assert code[0] == "?" or f"usda{code}" in named, f"No name in every language for {code}"
        for measure in measures.split():
            other = re.fullmatch(r"z|[a-z]+(?:@(\d+))?=[\d.]+", measure)
            assert other and (not other[1] or f"usda{other[1]}" in named), f"{code}: {measure}"
        for number, cell in enumerate(words):
            for phrase in filter(None, dict.fromkeys(cell.split(", "))):
                assert re.fullmatch(r"=?[a-z0-9]+( [a-z0-9]+)*", phrase), f"{code}: {phrase}"
                key = (number, phrase.lstrip("="))
                assert key not in seen, f"Two foods have the name {phrase}"
                seen.add(key)
    text = "\n".join("\t".join(row) for row in rows)
    db.execute("INSERT INTO extra VALUES ('kitchen', ?)", (text.encode(),))


def add_plate(db):
    """What a photo of a plate can show. The order is that of the numbers that the model gives, see tools/plate."""
    test = ROOT / "androidApp/src/androidTest/assets/plate.txt"
    known = [line.split("|")[1] for line in test.read_text().splitlines() if line.startswith("chance|")]
    assert known == [row[0] for row in read("plate.tsv")], "plate.tsv has other foods than the model was trained with"
    codes = dict(db.execute("SELECT name, code FROM food WHERE translations IS NOT NULL ORDER BY popularity"))
    rows = []
    for name, portion, piece, density, _, _, kin, mix in read("plate.tsv"):
        assert name in codes, f"No food with a name in every language: {name}"
        rows.append((codes[name], portion, piece, density, kin, mix))
    assert len({row[0] for row in rows}) == len(rows), "A food is twice in plate.tsv"
    db.execute("INSERT INTO extra VALUES ('plate', ?)", ("\n".join("\t".join(row) for row in rows).encode(),))


def finish(db):
    db.execute("INSERT INTO food_text(food_text) VALUES ('optimize')")
    db.commit()
    db.execute("VACUUM")
    db.close()


def count_barcodes(db):
    row = db.execute("SELECT data FROM extra WHERE name = 'barcodes'").fetchone()
    return int(row[0]) if row else 0


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    generic = create("generic.db")
    add_exercises(generic)
    add_foods(generic, [*read("foods_generic.tsv.gz"), *read("foods_dishes.tsv.gz")])
    add_kitchen(generic)
    add_plate(generic)
    shared = add_shared(generic)
    finish(generic)
    off = create("off.db")
    add_foods(off, [*read("foods_staples.tsv"), *read("foods_off.tsv.gz")])
    add_barcodes(off)
    finish(off)
    for path in sorted(OUT.glob("*.db")):
        db = sqlite3.connect(path)
        counts = [db.execute(f"SELECT COUNT(*) FROM {t}").fetchone()[0] for t in ("exercise", "drawing", "food")]
        print(f"{path.name}: {counts[0]} exercises, {counts[1]} drawings, {counts[2]} foods, {count_barcodes(db)} more barcodes, {path.stat().st_size / 1e6:.1f} MB")
    print(f"{shared} products from people")


if __name__ == "__main__":
    main()
