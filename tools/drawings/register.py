"""All drawings by the English name of the exercise, and what is known about the exercises that we added ourselves."""
import re

from figure import PROBLEMS, Drawing

ALL = {}
FAULTS = []
OWN = {}

EQUIPMENT = dict(bw="Bodyweight", bb="Barbell", db="Dumbbell", kb="Kettlebell", cb="Cable", mc="Machine", bd="Bands", pu="PullUpBar", ot="")
PATTERN = dict(sq="Squat", hi="Hinge", lu="Lunge", ph="PushHorizontal", pv="PushVertical", rh="PullHorizontal", rv="PullVertical", iso="Isolation",
               co="Core", ca="Carry", ju="Jump", cd="Cardio", st="Stretch")
LEVEL = dict(b="Beginner", i="Intermediate", a="Advanced")
MUSCLE = dict(qu="Quads", ha="Hamstrings", gl="Glutes", ca="Calves", ad="Adductors", od="Abductors", ch="Chest", sh="Shoulders", tr="Triceps", bi="Biceps",
              fo="Forearms", la="Lats", ub="UpperBack", lb="LowerBack", tp="Traps", ab="Abs", ne="Neck")
CATEGORY = dict(st="stretching", cd="cardio", ju="plyometrics", ca="strongman")
ONE_JOINT = ("iso", "co", "st", "cd")


def move(names, poses, gear=(), props=(), **k):
    """One drawing for every name between the bars."""
    drawing = Drawing(poses, gear, props, **k)
    FAULTS.extend(f"{names}: {text}" for text in dict.fromkeys(PROBLEMS))
    PROBLEMS.clear()
    for name in names.split(" | "):
        if name in ALL and ALL[name] is not drawing:
            FAULTS.append(f"{name} has two drawings")
        ALL[name] = drawing


def facts(what, names):
    """What an exercise of our own is, in short words: equipment, pattern, level, main muscles, other muscles or -, and then
    if needed how many seconds a set lasts or a category with + in front of it."""
    gear, pattern, level, main, other, *rest = what.split()
    seconds = next((int(r) for r in rest if r.isdigit()), None)
    category = next((r[1:].replace("_", " ") for r in rest if r[0] == "+"), CATEGORY.get(pattern, "strength"))
    muscles = lambda text: ",".join(MUSCLE[m] for m in text.split(",") if m != "-")
    for name in names.split(" | "):
        if name in OWN:
            FAULTS.append(f"{name} is there twice")
        # The name makes the id, and what people logged points to that. So a name here never changes: exercise_names.tsv can show another.
        key = re.sub(r"[^a-z0-9]+", "-", name.lower().replace("'", "")).strip("-")
        OWN[name] = key, name, category, LEVEL[level], "0" if pattern in ONE_JOINT else "1", EQUIPMENT[gear], PATTERN[pattern], muscles(main), muscles(other), seconds


def own(what, names, poses, gear=(), props=(), **k):
    """An exercise that we added ourselves, with its drawing."""
    move(names, poses, gear, props, **k)
    facts(what, names)


def like(what, names, other):
    """An exercise that looks the same as another one, because only the grip or the weight differs."""
    facts(what, names)
    for name in names.split(" | "):
        if name in ALL or other not in ALL:
            FAULTS.append(f"{name} cannot look like {other}")
        ALL[name] = ALL.get(other)


def tempo(names, pace, rest=None, once=None):
    """How fast moves go. [pace] is the seconds from one pose to the next, [rest] how long the ends are held, and [once]
    starts again from the first pose instead of going back the same way."""
    for name in names.split(" | "):
        if name not in ALL:
            FAULTS.append(f"{name} has a tempo and no drawing")
            continue
        drawing = ALL[name]
        drawing.pace = pace
        drawing.rest = drawing.rest if rest is None else rest
        drawing.once = drawing.once if once is None else once


def group(names, category):
    """Puts exercises of our own in another category, so that somebody can search for that word."""
    for name in names:
        OWN[name] = (*OWN[name][:2], category, *OWN[name][3:])


def held(names, seconds=30):
    """Exercises of our own that somebody holds, although their movement is usually counted in repetitions."""
    for name in names:
        if OWN[name][-1] is None:
            OWN[name] = (*OWN[name][:-1], seconds)
