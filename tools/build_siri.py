#!/usr/bin/env python3
"""Put the questions for Siri from i18n/siri.psv where Xcode looks for them.

Xcode reads the sentences from the code while it builds, without running it. So they have to stand in SiriQuestions.swift
word for word, with their translations in AppShortcuts.strings and Localizable.xcstrings.
"""
import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
CODE = ROOT / "iosApp/App/Core/SiriQuestions.swift"
CATALOG = ROOT / "iosApp/Shared/Localizable.xcstrings"
LANGUAGES = ("en", "nl", "fr", "de")
# "At most 1,000 trigger phrases for your entire app", with all combinations of parameters: https://developer.apple.com/videos/play/wwdc2023/10102/
MOST = 1000
APP, SUBJECT = "${applicationName}", "${subject}"


def read():
    """The sentences of every kind, and the shared questions with what Coach has to understand."""
    kinds, questions, lines = {}, {}, None
    for number, line in enumerate((ROOT / "i18n/siri.psv").read_text("utf-8").splitlines(), 1):
        if not line.strip() or line.startswith("#"):
            continue
        if head := re.fullmatch(r"\[(\?)?(\w+)(?: (\w+))?\]", line):
            lines = (questions if head[1] else kinds).setdefault(head[2], [])
            continue
        texts = [part.strip() for part in line.split(" | ")]
        if len(texts) != 4 or lines is None or '"' in line:
            raise SystemExit(f"siri.psv:{number}: {line}")
        lines.append(texts)
    return kinds, questions


def case(name):
    return name[0].lower() + name[1:]


def code(kinds, questions):
    text = CODE.read_text("utf-8")
    for name, sentences in kinds.items():
        phrases = "".join(f'                "{s[0]}",\n'.replace("@", r"\(.applicationName)").replace("$", r"\(\.$subject)") for s in sentences)
        text, found = re.subn(rf"(intent: {name}Intent\(\),\n            phrases: \[\n).*?(            \],)", lambda m: m[1] + phrases + m[2], text, flags=re.S)
        if found != 1:
            raise SystemExit(f"SiriQuestions.swift has no shortcut {name}")
    rows = []
    for name, ways in questions.items():
        others = ", ".join(f'"SiriAsk{name}{i}"' for i in range(2, len(ways) + 1))
        rows.append(f'        .{case(name)}: DisplayRepresentation(title: "SiriAsk{name}", synonyms: [{others}]),\n')
    cases = "".join(f"    case {case(name)}\n" for name in questions)
    text = re.sub(r"(// Questions, by build_siri.py\n).*?(    // End\n)", lambda m: m[1] + cases + "\n    static let typeDisplayRepresentation: TypeDisplayRepresentation = \"SiriQuestionPart\"\n"
                  + "    static let caseDisplayRepresentations: [CoachQuestion: DisplayRepresentation] = [\n" + "".join(rows) + "    ]\n" + m[2], text, flags=re.S)
    CODE.write_text(text, "utf-8")


def sentences(kinds):
    for at, language in enumerate(LANGUAGES):
        out = ["/* What somebody says to Siri. The key is the sentence in SiriQuestions.swift. By build_siri.py, from siri.psv. */"]
        for name, lines in kinds.items():
            out += ["", f"/* {name} */"]
            for line in lines:
                key, said = (text.replace("$", SUBJECT).replace("@", APP) for text in (line[0], line[at]))
                out.append(f'"{key}" = "{said}";')
        (ROOT / f"iosApp/App/Resources/{language}.lproj/AppShortcuts.strings").write_text("\n".join(out) + "\n", "utf-8")


def titles(questions):
    catalog = json.loads(CATALOG.read_text("utf-8"))
    strings = {key: value for key, value in catalog["strings"].items() if not re.match(r"SiriAsk(?!About$)", key)}
    for name, ways in questions.items():
        for i, way in enumerate(ways, 1):
            unit = {language: {"stringUnit": {"state": "translated", "value": way[at]}} for at, language in enumerate(LANGUAGES)}
            strings[f"SiriAsk{name}{i if i > 1 else ''}"] = {"extractionState": "manual", "localizations": unit}
    catalog["strings"] = strings
    CATALOG.write_text(json.dumps(catalog, indent=2) + "\n", "utf-8")


if __name__ == "__main__":
    kinds, questions = read()
    total = len(LANGUAGES) * (sum(map(len, kinds.values())) + (len(kinds["AskAbout"]) * sum(map(len, questions.values()))))
    if total > MOST:
        raise SystemExit(f"{total} sentences in all languages together, and iOS takes {MOST}")
    code(kinds, questions)
    sentences(kinds)
    titles(questions)
    ways = sum(len(lines) for name, lines in kinds.items() if name != "AskAbout")
    print(f"{ways} sentences, and {len(questions)} questions in {sum(map(len, questions.values()))} ways: {total} in all languages")
