"""How somebody stands, sits, lies and hangs before a move begins, and the furniture that goes with it."""
import math

from figure import ANKLE as A, ARM, FORE, LOW, UP as UPPER, Front, Side, plus, reach, way
from gear import *

BACK = dict(arm=(-32, -146))
RACK = dict(grip=(.1, .02))
DOWN = dict(arm=(4, 6))


def up(**k):
    return Side(**{"leg": (3, 6), **k})


def low(torso=62, hip=(-.25, .5), **k):
    return Side(hip=hip, torso=torso, foot=(0, A), **k)


def sit(**k):
    return Side(**{"hip": (0, .53), "torso": 90, "foot": (.42, A), **k})


stool = pad((-.22, .42), (.2, .42))
backrest = many(line((-.17, .5), (-.17, 1.12), width=.08), stool)


def flat(**k):
    """On the back on a bench, with the head to the left."""
    return Side(**{"hip": (0, .56), "torso": 180, "foot": (.44, A), **k})


bench = pad((-.68, .42), (.08, .42))


def incline(torso=142, **k):
    return Side(**{"hip": (0, .5), "torso": torso, "foot": (.44, A), **k})


def slope(torso=142, hip=(0, .5), seat=True):
    """The back of a bench under somebody who leans on it."""
    a, b = plus(hip, plus(way(torso + 90, .145), way(torso, .06))), plus(hip, plus(way(torso + 90, .145), way(torso, .66)))
    parts = [line(a, b, width=.08), line((b[0] * .6 + a[0] * .4, b[1] * .6 + a[1] * .4), (b[0] * .6 + a[0] * .4, .02), width=.04)]
    if seat:
        parts.append(pad((-.02, hip[1] - .13), (.2, hip[1] - .1)))
    return many(*parts)


def decline(**k):
    return Side(**{"hip": (0, .66), "torso": 200, "foot": (.44, .42), "toes": 20, **k})


down_bench = many(line((.1, .55), (-.62, .29), width=.08), post(-.4, .34, .04), post(.06, .52, .04), line((.06, .3), (.5, .3), width=.04), dot(.5, .33, .05), dot(.34, .3, .001))


def ground(**k):
    """On the back on the ground, with the knees up."""
    return Side(**{"hip": (0, .11), "torso": 180, "foot": (.42, A), **k})


def bent(torso=32, **k):
    return Side(**{"hip": (-.2, .86), "torso": torso, "foot": (0, A), **k})


def plank(t, hands, ankle=(0, .175), bow=0, **k):
    """In one line from the feet to the shoulders, leaning on the hands."""
    hip = plus(ankle, way(t, .846))
    return Side(**{"hip": hip, "torso": t - bow, "foot": ankle, "toes": -70, "hand": hands, **k})


def front(**k):
    return Front(**k)


def front_sit(**k):
    return Front(**{"hip": (0, .53), "leg": ((.17, .5), (.18, A)), **k})


def front_flat(**k):
    """On a bench, seen from the feet."""
    return Front(**{"hip": (0, .53), "size": .3, "leg": ((.2, .5), (.24, A)), **k})


end_of_bench = many(line((-.1, .42), (.1, .42), width=.09), post(0, .4, .06))


def holds(hip, hand, out=1, lean=0):
    """Arms of a front pose with the hands on a place: elbows go down and outwards."""
    start = (.165, hip + LOW + UPPER - .035)
    a, b = reach(start, hand, ARM, FORE, 1 if out > 0 else -1)
    elbow = plus(start, way(a, ARM))
    return elbow, hand


HIGH = 2.12


def hang(x, hip, legs=(4, -8), **k):
    return Front(hip=(0, hip), arm=holds(hip, (x, HIGH), out=1), leg=(*legs, 1, .75), **k)


def high_bar(half=.62, y=HIGH):
    return many(line((-half, .02), (-half, y), width=.05), line((half, .02), (half, y), width=.05), line((-half, y), (half, y), width=.05, stage="behind"))


def side_bar(x=0, y=HIGH):
    """The bar to hang on, seen from its end, with the post behind it."""
    return many(post(x, y, .04), dot(x, y, .035, stage="front"))


# More places to start from, for the exercises that we added ourselves

def kneel(torso=88, **k):
    """On both knees, seen from the side."""
    return Side(**{"hip": (0, .48), "torso": torso, "foot": (-.42, .06), "toes": 186, **k})


def half_kneel(torso=88, **k):
    """One knee on the ground and the other foot in front."""
    return Side(**{"hip": (0, .5), "torso": torso, "foot": (.42, A), "foot2": (-.42, .06), "toes2": 186, **k})


def long_sit(torso=92, **k):
    """On the ground with straight legs."""
    return Side(**{"hip": (0, .11), "torso": torso, "foot": (.84, .08), "toes": 82, **k})


def split_stand(torso=86, hip=(0, .84), **k):
    return Side(**{"hip": hip, "torso": torso, "foot": (.28, A), "foot2": (-.3, A + .06), "toes2": -35, **k})


def front_kneel(**k):
    return Front(**{"hip": (0, .5), "leg": ((.12, .08), (.13, .07), 1, 1, (.02, -.02)), **k})


def front_half(**k):
    return Front(**{"hip": (0, .5), "leg": ((.16, .5), (.17, A)), "leg2": ((.13, .08), (.14, .07), 1, 1, (.02, -.02)), **k})


def front_floor(**k):
    """On the ground with the legs apart."""
    return Front(**{"hip": (0, .12), "leg": ((.28, .13), (.56, .11)), **k})


def front_squat(hip=.5, **k):
    return Front(**{"hip": (0, hip), "leg": ((.34, .47), (.27, A), 1, 1, (.09, -.04)), "size": .94, **k})


def all_fours(**k):
    return Side(**{"hip": (-.02, .49), "torso": 6, "hand": (.46, .045), "foot": (-.45, .06), "toes": 186, **k})


def back_down(**k):
    """Flat on the back on the ground."""
    return Side(**{"hip": (0, .11), "torso": 180, "leg": (2, 2, 0), **k})


def belly(**k):
    return Side(**{"hip": (0, .11), "torso": 1, "leg": (0, 0, 60), **k})


def bridge(hip=(.02, .4), torso=211, **k):
    """The hips up, with the shoulders on the ground."""
    return Side(**{"hip": hip, "torso": torso, "curl": 8, "head": 30, "foot": (.42, A), "arm": (-12, 2), **k})


def on_ball(**k):
    """On the back with a big ball under the shoulders."""
    return Side(**{"hip": (0, .52), "torso": 180, "foot": (.44, A), "head": -8, **k})


big_ball = dot(-.44, .21, .21)
