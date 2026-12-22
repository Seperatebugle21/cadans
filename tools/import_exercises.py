#!/usr/bin/env python3
"""Turn free-exercise-db into data/exercises.tsv, using only its factual fields.

Usage: import_exercises.py exercises.json
The origin of that dataset's instruction texts and photos is not documented, so neither is used.
Technique cues in the app are our own and are written per movement pattern.
"""
import json
import re
import sys
from pathlib import Path

OUT = Path(__file__).resolve().parent.parent / "data" / "exercises.tsv"
MUSCLES = {
    "quadriceps": "Quads", "hamstrings": "Hamstrings", "glutes": "Glutes", "calves": "Calves",
    "adductors": "Adductors", "abductors": "Abductors", "chest": "Chest", "shoulders": "Shoulders",
    "triceps": "Triceps", "biceps": "Biceps", "forearms": "Forearms", "lats": "Lats",
    "middle back": "UpperBack", "lower back": "LowerBack", "traps": "Traps", "abdominals": "Abs", "neck": "Neck",
}
EQUIPMENT = {
    "body only": "Bodyweight", "barbell": "Barbell", "e-z curl bar": "Barbell", "dumbbell": "Dumbbell",
    "kettlebells": "Kettlebell", "cable": "Cable", "machine": "Machine", "bands": "Bands",
}
LEVEL = {"beginner": "Beginner", "intermediate": "Intermediate", "expert": "Advanced"}


def pattern(e):
    n = e["name"].lower()
    first = e["primaryMuscles"][0]
    if e["category"] == "stretching":
        return "Stretch"
    if e["category"] == "cardio":
        return "Cardio"
    if e["category"] == "plyometrics" or re.search(r"\bjump|\bhop\b|bound", n):
        return "Jump"
    if re.search(r"farmer|carry|yoke", n):
        return "Carry"
    if first == "abdominals":
        return "Core"
    if e.get("mechanic") != "compound":
        return "Isolation"
    if re.search(r"lunge|split squat|step[- ]?up|single[- ]leg squat|pistol", n):
        return "Lunge"
    if re.search(r"deadlift|good morning|hip thrust|glute bridge|swing|clean|snatch|pull through|hyperextension|glute ham", n):
        return "Hinge"
    if re.search(r"squat|leg press|hack", n):
        return "Squat"
    if first in ("lats", "middle back", "traps", "lower back", "biceps"):
        return "PullVertical" if re.search(r"pull[- ]?up|\bchin|pulldown|pull-down", n) else "PullHorizontal" if "row" in n else "Isolation"
    if re.search(r"pull[- ]?up|chin[- ]?up", n):
        return "PullVertical"
    if first == "shoulders":
        return "PushVertical" if re.search(r"press|push|jerk", n) else "Isolation"
    if first in ("chest", "triceps"):
        return "PushHorizontal" if re.search(r"press|push[- ]?up|dip|bench", n) else "Isolation"
    return "Isolation"


def equipment(e):
    n = e["name"].lower()
    base = EQUIPMENT.get(e.get("equipment") or "")
    if base == "Bodyweight" and re.search(r"pull[- ]?up|chin[- ]?up|hanging|muscle up", n):
        return "PullUpBar"
    return base or ""


def main():
    rows, seen = [], set()
    for e in json.load(open(sys.argv[1])):
        name = re.sub(r"\s+", " ", e["name"]).strip()
        if name.lower() in seen:
            continue
        seen.add(name.lower())
        rows.append("\t".join((
            re.sub(r"[^a-z0-9]+", "-", e["id"].lower()).strip("-"), name, e["category"], LEVEL[e["level"]],
            "1" if e.get("mechanic") == "compound" else "0", equipment(e), pattern(e),
            ",".join(MUSCLES[m] for m in e["primaryMuscles"]),
            ",".join(MUSCLES[m] for m in e["secondaryMuscles"]),
        )))
    rows.sort()
    OUT.write_text("\n".join(rows) + "\n")
    print(len(rows), "exercises")


if __name__ == "__main__":
    main()
