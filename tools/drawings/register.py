"""All drawings by the English name of the exercise."""
from figure import PROBLEMS, Drawing

ALL = {}
FAULTS = []


def move(names, poses, gear=(), props=(), **k):
    """One drawing for every name between the bars."""
    drawing = Drawing(poses, gear, props, **k)
    FAULTS.extend(f"{names}: {text}" for text in dict.fromkeys(PROBLEMS))
    PROBLEMS.clear()
    for name in names.split(" | "):
        if name in ALL and ALL[name] is not drawing:
            FAULTS.append(f"{name} has two drawings")
        ALL[name] = drawing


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
