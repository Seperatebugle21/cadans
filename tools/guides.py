"""Links every exercise to its explanation: how to do it and what to watch out for.

The texts are in data/guides/*.txt, in English, Dutch, French and German. An exercise gets one text for its kind of
movement and at most two extra sentences for its own way of doing it (one arm, on a ball, with a pause ...).
data/guides/rules.txt says which text goes with which name.

    python3 tools/guides.py            shows which exercises share a text
    python3 tools/guides.py pull-up    shows only the texts whose key has "pull-up" in it
"""
import json
import pathlib
import re
import sys

FOLDER = pathlib.Path(__file__).resolve().parent.parent / "data" / "guides"
LANGUAGES = ("en", "nl", "fr", "de")
EXTRAS = 2


def texts():
    """The explanations (key: language: how, watch) and the extra sentences (key: language: sentence)."""
    main, extra = {}, {}
    for file in sorted(FOLDER.glob("*.txt")):
        if file.name == "rules.txt":
            continue
        for block in re.split(r"^(?=[@+])", file.read_text("utf-8"), flags=re.M)[1:]:
            key, *lines = [line.strip() for line in block.splitlines() if line.strip()]
            assert len(lines) == len(LANGUAGES), f"{file.name}: {key} needs {len(LANGUAGES)} lines"
            home = main if key[0] == "@" else extra
            assert key[1:] not in home, f"{key} is there twice"
            if key[0] == "@":
                parts = [line.split(" // ") for line in lines]
                assert all(len(part) == 2 for part in parts), f"{file.name}: {key} needs one // in every line"
                home[key[1:]] = dict(zip(LANGUAGES, parts))
            else:
                home[key[1:]] = dict(zip(LANGUAGES, lines))
    return main, extra


def rules():
    """The rules per part of rules.txt, in their order."""
    found, part = {}, None
    for line in (FOLDER / "rules.txt").read_text("utf-8").splitlines():
        line = line.strip()
        if not line or line.startswith("#"):
            continue
        if line.startswith("["):
            part = found.setdefault(line.strip("[]"), [])
        else:
            key, pattern = line.split(None, 1)
            part.append((key, re.compile(pattern)))
    return found


class Guides:
    """Finds the text of an exercise and keeps count of what was used."""

    def __init__(self):
        self.main, self.extra = texts()
        self.rules = rules()
        self.used, self.fitted = set(), set()

    def of(self, name, category):
        """The keys of what the app shows with an exercise: its text, then its extra sentences."""
        name = name.lower()
        order = {"yoga": ("yoga", "stretching"), "stretching": ("stretching", "other")}
        for part in order.get(category, ("other", "stretching")):
            for number, (key, pattern) in enumerate(self.rules[part]):
                if pattern.search(name):
                    self.fitted.add((part, number))
                    self.used.add(key)
                    return " ".join([key, *("+" + extra for extra in self.extras(name, key))])
        raise AssertionError(f"No explanation for: {name}")

    def extras(self, name, key):
        found = []
        for number, (extra, pattern) in enumerate(self.rules["extra"]):
            if len(found) < EXTRAS and extra not in found and pattern.search(f"{name} @{key}"):
                self.fitted.add(("extra", number))
                self.used.add("+" + extra)
                found.append(extra)
        return found

    def rows(self):
        """Everything for the database: a key and its texts per language."""
        yield from sorted(self.main.items())
        yield from sorted(("+" + key, texts) for key, texts in self.extra.items())

    def check(self):
        """Nothing may be left over: an unused text or rule is a mistake."""
        everything = set(self.main) | {"+" + key for key in self.extra}
        lost = [f"{part}: {key}" for part, all in self.rules.items() for number, (key, _) in enumerate(all) if (part, number) not in self.fitted]
        assert everything == self.used, f"Texts without an exercise: {sorted(everything - self.used)}"
        assert not lost, f"Rules without an exercise: {lost}"


if __name__ == "__main__":
    import sqlite3

    look = sys.argv[1] if len(sys.argv) > 1 else ""
    guides, groups = Guides(), {}
    for name, category in sqlite3.connect(FOLDER.parent.parent / "build/catalog/generic.db").execute("SELECT name, category FROM exercise ORDER BY name"):
        key, *extras = guides.of(name, category).split()
        groups.setdefault(key, []).append(" ".join([name, *extras]))
    for key in sorted(groups):
        if look in key:
            print(f"{key} [{len(groups[key])}]: {' | '.join(groups[key])}")
    if not look:
        guides.check()
