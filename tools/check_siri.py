#!/usr/bin/env python3
"""Look whether the questions for Siri are in a built app.

Usage: check_siri.py Cadans.app

Xcode reads the questions from the code while it builds, and leaves them out without an error when it cannot. Then the
app works, but Siri knows nothing. This compares what is in the app with SiriQuestions.swift.
"""
import json
import plistlib
import re
import sys
from pathlib import Path

CODE = Path(__file__).resolve().parent.parent / "iosApp/App/Core/SiriQuestions.swift"


def main():
    app = Path(sys.argv[1])
    wanted = set(re.findall(r"intent: (\w+)\(\)", CODE.read_text()))
    found = app / "Metadata.appintents/extract.actionsdata"
    if not found.exists():
        sys.exit("There are no questions for Siri in the app at all")
    text = found.read_text(encoding="utf-8")
    missing = {intent for intent in wanted if f'"{intent}"' not in text}
    if missing:
        sys.exit(f"Not in the app: {sorted(missing)}")
    questions = json.loads(text).get("autoShortcuts")
    print(f"Siri: {len(wanted)} questions, {len(questions) if questions is not None else 'an unknown number of'} with sentences")
    if not questions:
        sys.exit("The questions have no sentences")
    # The questions that share one shortcut. Xcode only takes them along when it can read all of their titles.
    shared = re.findall(r"^        \.(\w+): DisplayRepresentation\(", CODE.read_text(), re.M)
    enums = json.loads(text).get("enums", [])
    choices = next((e for e in (enums.values() if isinstance(enums, dict) else enums) if e.get("identifier") == "CoachQuestion"), None)
    if choices is None:
        sys.exit(f"The questions that share a shortcut are not in the app: {str(enums)[:600]}")
    cases = choices.get("cases", [])
    print(f"  {len(cases)} of the {len(shared)} questions that share a shortcut")
    if len(cases) != len(shared):
        sys.exit("Not every question that shares a shortcut is in the app")
    for language in ("en", "nl", "fr", "de"):
        with open(app / f"{language}.lproj/AppShortcuts.strings", "rb") as file:
            sentences = plistlib.load(file)
        print(f"  {language}: {len(sentences)} sentences")
    names = plistlib.loads((app / "Info.plist").read_bytes()).get("INAlternativeAppNames", [])
    if "Coach" not in [name.get("INAlternativeAppName") for name in names]:
        sys.exit("Siri does not know the app as Coach")


if __name__ == "__main__":
    main()
