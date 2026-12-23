"""Squats, lunges, lifts from the ground, hips, lower legs, weightlifting and carrying that we added ourselves."""
from figure import ANKLE as A, Front, Side, mix, plus, way
from gear import *
from stances import *
from moves_legs import *  # after the general ones, because some names mean something else there
from register import own, tempo
from stances import bridge, front, kneel

HANG2 = dict(arm=(2, 2))
OVER = dict(arm=(174, 0))
HUG = dict(arm=(24, 96))
CHESTED = dict(arm=(8, 128))
UPRIGHT = dict(torso=76, hip=(-.2, .47))
SUIT = dict(torso=66, hip=(-.24, .55))
swung_up = (-.35, -.93)
backed = lambda f: f.at(-.1, .03)
hold_out = dict(arm=(88, 0))
at_side = lambda **k: dict(arm2=(8, 14), **k)


# Squats with a barbell
own("bb sq i qu,gl ha,lb", "Pause Squat", *back)
tempo("Pause Squat", .85, rest=1.2)
own("bb sq i qu,gl ha,lb", "Tempo Squat", *back)
tempo("Tempo Squat", 2.4, rest=.3)
own("bb sq i qu,gl ha,lb +powerlifting", "Low-Bar Squat", *squat(BACK, [plates(lambda f: f.at(-.12, -.04))], torso=50, hip=(-.32, .52)))
own("bb sq i qu gl,ha", "High-Bar Squat", *squat(BACK, [plates(lambda f: f.at(-.09, .06))], torso=70, hip=(-.21, .46)))
own("bb sq i qu,gl ha,ub", "Safety Bar Squat", *squat(dict(grip=(.2, .0)), [on_back()], torso=66, hip=(-.24, .49)))
own("bb sq i qu,gl ha,ub", "Safety Bar Box Squat", *squat(dict(grip=(.2, .0)), [on_back()], bench_low, **to_box))
own("bb sq a qu,gl ha,lb +powerlifting", "Anderson Squat | Pin Squat", *squat(BACK, [on_back()], [post(-.42, .98, .04), line((-.56, .97), (-.26, .97), width=.04)]))
own("bb sq i qu,gl ha", "One-and-a-Half Squat", [up(**BACK), low(**BACK), low(70, (-.16, .7), **BACK), low(**BACK), up(**BACK)], [on_back()], loop=True)
heels = [box(-.12, .06, .08)]
heeled = lambda torso=78, hip=(-.12, .5), **k: Side(hip=hip, torso=torso, foot=(.02, A + .07), toes=-22, **k)
heel_up = lambda **k: Side(foot=(.02, A + .07), toes=-22, leg=(3, 6), **k)
own("bb sq i qu gl", "Cyclist Squat | Heel-Elevated Barbell Squat", [heel_up(**BACK), heeled(**BACK)], [on_back()], heels)
own("bb sq i qu gl,ab", "Pause Front Squat", *squat(RACK, [on_chest()], **UPRIGHT))
tempo("Pause Front Squat", .85, rest=1.2)
own("bb sq i qu gl,ab", "Cross-Arm Front Squat", *squat(dict(arm=(82, 128)), [on_chest()], **UPRIGHT))
own("bb sq i qu gl,ab", "Front Box Squat", *squat(RACK, [on_chest()], bench_low, torso=70, hip=(-.33, .5)))
own("bb sq a qu gl,ab", "Pin Front Squat", *squat(RACK, [on_chest()], [post(.12, .98, .04), line((-.04, .97), (.3, .97), width=.04)], **UPRIGHT))
own("bb sq a qu,gl ab,ub", "Zercher Box Squat", *squat(dict(arm=(28, 105)), [plates(lambda f: plus(f.arms[0]["joints"][1], (.05, .05)))], bench_low, torso=66, hip=(-.33, .5)))
own("bb sq a qu,gl sh,ab", "Pause Overhead Squat | Snatch-Grip Overhead Squat", *squat(OVER, [barbell()], torso=74, hip=(-.2, .47)))
tempo("Pause Overhead Squat | Snatch-Grip Overhead Squat", .85, rest=1.1)
own("bb sq i gl,ad qu,ha", "Barbell Sumo Squat", [tall((40, 158, .75, .85)), wide(.5, (40, 158, .75, .85))], [long_bar(.75, .4)])
mine = many(shape("front", "line", .04, lambda f: [(1.2, .05), plus(hand()(f), (-.06, .06))]), shape("front", "ring", .15, lambda f: [plus(hand()(f), (.08, -.05))]))
own("bb sq b qu,gl ab,ha", "Landmine Squat", *squat(CHESTED, [mine], torso=70, hip=(-.28, .5)))
mine_back = many(shape("behind", "line", .04, lambda f: [(-1.2, .05), f.at(.02, .05)]), shape("behind", "ring", .15, lambda f: [f.at(.0, .1)]))
own("bb sq i qu gl", "Landmine Hack Squat", [Side(hip=(-.18, .88), torso=108, foot=(.12, A), grip=(.1, .02)), Side(hip=(-.18, .5), torso=100, foot=(.12, A), grip=(.1, .02))], [mine_back])
own("bb sq i gl,ad qu", "Landmine Sumo Squat", [tall((-26, -26)), wide(.5, (-26, -26))], [shape("front", "ring", .13, lambda f: [(0, f.arms[0][2][1] - .02)]), shape("front", "dot", .05, lambda f: [(0, f.arms[0][2][1] - .02)])])
own("ot sq b qu,gl ha,tp", "Trap Bar Squat", [low(60, (-.27, .5), hand=(.0, .36)), up(arm=(2, 2))], [plates(hand(), .2, "behind")])
own("ot sq b qu,gl ad", "Belt Squat", [Side(foot=(0, A + .22), leg=(3, 6), arm=(20, 80)), Side(hip=(-.2, .7), torso=78, foot=(0, A + .22), arm=(20, 80))], [shape("behind", "line", .03, lambda f: [f.hip, plus(f.hip, (.12, -.4))]), shape("behind", "ring", .13, lambda f: [plus(f.hip, (.12, -.44))])], [box(-.2, .2, .22, "front")])

# Squats with what is held in the hands
for gear, name, code in ((two(hammer), "Dumbbell", "db"), (two(kettlebell), "Kettlebell", "kb")):
    own(f"{code} sq b qu,gl ha", f"{name} Suitcase Squat", *squat(HANG2, [gear], **SUIT))
    own(f"{code} sq i qu,gl ab,sh", f"One-Arm {name} Front Squat", *squat(at_side(grip=(.1, .02)), [hammer() if code == "db" else kettlebell(0, (.75, -.65))], **UPRIGHT))
    own(f"{code} sq i qu,gl ab,sh", f"Double {name} Overhead Squat", *squat(OVER, [two(hammer) if code == "db" else two(kettlebell, to="arm")], torso=74, hip=(-.2, .47)))
own("db sq b qu,gl ab,ha", "Dumbbell Front Squat", *squat(RACK, [two(hammer)], **UPRIGHT))
own("db sq i qu,gl ab,sh", "One-Arm Dumbbell Overhead Squat", *squat(dict(arm=(174, 0), arm2=(60, 10)), [hammer()], torso=74, hip=(-.2, .47)))
own("db sq b qu,gl ab,ha", "Dumbbell Goblet Squat", *squat(GOBLET, [upright()], **UPRIGHT))
for name, gear, code in (("Dumbbell", upright(), "db"), ("Kettlebell", kettlebell(0), "kb")):
    own(f"{code} sq b qu,gl ab", f"{name} Goblet Box Squat", *squat(GOBLET, [gear], bench_low, torso=70, hip=(-.33, .5)))
    own(f"{code} sq b qu gl,ab", f"Heel-Elevated {name} Goblet Squat", [heel_up(**GOBLET), heeled(**GOBLET)], [gear], heels)
    own(f"{code} sq b qu,gl ab", f"{name} Goblet Pause Squat", *squat(GOBLET, [gear], **UPRIGHT))
    tempo(f"{name} Goblet Pause Squat", .85, rest=1.2)
ball_low = shape("front", "dot", .1, lambda f: [(0, f.arms[0][2][1] - .1)])
own("kb sq b gl,ad qu", "Kettlebell Sumo Squat", [tall((-22, -22)), wide(.5, (-22, -22))], [ball_low])
own("db sq b gl,ad qu", "Goblet Sumo Squat", [tall((-6, -170, .8, .7)), wide(.5, (-6, -170, .8, .7))], [shape("front", "dot", .09, lambda f: [(0, f.arms[0][2][1])])])
own("ot sq b qu,gl ab", "Plate Goblet Squat", *squat(GOBLET, [disc(.16)], **UPRIGHT))
own("ot sq b qu,gl sh,ab", "Plate Squat with Press-Out", [up(**CHESTED), low(**UPRIGHT, arm=(88, 0))], [disc(.15)])
own("ot sq i qu,gl sh,ab", "Plate Overhead Squat", *squat(OVER, [disc(.16)], torso=74, hip=(-.2, .47)))
own("ot sq b qu,gl ab", "Medicine Ball Squat", *squat(CHESTED, [med_ball()], **UPRIGHT))
own("ot sq b qu,gl ub,ab", "Sandbag Front Squat | Sandbag Zercher Squat", *squat(dict(arm=(28, 105)), [sandbag(lambda f: plus(f.arms[0]["joints"][1], (.1, .1)))], **UPRIGHT))
own("ot sq b qu,gl ub,ab +strongman", "Sandbag Bear Hug Squat", *squat(HUG, [sandbag(lambda f: f.at(.24, -.14))], **UPRIGHT))
own("ot sq i qu,gl ab +strongman", "Sandbag Shoulder Squat", *squat(dict(grip=(.06, .14)), [sandbag(lambda f: f.at(-.02, .16))], **UPRIGHT))
own("ot sq b qu,gl ha", "Sandbag Back Squat", *squat(BACK, [sandbag(lambda f: f.at(-.12, .08))]))
own("cb sq b qu,gl ab", "Cable Goblet Squat", *squat(GOBLET, [rope(.5, .08, tower=False)], [dot(.5, .07, .05)], **UPRIGHT))
own("cb sq b qu,gl ub", "Cable Squat", [up(torso=92, arm=(60, 4)), low(70, (-.32, .5), arm=(70, 2))], [rope(1.0, .35)])
own("bd sq b qu,gl sh,ab", "Band Overhead Squat", *squat(OVER, [roller(hand(), .045, layer=GEAR), shape("front", "line", .03, lambda f: [hand()(f), (.02, .03)])], torso=74, hip=(-.2, .47)))
own("bd sq b qu gl", "Spanish Squat", [up(torso=92, arm=(60, 20)), Side(hip=(-.32, .5), torso=88, foot=(.06, A), arm=(80, 10))], [shape("front", "line", .035, lambda f: [(.85, .5), plus(f.legs[0]["joints"][1], (-.09, -.06))])], [post(.87, 1.2)])
own("bd sq b qu,gl od", "Mini-Band Squat", [Front(hip=(0, .9), leg=((.16, .48), (.17, A)), arm=(16, -30, .9, .6)), Front(hip=(0, .52), leg=((.34, .47), (.2, A), 1, 1, (.09, -.04)), arm=(16, -30, .9, .6), size=.95)], [loop_band()])

# Squats with the own weight
own("bw sq b qu,gl ha", "Prisoner Squat", *squat(dict(grip=(-.02, .16))))
own("bw sq b qu,gl ha", "Squat Pulse", [low(62, (-.25, .62), **hold_out), low(60, **hold_out)])
tempo("Squat Pulse", .4, rest=.05)
own("bw sq b qu,gl ab 30", "Squat Hold", [low(60, **hold_out), low(60, (-.25, .51), **hold_out)])
own("bw sq b qu,gl ca", "Squat to Calf Raise", [low(60, **hold_out), Side(hip=(.02, 1.01), foot=(.02, A + .09), toes=-34, arm=(150, 4))])
own("bw sq b qu,gl ha", "Sumo Squat", [tall((20, -30, .9, .6)), wide(.5, (20, -30, .9, .6))])
own("bw sq b qu,gl ad 30", "Sumo Squat Hold", [wide(.5, (20, -30, .9, .6)), wide(.51, (20, -30, .9, .6))])
side_ = lambda s, hip=.44, arm=(12, 168, .5, .6), **k: Front(hip=(s * .26, hip), leg=((.14, .4), (.12, A), 1, 1, (.09, -.04)) if s > 0 else ((.4, .24), (.86, A), 1, 1, (.08, -.02)), leg2=((.14, .4), (.12, A), 1, 1, (.09, -.04)) if s < 0 else ((.4, .24), (.86, A), 1, 1, (.08, -.02)), arm=arm, size=.94, **k)
middle_ = lambda arm=(12, 168, .5, .6), **k: Front(hip=(0, .76), leg=((.3, .42), (.6, A), 1, 1, (.09, -.04)), arm=arm, **k)
own("bw sq i qu,ad gl,ha", "Cossack Squat", [side_(1), middle_(), side_(-1), middle_()], loop=True)
own("kb sq i qu,ad gl,ab", "Kettlebell Goblet Cossack Squat", [side_(1), middle_(), side_(-1), middle_()], [shape("front", "dot", .1, lambda f: [(f.arms[0][2][0] / 2 + f.arms[1][2][0] / 2, f.arms[0][2][1] - .08)])], loop=True)
one = dict(leg2=(35, 5), arm=(60, 10))
own("bw sq a qu,gl ha,ab", "Pistol Squat", [up(**one), low(62, (-.2, .37), leg2=(125, 5), arm=(88, 0))])
own("ot sq i qu,gl ha", "Assisted Pistol Squat", [up(leg2=(35, 5), arm=(70, 40)), low(74, (-.24, .37), leg2=(120, 5), arm=(100, 0))], [shape("front", "line", .03, lambda f: [(.75, 1.9), hand()(f)]), roller(hand(), .04, layer=GEAR)], [line((.5, 1.9), (1.0, 1.9))])
own("db sq a qu,gl ab", "Dumbbell Pistol Squat", [up(leg2=(35, 5), **GOBLET), low(62, (-.2, .37), leg2=(125, 5), **GOBLET)], [upright()])
own("bw sq i qu,gl ha", "Box Pistol Squat", [up(**one), low(62, (-.33, .5), leg2=(112, 5), arm=(88, 0))], [], bench_low)
own("bw sq a qu,gl ha", "Shrimp Squat", [Side(hip=(0, .925), foot=(0, A), leg2=(-6, 128), arm=(40, 10), arm2=(-34, 6)), Side(hip=(-.16, .5), torso=46, foot=(0, A + .03), foot2=(-.62, .22), toes2=200, arm=(70, 0), arm2=(-40, 0))])
own("bw sq i qu,gl ha", "Skater Squat", [Side(hip=(0, .925), foot=(0, A), leg2=(4, 60), arm=(40, 10)), Side(hip=(-.18, .52), torso=52, foot=(0, A), foot2=(-.62, .3), toes2=200, arm=(76, 0))])
own("bw sq i qu ab", "Sissy Squat", [up(arm=(20, 10)), Side(hip=(.08, .52), torso=118, foot=(-.1, A + .09), toes=-38, arm=(70, 0))])
own("bw sq i qu ab,gl", "Reverse Nordic Curl", [kneel(90, arm=(70, 4)), Side(hip=(-.12, .46), torso=128, foot=(-.42, .06), toes=186, arm=(70, 4))])
own("ot sq a qu ab,gl", "Weighted Reverse Nordic Curl", [kneel(90, **CHESTED), Side(hip=(-.12, .46), torso=128, foot=(-.42, .06), toes=186, **CHESTED)], [disc(.15)])
own("bw sq i qu,gl ca", "Hindu Squat", [up(arm=(88, 0)), Side(hip=(-.12, .36), torso=62, foot=(0, A + .08), toes=-32, arm=(-6, 4)), up(arm=(20, 10))], loop=True)
own("bw sq b qu,gl ab", "Wall Ball Squat", [Side(hip=(-.02, .9), torso=90, foot=(.16, A), arm=(40, 4)), Side(hip=(-.06, .5), torso=90, foot=(.2, A), arm=(88, 0))], [], [wall(-.48), dot(-.3, .92, .17)])
own("ot sq b qu,gl ub", "Suspended Squat", [Side(hip=(-.06, .925), torso=94, foot=(0, A), arm=(76, 30)), low(76, (-.36, .48), arm=(98, 0))], [shape("front", "line", .03, lambda f: [(.75, 1.95), hand()(f)]), roller(hand(), .04, layer=GEAR)], [line((.5, 1.95), (1.0, 1.95))])
own("ot sq i qu,gl ub", "Suspended Single-Leg Squat", [Side(hip=(-.06, .925), torso=94, foot=(0, A), leg2=(35, 5), arm=(76, 30)), low(76, (-.34, .4), leg2=(108, 4), arm=(98, 0))], [shape("front", "line", .03, lambda f: [(.75, 1.95), hand()(f)]), roller(hand(), .04, layer=GEAR)], [line((.5, 1.95), (1.0, 1.95))])
own("bw sq b qu,gl ha", "Sit-to-Stand", [Side(hip=(-.36, .5), torso=84, foot=(0, A), arm=(30, 60)), up(arm=(20, 10))], [], [pad((-.62, .39), (-.2, .39))])
own("bw sq i qu,gl ca 30", "Duck Walk", [Side(hip=(-.1, .4), torso=76, foot=(.12, A), foot2=(-.24, A + .08), toes2=-40, arm=(60, 90)), Side(hip=(-.1, .4), torso=76, foot2=(.12, A), foot=(-.24, A + .08), toes=-40, toes2=0, arm=(60, 90))])
own("bw sq i qu gl,ca 30", "Wall Sit with One Leg", [Side(hip=(-.2, .52), torso=90, foot=(.24, A), leg2=(92, 6), arm=(20, 40)), Side(hip=(-.2, .52), torso=90, foot=(.24, A), leg2=(94, 6), arm=(20, 40))], [], [wall(-.36)])
own("db sq i qu,gl ab 30", "Dumbbell Wall Sit", [Side(hip=(-.2, .52), torso=90, foot=(.24, A), arm=(4, 2)), Side(hip=(-.2, .52), torso=90, foot=(.24, A), arm=(5, 2))], [two(hammer)], [wall(-.36)])

# Squats in a machine
own("mc sq b qu gl,ab", "Smith Machine Front Squat", *squat(RACK, [on_chest()], [post(.12, 2.0, .035)], torso=80, hip=(-.17, .5)))
own("mc sq b qu,gl ha", "Smith Machine Box Squat", *squat(BACK, [on_back()], [*bench_low, post(-.06, 2.0, .035)], torso=72, hip=(-.33, .5)))
own("mc sq b gl,ad qu", "Smith Machine Sumo Squat", [tall((40, 158, .75, .85)), wide(.5, (40, 158, .75, .85))], [long_bar(.62, .3)], [line((-.7, .02), (-.7, 1.95), width=.05), line((.7, .02), (.7, 1.95), width=.05)])
own("mc sq b qu gl", "Smith Machine Hack Squat", [Side(hip=(-.12, .86), torso=100, foot=(.14, A), **BACK), Side(hip=(-.12, .5), torso=96, foot=(.14, A), **BACK)], [on_back()], [post(-.27, 2.0, .035)])
reversed_ = [Side(hip=(-.06, .9), torso=74, foot=(.02, A + .1), toes=16, grip=(.1, .02)), Side(hip=(-.3, .56), torso=60, foot=(.02, A + .1), toes=16, grip=(.1, .02))]
own("mc sq i qu,gl ha", "Reverse Hack Squat", reversed_, [shape("behind", "line", .08, lambda f: [f.at(.16, .1), f.at(.16, -.3)], layer=PROP)], [line((-.14, .06), (.24, .16), width=.06), line((.1, .1), (.62, 1.6), width=.045)])
own("mc sq i qu gl", "Single-Leg Hack Squat", [Side(hip=(-.18, .98), torso=112, foot=(.12, .2), toes=-25, leg2=(30, 60), grip=(.1, .02)), Side(hip=plus((-.18, .98), way(292, .4)), torso=112, foot=(.12, .2), toes=-25, leg2=(96, 60), grip=(.1, .02))], [back_pad], [line((-.02, .1), (.36, .03), width=.06), line((-.24, .1), (-.72, 1.55), width=.045)])
own("mc sq i qu gl", "Pendulum Squat", [Side(hip=(-.1, .92), torso=100, foot=(.14, .18), toes=-15, grip=(.1, .02)), Side(hip=(-.02, .52), torso=112, foot=(.14, .18), toes=-15, grip=(.1, .02))], [shape("behind", "line", .07, lambda f: rests(f, .14, -.08), layer=PROP), lever((-1.0, 1.35), lambda f: f.at(-.15, .1))], [line((-.02, .1), (.36, .06), width=.06), post(-1.0, 1.35, .07)])
own("mc sq b qu,gl ha", "V-Squat Machine", [Side(hip=(-.06, .92), torso=92, foot=(.06, .18), toes=-8, grip=(.1, .02)), Side(hip=(-.24, .56), torso=78, foot=(.06, .18), toes=-8, grip=(.1, .02))], [shape("behind", "line", .07, lambda f: rests(f, .14, -.02), layer=PROP), lever((.9, 1.3), lambda f: f.at(.0, .12))], [line((-.1, .1), (.28, .08), width=.06), post(.9, 1.3, .07)])
own("mc sq b qu,gl ad", "Belt Squat Machine", [Side(foot=(0, A + .1), leg=(3, 6), arm=(40, 60)), Side(hip=(-.24, .6), torso=76, foot=(0, A + .1), arm=(66, 20))], [shape("behind", "line", .03, lambda f: [f.hip, (.0, .1)])], [box(-.3, .4, .1, "behind"), line((.5, .1), (.5, 1.2), width=.05)])
own("mc sq b qu,gl ha", "Horizontal Leg Press | Seated Leg Press", [Side(hip=(-.1, .5), torso=112, foot=(.44, .56), toes=88, arm=(4, 20), straight=True), Side(hip=(-.1, .5), torso=112, foot=(.72, .58), toes=88, arm=(4, 20))], [shape("front", "line", .07, lambda f: [plus(f.legs[0]["joints"][2], (.09, -.2)), plus(f.legs[0]["joints"][2], (.09, .24))], layer=PROP)], [line((-.3, .38), (.1, .38), width=.09), line((-.28, .46), (-.52, 1.12), width=.08), post(-.1, .36, .06), line((-.2, .06), (1.0, .06), width=.05)])
own("mc sq i qu,gl ha", "Vertical Leg Press", press(88, .46, .82, (0, .13), 180), [at_foot()], [post(-.2, 1.5, .035), post(.24, 1.5, .035)])
own("mc sq b qu,gl ha", "Single-Leg Leg Press", [Side(hip=(0, .34), torso=152, foot=plus((0, .34), way(42, r)), toes=132, foot2=(.3, A), toes2=0, arm=(20, 20), straight=True) for r in (.46, .82)], [at_foot()], [*seat, rail(42, .12, .14)])
own("mc sq b gl,ha qu", "High-Foot Leg Press", press(54, .48, .82), [at_foot()], [*seat, rail(54, .06, .16)])
own("mc sq b gl,ad qu", "Wide-Stance Leg Press", press(42, .42, .8), [at_foot()], [*seat, rail(42, .12, .14)])

# Lunges and step-ups, each with what is usually held in it


def lunges(arms):
    return {
        "Split Squat": ([split(.8, **arms), split(.5, **arms)], [], False),
        "Lunge": ([up(**arms), Side(hip=(.12, .5), torso=86, foot=(.5, A), foot2=(-.36, A + .1), toes2=-52, **arms)], [], False),
        "Reverse Lunge": ([up(**arms), Side(hip=(-.3, .5), torso=80, foot=(.06, A), foot2=(-.78, A + .1), toes2=-52, **arms)], [], False),
        "Walking Lunge": (walking(arms)[0], [], True),
        "Bulgarian Split Squat": ([rear_up(.86, **arms), rear_up(.52, **arms)], bench_back, False),
        "Step-Up": (step(arms), stool, False),
        "Deficit Reverse Lunge": ([Side(foot=(0, A + .15), leg=(3, 6), **arms), Side(hip=(-.3, .58), torso=80, foot=(.06, A + .15), foot2=(-.78, A + .1), toes2=-52, **arms)], [box(-.16, .32, .15)], False),
        "Front-Foot-Elevated Split Squat": ([Side(hip=(.0, .86), torso=88, foot=(.42, A + .15), foot2=(-.42, A + .09), toes2=-48, **arms), Side(hip=(.02, .54), torso=88, foot=(.42, A + .15), foot2=(-.42, A + .09), toes2=-48, **arms)], [box(.24, .68, .15)], False),
        "Lunge with Knee Drive": ([Side(hip=(-.3, .5), torso=80, foot=(.06, A), foot2=(-.78, A + .1), toes2=-52, **arms), Side(hip=(.06, .925), torso=88, foot=(.06, A), leg2=(94, 96), **arms)], [], False),
        "B-Stance Squat": ([Side(hip=(0, .9), torso=88, foot=(.06, A), foot2=(-.22, A + .07), toes2=-38, **arms), Side(hip=(-.2, .52), torso=70, foot=(.06, A), foot2=(-.26, A + .08), toes2=-42, **arms)], [], False),
    }


MUSCLES = {"Split Squat": "qu,gl ha,ad", "Lunge": "qu,gl ha,ad", "Reverse Lunge": "gl,qu ha,ad", "Walking Lunge": "qu,gl ha,ca", "Bulgarian Split Squat": "qu,gl ha,ad", "Step-Up": "qu,gl ha,ca",
           "Deficit Reverse Lunge": "gl,qu ha,ad", "Front-Foot-Elevated Split Squat": "qu,gl ad,ha", "Lunge with Knee Drive": "gl,qu ha,ab", "B-Stance Squat": "qu,gl ha"}
HELD = [
    ("Bodyweight", "bw", "b", dict(arm=(20, 70)), []), ("Barbell", "bb", "i", BACK, [on_back()]), ("Dumbbell", "db", "b", HANG2, [two(hammer)]), ("Kettlebell", "kb", "b", HANG2, [two(kettlebell)]),
    ("Goblet", "db", "b", GOBLET, [upright()]), ("Front-Rack Barbell", "bb", "i", RACK, [on_chest()]), ("Kettlebell Front-Rack", "kb", "i", dict(grip=(.08, -.06)), [two(kettlebell)]),
    ("Sandbag", "ot", "i", dict(arm=(28, 105)), [sandbag(lambda f: plus(f.arms[0]["joints"][1], (.1, .1)))]), ("Overhead Barbell", "bb", "a", OVER, [barbell()]), ("Overhead Dumbbell", "db", "i", OVER, [two(hammer)]),
    ("Overhead Plate", "ot", "i", OVER, [disc(.16)]), ("Zercher", "bb", "a", dict(arm=(28, 105)), [plates(lambda f: plus(f.arms[0]["joints"][1], (.05, .05)))]), ("Smith Machine", "mc", "b", BACK, [on_back()]),
    ("Safety Bar", "bb", "i", dict(grip=(.2, .0)), [on_back()]), ("Suitcase", "kb", "i", dict(arm=(2, 2), arm2=(14, 20)), [kettlebell(0)]), ("Landmine", "bb", "i", CHESTED, [mine]), ("Medicine Ball", "ot", "b", CHESTED, [med_ball()]),
    ("Band", "bd", "b", RACK, [roller(hand(), .04, layer=GEAR), shape("front", "line", .03, lambda f: [hand()(f), plus(f.legs[0]["joints"][2], (.0, -.05))])]),
]
MADE = {  # what fits with what, and is not there yet under another name
    "Split Squat": "Bodyweight Barbell Kettlebell Goblet Front-Rack_Barbell Kettlebell_Front-Rack Sandbag Zercher Safety_Bar Suitcase Landmine Band Overhead_Barbell",
    "Lunge": "Bodyweight Kettlebell Goblet Front-Rack_Barbell Kettlebell_Front-Rack Sandbag Overhead_Barbell Overhead_Dumbbell Overhead_Plate Zercher Smith_Machine Suitcase Medicine_Ball Band",
    "Reverse Lunge": "Barbell Kettlebell Goblet Front-Rack_Barbell Kettlebell_Front-Rack Sandbag Overhead_Barbell Overhead_Plate Zercher Smith_Machine Safety_Bar Suitcase Landmine Medicine_Ball Band",
    "Walking Lunge": "Dumbbell Kettlebell Goblet Front-Rack_Barbell Kettlebell_Front-Rack Sandbag Overhead_Barbell Overhead_Dumbbell Overhead_Plate Zercher Safety_Bar Suitcase Medicine_Ball",
    "Bulgarian Split Squat": "Kettlebell Goblet Front-Rack_Barbell Kettlebell_Front-Rack Sandbag Zercher Smith_Machine Safety_Bar Suitcase Landmine",
    "Step-Up": "Bodyweight Kettlebell Goblet Front-Rack_Barbell Kettlebell_Front-Rack Sandbag Overhead_Dumbbell Zercher Smith_Machine Suitcase",
    "Deficit Reverse Lunge": "Bodyweight Barbell Dumbbell Goblet Front-Rack_Barbell Smith_Machine", "Front-Foot-Elevated Split Squat": "Bodyweight Barbell Dumbbell Goblet Smith_Machine",
    "Lunge with Knee Drive": "Bodyweight Dumbbell Kettlebell", "B-Stance Squat": "Bodyweight Barbell Dumbbell Goblet",
}
for kind, fits in MADE.items():
    for name in fits.split():
        name, code, level, arms, gear = next(h for h in HELD if h[0] == name.replace("_", " "))
        poses, props, loop = lunges(arms)[kind]
        own(f"{code} lu {level} {MUSCLES[kind]}", f"{name} {kind}", poses, gear, [*props, post(-.1, 2.0, .035)] if name == "Smith Machine" else props, loop=loop)
        if loop:
            tempo(f"{name} {kind}", .62)
own("cb lu i gl,qu ha", "Cable Reverse Lunge", lunges(dict(arm=(60, 10)))["Reverse Lunge"][0], [rope(1.15, .5)])
own("cb lu i qu,gl ha", "Cable Split Squat", lunges(HANG2)["Split Squat"][0], [rope(.62, .06, tower=False)], [dot(.62, .06, .05)])
own("bw lu i qu,gl ha 30", "Split Squat Hold", [split(.5, arm=(20, 70)), split(.51, arm=(20, 70))])
own("bw lu b qu,gl ha", "Split Squat Pulse", [split(.6, arm=(20, 70)), split(.5, arm=(20, 70))])
tempo("Split Squat Pulse", .4, rest=.05)
own("bw lu i qu,gl ab", "Lunge with Twist", [up(arm=(60, 60)), Side(hip=(.12, .5), torso=86, foot=(.5, A), foot2=(-.36, A + .1), toes2=-52, arm=(88, 2), arm2=(40, 100))])
own("ot lu i qu,gl ab", "Medicine Ball Lunge with Twist", [up(**CHESTED), Side(hip=(.12, .5), torso=84, foot=(.5, A), foot2=(-.36, A + .1), toes2=-52, arm=(70, 10))], [med_ball()])
own("bw lu b qu,gl ha", "Forward-to-Reverse Lunge", [Side(hip=(.12, .5), torso=86, foot=(.5, A), foot2=(-.36, A + .1), toes2=-52, arm=(20, 70)), Side(hip=(-.02, .925), torso=88, foot2=(-.02, A), leg=(50, 80), arm=(20, 70)), Side(hip=(-.3, .5), torso=80, foot2=(.06, A), foot=(-.78, A + .1), toes=-52, toes2=0, arm=(20, 70))])
own("ot lu i gl,qu ha", "Sliding Reverse Lunge", lunges(dict(arm=(40, 60)))["Reverse Lunge"][0], [shape("front", "line", .05, lambda f: [plus(f.legs[1]["joints"][2], (-.02, -.13)), plus(f.legs[1]["joints"][2], (.16, -.13))], layer=PROP)])

# To the side, from the front
SIDE = [("Bodyweight", "bw", "b", (12, 168, .5, .6), []), ("Dumbbell", "db", "b", (3, 2), [bell(0), bell(1)]), ("Goblet", "db", "b", (-6, -170, .8, .7), [shape("front", "dot", .09, lambda f: [mix(f.arms[0][2], f.arms[1][2], .5)])]),
        ("Kettlebell", "kb", "b", (-20, -20), [shape("front", "dot", .1, lambda f: [plus(mix(f.arms[0][2], f.arms[1][2], .5), (0, -.1))])]), ("Barbell", "bb", "i", (40, 158, .75, .85), [long_bar(.75, .34)])]
aside = lambda arm: Front(hip=(-.16, .54), leg=((.3, .33), (.7, A), 1, 1, (.08, -.04)), leg2=((.22, .42), (.18, A), 1, 1, (.09, -.04)), arm=arm, size=.96)
crossed = lambda arm: Front(hip=(0, .56), leg=((.18, .42), (.12, A)), leg2=((-.08, .34), (-.4, A + .06)), arm=arm, size=.96)
one_box = [box(-.52, -.06, .36)]
side_step = lambda arm: [Front(hip=(-.02, .84), leg=((.06, .5), (.12, A)), leg2=((.26, .72), (.24, .36 + A)), arm=arm), Front(hip=(-.24, 1.28), leg=((.12, .84), (.14, .5)), leg2=((.05, .82), (.05, .36 + A)), arm=arm)]
over_step = lambda arm: [Front(hip=(-.02, .84), leg=((-.24, .7), (-.26, .36 + A)), leg2=((-.02, .5), (-.06, A)), arm=arm), Front(hip=(-.26, 1.28), leg=((-.02, .82), (-.02, .36 + A)), leg2=((.1, .86), (.12, .5)), arm=arm)]
for name, code, level, arm, gear in SIDE:
    if name != "Barbell":
        own(f"{code} lu {level} qu,ad gl,ha", f"{name} Lateral Lunge", [front(arm=arm), aside(arm)], gear)
    own(f"{code} lu {level} gl,qu od,ad", f"{name} Curtsy Lunge", [front(arm=arm), crossed(arm)], gear)
    own(f"{code} lu {level} qu,gl od", f"{name} Lateral Step-Up", side_step(arm), gear, one_box)
    if name != "Kettlebell":
        own(f"{code} lu {level} gl,qu od", f"{name} Crossover Step-Up", over_step(arm), gear, one_box)
own("ot lu b ad,qu gl", "Sliding Lateral Lunge", [front(arm=(12, 168, .5, .6)), aside((12, 168, .5, .6))], [shape("front", "line", .05, lambda f: [plus(f.legs[0][2], (-.08, -.07)), plus(f.legs[0][2], (.14, -.07))], layer=PROP)])
own("bw lu b qu ca,gl", "Step-Down", [Side(foot=(0, A + .3), leg=(3, 6), leg2=(16, 10), arm=(60, 10)), Side(hip=(-.18, .86), torso=66, foot=(0, A + .3), foot2=(.24, A + .06), toes2=10, arm=(80, 0))], [], [box(-.3, .16, .3)])
own("bw lu b qu ca,gl", "Poliquin Step-Up", [Side(hip=(-.02, .92), foot=(.0, A + .14), toes=-24, foot2=(.14, A), arm=(20, 10)), Side(hip=(0, 1.06), foot=(.0, A + .14), toes=-24, leg2=(12, 14), arm=(20, 10))], [], [box(-.18, .14, .12)])

# From the ground
own("bb hi i lb,gl ha,tp +powerlifting", "Paused Deadlift", [Side(**START), Side(hip=(-.3, .66), torso=34, foot=(0, A), hand=(.08, .4)), up(**HANG)], [barbell(.2)])
tempo("Paused Deadlift", .9, rest=.8)
own("bb hi a lb,ub gl,ha", "Snatch-Grip Deadlift", [Side(hip=(-.34, .52), torso=24, foot=(0, A), hand=(.06, .225), flare=.8), up(arm=(6, 2), flare=.8)], [barbell(.2)])
own("bb hi i lb,gl ha,tp +powerlifting", "Block Pull", from_blocks, [barbell(.2)], [box(.0, .3, .28)])
own("bb hi a lb,gl ha +powerlifting", "Halting Deadlift", [Side(**START), Side(hip=(-.27, .74), torso=36, foot=(0, A), hand=(.09, .5))], [barbell(.2)])
own("bb hi i ha,gl lb +powerlifting", "Dimel Deadlift", [up(**HANG), Side(hip=(-.22, .84), torso=30, foot=(0, A), hand=(.12, .55))], [barbell(.18)])
tempo("Dimel Deadlift", .45, rest=.05)
own("bb hi a gl,ad qu,lb +powerlifting", "Deficit Sumo Deadlift", [wide(.56, (-12, -4), size=.66), tall((-12, -6))], [long_bar(.72, .42)], [box(-.52, -.2, .06), box(.2, .52, .06)])
own("bb hi a lb,qu gl,ub", "Zercher Deadlift", [low(38, (-.3, .5), arm=(50, 105)), up(arm=(28, 105))], [plates(lambda f: plus(f.arms[0]["joints"][1], (.05, .05)), .19)])
own("bb hi i lb,ha ub", "Jefferson Curl", [up(arm=(8, 2)), Side(hip=(-.08, .9), torso=4, curl=46, foot=(0, A), arm=(86, 0)), Side(hip=(-.1, .9), torso=-30, curl=40, foot=(0, A), arm=(100, 0))], [barbell(.13)], [box(-.3, .2, .02)])
own("bb hi i ha,gl lb", "Snatch-Grip Romanian Deadlift", [up(arm=(6, 2), flare=.8), Side(**HINGED, hand=(.13, .5), flare=.8)], [barbell(.17)])
own("bb hi i ha,gl lb", "Paused Romanian Deadlift", hinge, [barbell(.17)])
tempo("Paused Romanian Deadlift", 1.0, rest=1.0)
own("ot hi b ha,gl lb", "Trap Bar Romanian Deadlift", [up(arm=(2, 2)), Side(**HINGED, hand=(.05, .44))], [plates(hand(), .19, "behind")])
own("cb hi b ha,gl lb", "Cable Romanian Deadlift", [up(torso=92, arm=(24, 2)), Side(**HINGED, arm=(110, 0))], [rope(1.0, .15)])
own("bd hi b ha,gl lb", "Band Romanian Deadlift", hinge, [band(.02, .03), roller(hand(), .04, layer=GEAR)])
own("kb hi b ha,gl lb", "Kettlebell Romanian Deadlift", hinge, [two(kettlebell)])
own("ot hi b ha,gl lb", "Sandbag Romanian Deadlift", hinge, [sandbag()])
own("bb hi b ha,gl lb", "Landmine Romanian Deadlift", [up(arm=(14, 6)), Side(**HINGED, hand=(.2, .5))], [many(shape("front", "line", .04, lambda f: [(1.25, .05), hand()(f)]), shape("front", "ring", .15, lambda f: [plus(hand()(f), (.08, -.03))]))])
own("bb hi b gl,ha qu,lb", "Landmine Deadlift", [low(40, (-.32, .54), hand=(.1, .34)), up(arm=(12, 4))], [many(shape("front", "line", .04, lambda f: [(1.25, .05), hand()(f)]), shape("front", "ring", .15, lambda f: [plus(hand()(f), (.08, -.03))]))])
db_low = Side(hip=(-.33, .56), torso=36, foot=(0, A), hand=(.04, .24))
own("db hi b gl,ha qu,lb", "Dumbbell Deadlift", [db_low, up(arm=(4, 2))], [two(dumbbell)])
own("ot hi b gl,ha lb,ub", "Sandbag Deadlift", [Side(hip=(-.33, .54), torso=32, foot=(0, A), hand=(.1, .2)), up(arm=(6, 6))], [sandbag()])
own("ot hi b gl,ha lb", "Plate Deadlift", [Side(hip=(-.33, .55), torso=36, foot=(0, A), hand=(.05, .3)), up(arm=(4, 2))], [disc(.16)])
own("db hi b gl,ad ha,qu", "Dumbbell Sumo Deadlift", [wide(.5, (-14, -14), size=.76), tall((-22, -22))], [upright()])
own("kb hi b gl,ad ha,qu", "Kettlebell Sumo Deadlift", [wide(.5, (-14, -14), size=.8), tall((-22, -22))], [ball_low])
for name, gear, code in (("Dumbbell", hammer(), "db"), ("Kettlebell", kettlebell(0), "kb")):
    own(f"{code} hi b gl,ab ha,fo", f"{name} Suitcase Deadlift", [low(52, (-.3, .53), arm=(30, 0), arm2=(40, 40)), up(arm=(2, 2), arm2=(10, 20))], [gear])
on_one = lambda **k: Side(hip=(-.03, .9), torso=4, foot=(0, A), leg2=(-8, 5, 0), **k)
SINGLE = [("Bodyweight", "bw", "b", dict(arm=(40, 20)), dict(arm=(90, 0)), []), ("Barbell", "bb", "a", HANG, dict(arm=(82, 0)), [barbell(.17)]), ("Dumbbell", "db", "i", dict(arm=(4, 2)), dict(arm=(84, 0)), [two(dumbbell)]),
          ("One-Arm Dumbbell", "db", "i", dict(arm=(4, 2), arm2=(20, 20)), dict(arm=(84, 0), arm2=(30, 10)), [hammer()]), ("Double Kettlebell", "kb", "i", dict(arm=(4, 2)), dict(arm=(84, 0)), [two(kettlebell)]),
          ("Band", "bd", "b", dict(arm=(4, 2)), dict(arm=(84, 0)), [band(.02, .03), roller(hand(), .04, layer=GEAR)]), ("Cable", "cb", "i", dict(arm=(30, 2)), dict(arm=(112, 0)), [rope(1.0, .15)]),
          ("Landmine", "bb", "i", dict(arm=(14, 6)), dict(arm=(90, 0)), [many(shape("front", "line", .04, lambda f: [(1.45, .05), hand()(f)]), shape("front", "ring", .15, lambda f: [plus(hand()(f), (.08, -.03))]))])]
for name, code, level, a, b, gear in SINGLE:
    own(f"{code} hi {level} ha,gl lb,ab", f"{name} Single-Leg Romanian Deadlift", [up(**a), on_one(**b)], gear)
kicked = [Side(hip=(0, .9), torso=88, foot=(.04, A), foot2=(-.22, A + .07), toes2=-38, arm=(4, 2)), Side(hip=(-.24, .84), torso=12, foot=(.04, A), foot2=(-.3, A + .08), toes2=-42, hand=(.13, .43))]
for name, code, gear in (("Barbell", "bb", [barbell(.17)]), ("Dumbbell", "db", [two(dumbbell)]), ("Kettlebell", "kb", [two(kettlebell)])):
    own(f"{code} hi i ha,gl lb", f"{name} B-Stance Romanian Deadlift", kicked, gear)

# Bending forward and swings
own("bb hi i lb,ha gl", "Safety Bar Good Morning", [up(grip=(.2, .0)), Side(**{**HINGED, "torso": 18}, grip=(.2, .0))], [on_back()])
own("bb hi a lb,ha gl,ub", "Zercher Good Morning", [up(arm=(28, 105)), Side(**{**HINGED, "torso": 24}, arm=(60, 105))], [plates(lambda f: plus(f.arms[0]["joints"][1], (.05, .05)))])
own("db hi b lb,ha gl", "Dumbbell Good Morning", [up(**CHESTED), Side(**{**HINGED, "torso": 18}, **CHESTED)], [upright(down=.1)])
own("kb hi b lb,ha gl", "Kettlebell Good Morning", [up(grip=(-.12, .06)), Side(**{**HINGED, "torso": 18}, grip=(-.12, .06))], [on_spot(lambda f: f.at(-.2, -.06), kettlebell)])
own("ot hi b lb,ha gl", "Plate Good Morning", [up(**CHESTED), Side(**{**HINGED, "torso": 18}, **CHESTED)], [disc(.15)])
own("bb hi a ha,gl lb", "Single-Leg Good Morning", [up(**BACK), Side(hip=(-.05, .9), torso=16, foot=(0, A), leg2=(-6, 5, 0), **BACK)], [on_back()])
own("bb hi a ha,gl lb", "B-Stance Good Morning", [Side(hip=(0, .9), torso=88, foot=(.04, A), foot2=(-.22, A + .07), toes2=-38, **BACK), Side(hip=(-.24, .84), torso=20, foot=(.04, A), foot2=(-.3, A + .08), toes2=-42, **BACK)], [on_back()])
swing_top = up(arm=(88, 0))
sw = [kettlebell(0, "arm")]
own("kb hi b gl,ha lb,ab", "Two-Hand Kettlebell Swing", [both_knees, swing_top], sw)
own("kb hi i gl,ha sh,ab", "American Kettlebell Swing", [both_knees, up(arm=(170, 0))], sw)
own("kb hi i gl,ha lb,ab", "Alternating Kettlebell Swing", [between_knees, up(arm=(88, 0), arm2=(80, 0)), Side(hip=(-.25, .78), torso=34, foot=(0, A), hand2=(-.12, .55), arm=(30, 10)), up(arm=(80, 0), arm2=(88, 0))], sw, loop=True)
own("kb hi a gl,ha lb,ab", "Double Kettlebell Swing", [both_knees, swing_top], [two(kettlebell, to="arm")])
own("kb hi i gl,ha lb,ab", "Dead-Stop Kettlebell Swing", [Side(hip=(-.32, .6), torso=20, foot=(0, A), hand=(.34, .26)), both_knees, swing_top], sw)
own("kb hi i gl,ha ab", "Staggered-Stance Kettlebell Swing", [Side(hip=(-.25, .78), torso=34, foot=(.04, A), foot2=(-.2, A + .05), toes2=-25, hand=(-.12, .55)), Side(hip=(0, .92), foot=(.04, A), foot2=(-.18, A + .05), toes2=-25, arm=(88, 0))], sw)
own("db hi b gl,ha lb,ab", "Dumbbell Swing", [both_knees, swing_top], [along(0, .11)])
tempo("Two-Hand Kettlebell Swing | American Kettlebell Swing | Double Kettlebell Swing | Dead-Stop Kettlebell Swing | Staggered-Stance Kettlebell Swing | Dumbbell Swing | Alternating Kettlebell Swing", .55, rest=.08)

# Back extensions
slanted = [line((-.02, .72), (-.24, .5), width=.1), line((-.84, .1), (.1, .7), width=.045), line((-.86, .16), (-.7, .04), width=.05), post(-.1, .6, .05)]
back45 = lambda t, arms, **k: Side(hip=(0, .86), torso=t, foot=(-.62, .3), toes=-60, **arms, **k)
own("bw hi b lb,gl ha", "45° Back Extension", [back45(-52, dict(arm=(20, 120))), back45(40, dict(arm=(20, 120)))], [], slanted)
own("ot hi i lb,gl ha", "Weighted 45° Back Extension", [back45(-52, CHESTED), back45(40, CHESTED)], [disc(.15)], slanted)
own("bb hi i lb,gl ha", "Barbell 45° Back Extension", [back45(-52, BACK), back45(40, BACK)], [on_back()], slanted)
own("bw hi i gl,ha lb", "Glute-Focused Back Extension", [back45(-50, dict(arm=(20, 120)), curl=24), back45(26, dict(arm=(20, 120)), curl=24)], [], slanted)
own("bw hi a ha,gl lb", "Single-Leg 45° Back Extension", [back45(-52, dict(arm=(20, 120)), leg2=(30, 60)), back45(40, dict(arm=(20, 120)), leg2=(-10, 70))], [], slanted)
own("bw hi b lb gl,ha 20", "45° Back Extension Hold", [back45(40, dict(arm=(20, 120))), back45(39, dict(arm=(20, 120)))], [], slanted)
own("bw hi b lb gl,ha", "Stability Ball Back Extension", [Side(hip=(0, .52), torso=-34, foot=(-.66, .09), toes=-60, arm=(60, 130)), Side(hip=(0, .52), torso=22, foot=(-.66, .09), toes=-60, arm=(60, 130))], [], [dot(.02, .23, .23)])
rev = lambda gear=(), extra=(), y=.95: ([Side(hip=(.0, y), torso=2, leg=(82, 12), hand=(.62, y - .23), toes=0), Side(hip=(.0, y), torso=2, leg=(4, 4), hand=(.62, y - .23))], gear, [line((.02, .8), (.55, .8), width=.09), post(.28, .78, .06), line((.62, .8), (.62, .66), width=.04), *extra])
own("ot hi i gl,lb ha", "Weighted Reverse Hyperextension", *rev([cuffs(.085)]))
own("bd hi b gl,lb ha", "Band Reverse Hyperextension", *rev([shape("front", "line", .03, lambda f: [(.2, .1), f.legs[0]["joints"][2]])]))
own("bw hi b gl,lb ha", "Bent-Knee Reverse Hyperextension", [Side(hip=(.0, .95), torso=2, leg=(84, 88), hand=(.62, .72)), Side(hip=(.0, .95), torso=2, leg=(2, 84), hand=(.62, .72))], [], [line((.02, .8), (.55, .8), width=.09), post(.28, .78, .06), line((.62, .8), (.62, .66), width=.04)])
own("bw hi b gl,lb ha", "Stability Ball Reverse Hyperextension", [Side(hip=(.0, .52), torso=-14, leg=(60, 6), hand=(.6, .05)), Side(hip=(.0, .52), torso=-10, leg=(-2, 4), hand=(.6, .05))], [], [dot(.14, .23, .23)])

# Hip thrusts and bridges
up_down = lambda **k: [thrust((-.06, .24), 142, **k), thrust((-.02, .48), 176, **k)]
own("bw hi b gl ha", "Bodyweight Hip Thrust", up_down(arm=(-60, 40)), [], bench_side)
own("db hi b gl ha", "Dumbbell Hip Thrust", up_down(arm=(26, 10)), [on_spot(lambda f: plus(f.hip, way(f.torso - 90, .14)), hammer)], bench_side)
own("kb hi b gl ha", "Kettlebell Hip Thrust", up_down(arm=(26, 10)), [on_spot(lambda f: plus(f.hip, way(f.torso - 90, .15)), kettlebell)], bench_side)
own("bd hi b gl ha", "Band Hip Thrust", up_down(arm=(26, 10)), [shape("front", "line", .035, lambda f: [(-.1, .03), plus(f.hip, way(f.torso - 90, .14)), (.1, .03)])], bench_side)
own("mc hi b gl ha", "Smith Machine Hip Thrust", up_down(arm=(26, 10)), [on_hips(.17)], [*bench_side, post(.0, 1.5, .035)])
own("mc hi b gl ha", "Hip Thrust Machine", up_down(arm=(26, 10)), [shape("front", "line", .12, lambda f: [plus(plus(f.hip, way(f.torso - 90, .17)), (-.08, 0)), plus(plus(f.hip, way(f.torso - 90, .17)), (.08, 0))], layer=PROP), lever((.95, .5), lambda f: plus(f.hip, way(f.torso - 90, .17)))], [*bench_side, post(.95, .5)])
own("cb hi b gl ha", "Cable Hip Thrust", up_down(arm=(26, 10)), [shape("front", "line", .018, lambda f: [(.95, .08), plus(f.hip, way(f.torso - 90, .14))])], [*bench_side, column(.95, .08, 1.2)])
own("bb hi i gl ha", "Paused Barbell Hip Thrust", up_down(arm=(26, 10)), [on_hips(.17)], bench_side)
tempo("Paused Barbell Hip Thrust", .7, rest=1.2)
own("bb hi i gl ha", "B-Stance Hip Thrust", [thrust((-.06, .24), 142, arm=(26, 10), foot2=(.7, .08), toes2=30), thrust((-.02, .48), 176, arm=(26, 10), foot2=(.7, .08), toes2=30)], [on_hips(.17)], bench_side)
own("bb hi a gl ha", "Barbell Single-Leg Hip Thrust", up_down(arm=(26, 10), leg2=(80, 90)), [on_hips(.17)], bench_side)
own("bb hi a gl ha", "Feet-Elevated Barbell Hip Thrust", [Side(hip=(-.06, .3), torso=150, foot=(.44, .36 + A), head=16, arm=(26, 10)), Side(hip=(-.02, .52), torso=180, foot=(.44, .36 + A), head=16, arm=(26, 10))], [on_hips(.17)], [*bench_side, box(.3, .7, .36)])
own("bw hi b gl ha 30", "Hip Thrust Hold", [thrust((-.02, .48), 176, arm=(-60, 40)), thrust((-.02, .47), 175, arm=(-60, 40))], [], bench_side)
own("db hi b gl ha", "Dumbbell Glute Bridge", floor_bridge(arm=(28, 10)), [on_spot(lambda f: plus(f.hip, way(f.torso - 90, .14)), hammer)])
own("kb hi b gl ha", "Kettlebell Glute Bridge", floor_bridge(arm=(28, 10)), [on_spot(lambda f: plus(f.hip, way(f.torso - 90, .15)), kettlebell)])
own("bw hi b gl ha 30", "Glute Bridge Hold", [bridge(), bridge((.02, .39), 210)])
own("bw hi b gl ab,ha", "Glute Bridge March", [Side(hip=(.02, .4), torso=211, curl=8, head=30, foot=(.42, A), arm=(-12, 2)), Side(hip=(.02, .4), torso=211, curl=8, head=30, foot=(.42, A), leg2=(62, 90), arm=(-12, 2)), Side(hip=(.02, .4), torso=211, curl=8, head=30, foot=(.42, A), arm=(-12, 2)), Side(hip=(.02, .4), torso=211, curl=8, head=30, foot2=(.42, A), leg=(62, 90), arm=(-12, 2))], loop=True)
raised_f = [pad((.36, .3), (.8, .3))]
own("bw hi b gl,ha lb", "Feet-Elevated Glute Bridge", [Side(hip=(0, .11), torso=176, foot=(.5, .41), arm=(0, 2)), Side(hip=(.02, .48), torso=216, curl=8, head=32, foot=(.5, .41), arm=(-16, 2))], [], raised_f)
own("bw hi i gl,ha lb", "Single-Leg Feet-Elevated Glute Bridge", [Side(hip=(0, .11), torso=176, foot=(.5, .41), leg2=(80, 30), arm=(0, 2)), Side(hip=(.02, .48), torso=216, curl=8, head=32, foot=(.5, .41), leg2=(50, 30), arm=(-16, 2))], [], raised_f)
own("bd hi b gl,od ha", "Mini-Band Glute Bridge", floor_bridge(arm=(0, 2)), [shape("front", "line", .05, lambda f: [plus(f.legs[0]["joints"][1], (-.1, .02)), plus(f.legs[0]["joints"][1], (.0, -.1))])])
own("bw hi b gl ad", "Frog Pump", [Side(hip=(0, .11), torso=178, foot=(.34, .07), toes=30, arm=(0, 2)), Side(hip=(.02, .3), torso=202, curl=6, head=24, foot=(.34, .07), toes=30, arm=(-8, 2))])
tempo("Frog Pump", .45, rest=.1)
own("db hi b gl ad", "Dumbbell Frog Pump", [Side(hip=(0, .11), torso=178, foot=(.34, .07), toes=30, arm=(28, 10)), Side(hip=(.02, .3), torso=202, curl=6, head=24, foot=(.34, .07), toes=30, arm=(28, 10))], [on_spot(lambda f: plus(f.hip, way(f.torso - 90, .14)), hammer)])
own("bw hi i ha,gl lb", "Hamstring Walkout", [bridge((.0, .36), 206), Side(hip=(.0, .24), torso=192, head=12, foot=(.8, .08), toes=60, arm=(-6, 2))])
own("ot hi b gl,ha lb", "Stability Ball Glute Bridge", [Side(hip=(0, .11), torso=176, foot=(.56, .5), toes=40, arm=(0, 2)), Side(hip=(.02, .5), torso=217, curl=8, head=32, foot=(.56, .5), toes=40, arm=(-18, 2))], [], [dot(.6, .22, .22)])

# Kicks to the back and to the side
own("bw iso b gl ha,ab", "Straight-Leg Donkey Kick", [four(leg=(30, 4)), four(leg=(-12, 4))])
own("bw iso b gl ha", "Donkey Kick Pulse", [four(leg=(4, 84)), four(leg=(-12, 80))])
tempo("Donkey Kick Pulse", .4, rest=.05)
own("bd iso b gl ha", "Band Donkey Kick", [four(leg=(84, 90)), four(leg=(-8, 60))], [shape("front", "line", .03, lambda f: [(.2, .06), plus(f.legs[0]["joints"][2], (-.02, -.04))])])
own("cb iso b gl ha", "Cable Donkey Kick", [four(leg=(84, 90)), four(leg=(-8, 40))], [rope(.75, .12, foot=True, grip=False)])
own("db iso b gl ha", "Dumbbell Donkey Kick", [four(leg=(84, 94)), four(leg=(-4, 94))], [shape("front", "dot", .06, lambda f: [plus(f.legs[0]["joints"][1], (.06, .1))])])
own("mc iso b gl ha", "Glute Kickback Machine", [Side(torso=52, foot2=(0, A), hip=(0, .9), leg=(70, 80), hand=(.62, .95)), Side(torso=48, foot2=(0, A), hip=(0, .9), leg=(-14, 24), hand=(.62, .95))], [shape("front", "line", .07, lambda f: [plus(f.legs[0]["joints"][3], (-.1, -.06)), plus(f.legs[0]["joints"][3], (.06, .1))], layer=PROP), lever((.45, .5), lambda f: f.legs[0]["joints"][3])], [post(.66, 1.0), line((.3, .98), (.66, .98), width=.08)])
own("mc iso b gl ha", "Smith Machine Donkey Kick", [four(leg=(84, 96)), four(leg=(10, 84))], [plates(lambda f: plus(f.legs[0]["joints"][2], (.02, .1)), .14)], [post(-.3, 1.7, .035)])
own("bd iso b gl ha", "Standing Band Kickback", [Side(torso=80, foot2=(0, A), hip=(0, .925), leg=(8, 6), hand=(.5, 1.05)), Side(torso=74, foot2=(0, A), hip=(0, .925), leg=(-34, 4), hand=(.5, 1.05))], [shape("front", "line", .03, lambda f: [(.04, .1), f.legs[0]["joints"][2]])], post_front)
own("cb iso b od gl", "Cable Hip Abduction", [stand1((-10, -8)), stand1((36, 36))], [shape("front", "line", .018, lambda f: [(-1.0, .12), f.legs[0][2]])], [column(-1.0, .12)])
own("bd iso b od gl", "Standing Band Hip Abduction", [stand1((2, 2)), stand1((34, 34))], [shape("front", "line", .035, lambda f: [f.legs[1][2], f.legs[0][2]])])
own("bw iso b od gl", "Standing Hip Abduction", [stand1((2, 2)), stand1((36, 36))])
own("ot iso b od gl", "Weighted Standing Hip Abduction", [stand1((2, 2)), stand1((36, 36))], [shape("front", "dot", .075, lambda f: [f.legs[0][2]])])
own("mc iso b od gl", "Standing Hip Abduction Machine", [stand1((0, 0)), stand1((36, 36))], [shape("front", "line", .09, lambda f: [plus(f.legs[0][2], (.1, .16)), plus(f.legs[0][2], (.1, .0))], layer=PROP)], [line((-.6, .02), (-.6, 1.3), width=.05), line((-.6, 1.0), (-.36, 1.0), width=.05)])
seat_bench = [pad((-.26, .42), (.26, .42))]
own("bd iso b od gl", "Seated Band Hip Abduction", [sit_front(.12), sit_front(.34)], [loop_band()], seat_bench)
own("ot iso b ad gl", "Seated Ball Squeeze", [sit_front(.17), sit_front(.14)], [shape("front", "dot", .13, lambda f: [(0, .5)])], seat_bench)
walker = lambda w, h, x: Front(hip=(x, h), leg=((w, h * .54), (w * 1.12, A)), arm=(28, -30, .8, .8))
own("bd iso b od,gl qu", "Lateral Band Walk", [walker(.13, .84, -.2), walker(.28, .8, 0), walker(.13, .84, .2)], [shape("front", "line", .045, lambda f: [mix(f.legs[0][1], f.legs[0][2], .8), mix(f.legs[1][1], f.legs[1][2], .8)])])


def lying(up_, bend=0, under=(0, 0), arm=(-.2, .3)):
    """Lies on the side, drawn as a person that lies: torso flat, one leg on the ground and the other lifted."""
    return Side(hip=(0, .13), torso=180, head=-24, leg2=(under[0], under[1], 60), leg=(up_, bend, 60), arm=(178, 100), arm2=(40, 70))


own("bw iso b od gl", "Side-Lying Leg Raise", [lying(2), lying(42)])
own("bd iso b od gl", "Side-Lying Band Leg Raise", [lying(2), lying(38)], [shape("front", "line", .035, lambda f: [f.legs[0]["joints"][2], f.legs[1]["joints"][2]])])
own("ot iso b od gl", "Weighted Side-Lying Leg Raise", [lying(2), lying(38)], [shape("front", "dot", .075, lambda f: [f.legs[0]["joints"][2]])])
shell = lambda k: Side(hip=(0, .13), torso=180, head=-24, leg2=(46, 90, 60), leg=(46 + k, 90 + k * .9, 60), arm=(178, 100), arm2=(40, 70))
own("bw iso b od gl", "Clamshell", [shell(0), shell(44)])
own("bd iso b od gl", "Band Clamshell", [shell(0), shell(40)], [shape("front", "line", .04, lambda f: [f.legs[0]["joints"][1], f.legs[1]["joints"][1]])])
own("bw iso b ad gl", "Side-Lying Inner Thigh Lift", [Side(hip=(0, .13), torso=180, head=-24, leg=(2, 2, 60), foot2=(.34, A), arm=(178, 100), arm2=(40, 70)), Side(hip=(0, .13), torso=180, head=-24, leg=(24, 2, 60), foot2=(.34, A), arm=(178, 100), arm2=(40, 70))])
own("bw iso b od,gl qu", "Side-Lying Leg Circle", [lying(20), lying(38), lying(50), lying(34)], loop=True)

# Back of the thigh
own("bw iso a ha gl,ca", "Nordic Hamstring Curl", [Side(leg=(0, 90), arm=(20, 100), foot=(-.43, .06), toes=186), Side(hip=(.36, .22), torso=26, arm=(70, 60), foot=(-.43, .06), toes=186)], [], [box(-.56, -.34, .16, "front")])
own("bd iso i ha gl,ca", "Band Assisted Nordic Curl", [Side(leg=(0, 90), arm=(20, 100), foot=(-.43, .06), toes=186), Side(hip=(.34, .3), torso=33, arm=(70, 60), foot=(-.43, .06), toes=186)], [shape("behind", "line", .035, lambda f: [(-.7, 1.9), f.at(-.02, -.1)])], [box(-.56, -.34, .16, "front"), post(-.72, 1.95)])
slide = [Side(hip=(0, .2), torso=190, head=10, foot=(.82, .1), toes=70, arm=(-4, 2)), Side(hip=(0, .38), torso=208, head=26, foot=(.4, .1), toes=20, arm=(-10, 2))]
own("ot iso i ha gl,ca", "Sliding Leg Curl", slide, [shape("front", "line", .05, lambda f: [plus(f.legs[0]["joints"][2], (-.1, -.07)), plus(f.legs[0]["joints"][2], (.12, -.07))], layer=PROP)])
own("ot iso a ha gl,ca", "Single-Leg Sliding Leg Curl", [Side(hip=(0, .2), torso=190, head=10, foot=(.82, .1), toes=70, leg2=(70, 60), arm=(-4, 2)), Side(hip=(0, .38), torso=208, head=26, foot=(.4, .1), toes=20, leg2=(60, 60), arm=(-10, 2))], [shape("front", "line", .05, lambda f: [plus(f.legs[0]["joints"][2], (-.1, -.07)), plus(f.legs[0]["joints"][2], (.12, -.07))], layer=PROP)])
own("ot iso i ha gl,ca", "Single-Leg Ball Leg Curl", [Side(hip=(0, .33), torso=200, head=20, foot=(.8, .5), toes=88, leg2=(40, 10), arm=(0, 2)), Side(hip=(0, .42), torso=208, head=26, foot=(.4, .52), toes=60, leg2=(50, 10), arm=(-8, 2))], [shape("behind", "dot", .22, lambda f: [plus(f.legs[0]["joints"][2], (.0, -.29))], layer=PROP)])
own("ot iso i ha gl,ca", "Suspended Leg Curl", [Side(hip=(0, .33), torso=200, head=20, foot=(.82, .34), toes=88, arm=(0, 2)), Side(hip=(0, .4), torso=208, head=26, foot=(.38, .36), toes=60, arm=(-8, 2))], [foot_straps(.55, 1.8)], [line((.3, 1.8), (.8, 1.8))])
own("db iso b ha ca", "Dumbbell Leg Curl", [prone((0, 14, 40)), prone((0, 100, 40))], [shape("front", "dot", .075, lambda f: [plus(f.legs[0]["joints"][3], (-.08, .0))])], bench_flat)
own("cb iso b ha ca", "Cable Lying Leg Curl", [prone((0, 4, 40)), prone((0, 105, 40))], [rope(-1.3, .3, foot=True, grip=False)], bench_flat)
own("bd iso b ha ca", "Band Lying Leg Curl", [Side(hip=(0, .11), torso=1, leg=(0, 6, 40), hand=(.62, .05)), Side(hip=(0, .11), torso=1, leg=(0, 100, 40), hand=(.62, .05))], [shape("front", "line", .03, lambda f: [(-1.3, .15), f.legs[0]["joints"][2]])], [post(-1.32, .5)])
own("mc iso b ha ca", "Single-Leg Lying Leg Curl", [prone((0, 4, 40)), Side(hip=(0, .56), torso=2, leg=(0, 112, 40), leg2=(0, 4, 40), hand=(.6, .42), head=-8)], [many(lever((-.42, .52), shin(.85, -.1)), roller(shin(.85, -.1)))], bench_flat)
own("mc iso b ha ca", "Single-Leg Seated Leg Curl", [sitting(leg=(82, 8), leg2=(82, 60)), sitting(leg=(82, 105), leg2=(82, 60))], [calf_pad], [*chair, line((.12, .8), (.3, .8), width=.08)])
own("cb iso b ha ca", "Standing Cable Leg Curl", [Side(hip=(0, .925), torso=80, foot2=(0, A), leg=(2, 4), hand=(.42, 1.05)), Side(hip=(0, .925), torso=80, foot2=(0, A), leg=(2, 100), hand=(.42, 1.05))], [rope(.72, .12, foot=True, grip=False)])
own("bd iso b ha ca", "Standing Band Leg Curl", [Side(hip=(0, .925), torso=80, foot2=(0, A), leg=(2, 4), hand=(.42, 1.05)), Side(hip=(0, .925), torso=80, foot2=(0, A), leg=(2, 100), hand=(.42, 1.05))], [shape("front", "line", .03, lambda f: [(.5, .1), f.legs[0]["joints"][2]])], [post(.52, 1.3)])
own("ot iso b ha gl", "Heel Dig Bridge", [Side(hip=(0, .11), torso=176, foot=(.6, .08), toes=60, arm=(0, 2)), Side(hip=(.02, .3), torso=202, curl=6, head=24, foot=(.6, .08), toes=60, arm=(-8, 2))])

# Front of the thigh
own("cb iso b qu ab", "Cable Leg Extension", [sitting(leg=(82, 94)), sitting(leg=(82, 6))], [rope(-.6, .12, foot=True, grip=False)], chair)
own("bd iso b qu ab", "Band Leg Extension", [sitting(leg=(82, 94)), sitting(leg=(82, 6))], [shape("front", "line", .03, lambda f: [(-.25, .1), f.legs[0]["joints"][2]])], chair)
own("ot iso b qu ab", "Ankle Weight Leg Extension", [sitting(leg=(82, 94)), sitting(leg=(82, 6))], [shape("front", "dot", .08, lambda f: [f.legs[0]["joints"][2]])], chair)
own("mc iso b qu ab 30", "Leg Extension Hold", [sitting(leg=(82, 6)), sitting(leg=(82, 8))], [shin_pad], chair)
own("bd iso b qu gl", "Band Terminal Knee Extension", [Side(hip=(-.06, .9), torso=88, foot=(0, A + .04), toes=-15, foot2=(-.14, A), arm=(20, 60)), Side(hip=(0, .925), torso=88, foot=(0, A), foot2=(-.12, A), arm=(20, 60))], [shape("front", "line", .035, lambda f: [(.8, .5), plus(f.legs[0]["joints"][1], (-.06, 0))])], [post(.82, 1.0)])
own("bw iso b qu ab", "Straight Leg Raise", [Side(hip=(0, .11), torso=180, leg=(2, 2, 0), foot2=(.42, A), arm=(0, 2)), Side(hip=(0, .11), torso=180, leg=(44, 2, 0), foot2=(.42, A), arm=(0, 2))])
own("bw iso b qu ab 10", "Quad Set", [Side(hip=(0, .11), torso=112, foot=(.84, .1), toes=70, arm=(-34, 4)), Side(hip=(0, .11), torso=112, foot=(.845, .075), toes=90, arm=(-34, 4))])
own("bw iso b qu ab", "Short-Arc Knee Extension", [Side(hip=(0, .11), torso=180, leg=(26, 46, 0), foot2=(.42, A), arm=(0, 2)), Side(hip=(0, .11), torso=180, leg=(26, 4, 0), foot2=(.42, A), arm=(0, 2))], [], [dot(.4, .1, .1)])

# Lower legs
flat_ = lambda y=0, **k: Side(foot=(0, A + y), leg=(3, 6), **k)
tiptoe = lambda y=0, **k: Side(hip=(.03, 1.02 + y), foot=(.03, A + .09 + y), toes=-34, **k)
deep = lambda y=.12, **k: Side(hip=(-.02, .905 + y), foot=(-.02, A - .03 + y), toes=18, **k)
edge = [box(.0, .34, .12)]
other_leg = dict(leg2=(8, 60))
calf = lambda **k: [deep(**k), tiptoe(.12, **k)]
own("bw iso b ca -", "Single-Leg Calf Raise", [flat_(arm=(40, 40), **other_leg), tiptoe(arm=(40, 40), **other_leg)])
own("bw iso b ca -", "Deficit Calf Raise", calf(arm=(40, 40)), [], edge)
own("bw iso i ca -", "Deficit Single-Leg Calf Raise", calf(arm=(40, 40), **other_leg), [], edge)
own("db iso b ca -", "Dumbbell Single-Leg Calf Raise", calf(arm=(3, 2), arm2=(60, 20), **other_leg), [hammer()], edge)
own("kb iso b ca -", "Kettlebell Calf Raise", calf(arm=(3, 2)), [two(kettlebell)], edge)
own("mc iso b ca -", "Smith Machine Single-Leg Calf Raise", calf(**BACK, **other_leg), [on_back()], [*edge, post(-.1, 2.1, .035)])
own("mc iso b ca -", "Hack Squat Calf Raise", [Side(hip=(-.18, .98), torso=112, foot=(.14, .24), toes=0, grip=(.1, .02)), Side(hip=(-.21, 1.05), torso=112, foot=(.11, .3), toes=-50, grip=(.1, .02))], [back_pad], [line((-.02, .1), (.36, .03), width=.06), line((-.24, .1), (-.72, 1.55), width=.045)])
own("mc iso b ca -", "Single-Leg Calf Press", [Side(hip=(0, .34), torso=152, foot=plus((0, .34), way(42, .74)), toes=150, foot2=(.3, A), toes2=0, arm=(20, 20), straight=True), Side(hip=(0, .34), torso=152, foot=plus((0, .34), way(42, .8)), toes=100, foot2=(.3, A), toes2=0, arm=(20, 20))], [at_foot(tilt=0, off=.05)], [*seat, rail(42, .12, .14)])
own("bw iso b ca - 30", "Calf Raise Hold", [tiptoe(arm=(30, 30)), Side(hip=(.03, 1.01), foot=(.03, A + .085), toes=-32, arm=(30, 30))])
own("bw iso b ca -", "Eccentric Calf Raise", [tiptoe(.12, arm=(40, 40)), deep(arm=(40, 40), **other_leg)], [], edge)
tempo("Eccentric Calf Raise", 2.2, rest=.3)
own("bw iso b ca -", "Bent-Knee Calf Raise", [Side(hip=(-.12, .84), torso=84, foot=(0, A), arm=(40, 40)), Side(hip=(-.08, .92), torso=84, foot=(.0, A + .09), toes=-34, arm=(40, 40))])
sat_calf = lambda f: Side(hip=(0, .53), torso=90, foot=(.42, A + (.09 if f else 0)), toes=-34 if f else 0, grip=None, arm=(40, 30))
own("db iso b ca -", "Dumbbell Seated Calf Raise", [sat_calf(0), sat_calf(1)], [on_spot(lambda f: plus(f.legs[0]["joints"][1], (-.05, .14)), hammer)], [pad((-.22, .42), (.2, .42))])
own("kb iso b ca -", "Kettlebell Seated Calf Raise", [sat_calf(0), sat_calf(1)], [on_spot(lambda f: plus(f.legs[0]["joints"][1], (-.05, .17)), kettlebell)], [pad((-.22, .42), (.2, .42))])
own("mc iso b ca -", "Single-Leg Seated Calf Raise", [Side(hip=(0, .53), torso=90, foot=(.42, A), foot2=(.2, A), arm=(40, 30)), Side(hip=(0, .53), torso=90, foot=(.42, A + .09), toes=-34, foot2=(.2, A), arm=(40, 30))], [shape("front", "line", .1, lambda f: [plus(f.legs[0]["joints"][1], (-.16, .12)), plus(f.legs[0]["joints"][1], (.04, .12))], layer=PROP)], [pad((-.22, .42), (.2, .42)), post(.62, .9)])
own("mc iso b ca -", "Donkey Calf Raise Machine", [Side(hip=(-.1, .98), torso=10, foot=(-.02, A + .09), toes=16, arm=(80, 60)), Side(hip=(-.06, 1.07), torso=10, foot=(.02, A + .21), toes=-34, arm=(80, 60))], [shape("front", "line", .12, lambda f: [plus(f.hip, (-.06, .17)), plus(f.hip, (.12, .17))], layer=PROP)], [box(.0, .3, .12), post(.55, .92), line((.4, .9), (.72, .9), width=.08)])
own("bw iso b ca - 30", "Tiptoe Walk", [Side(hip=(0, .98), leg=(20, 6, 48), leg2=(-16, 10, 50), arm=(10, 14)), Side(hip=(0, .99), leg=(2, 6, 46), leg2=(12, 40, 40), arm=(0, 14)), Side(hip=(0, .98), leg2=(20, 6, 48), leg=(-16, 10, 50), arm=(10, 14)), Side(hip=(0, .99), leg2=(2, 6, 46), leg=(12, 40, 40), arm=(0, 14))], loop=True)
toe_up = [Side(hip=(-.2, .9), torso=94, foot=(.06, A), arm=(6, 8)), Side(hip=(-.2, .9), torso=94, foot=(.06, A), toes=32, arm=(6, 8))]
own("bw iso b ca -", "Tibialis Raise", toe_up, [], [wall(-.36)])
own("bd iso b ca -", "Band Tibialis Raise", [long_sit(100, arm=(-20, 2), toes=52), long_sit(100, arm=(-20, 2), toes=104)], [shape("front", "line", .03, lambda f: [(1.45, .12), plus(f.legs[0]["joints"][2], (.05, .1))])], [post(1.47, .4)])
own("kb iso b ca -", "Kettlebell Tibialis Raise", [Side(hip=(0, .72), torso=92, leg=(84, 88, 30), arm=(-20, 6)), Side(hip=(0, .72), torso=92, leg=(84, 88, -14), arm=(-20, 6))], [shape("front", "dot", .095, lambda f: [plus(f.legs[0]["joints"][3], (-.03, -.16))]), shape("front", "line", .035, lambda f: [plus(f.legs[0]["joints"][3], (-.03, .03)), plus(f.legs[0]["joints"][3], (-.03, -.1))])], [pad((-.24, .6), (.24, .6))])
own("bw iso b ca -", "Heel Walk", [Side(hip=(0, .9), leg=(22, 4, -24), leg2=(-14, 10, -20), arm=(10, 14)), Side(hip=(0, .9), leg2=(22, 4, -24), leg=(-14, 10, -20), arm=(10, 14))])
own("bd iso b ca -", "Seated Band Calf Press", [long_sit(96, toes=112, arm=(56, 40)), long_sit(96, toes=46, arm=(56, 40))], [shape("front", "line", .03, lambda f: [hand()(f), plus(f.legs[0]["joints"][3], (.0, .04))])])
own("bw iso b ca -", "Foot Doming", [Side(hip=(0, .53), torso=90, foot=(.42, A), arm=(40, 30)), Side(hip=(0, .53), torso=90, foot=(.42, A + .02), toes=-9, arm=(40, 30))], [], [pad((-.22, .42), (.2, .42))])

# Weightlifting
olympic = "+olympic_weightlifting"
tall_ = up(**HANG)
high_hang = Side(hip=(-.08, .88), torso=74, foot=(0, A), hand=(.08, .79))
own(f"bb hi i qu,gl ha,tp {olympic}", "Hang Power Clean", [hang_start, long_, rack_half, racked], b2)
own(f"bb hi a qu,gl sh,tp {olympic}", "Hang Power Snatch", [hang_start, long_, over_half, over_up], b2)
own(f"bb hi a qu,gl ha,tp {olympic}", "High Hang Clean", [high_hang, long_, rack_low, racked], b2)
own(f"bb hi a qu,gl sh,tp {olympic}", "High Hang Snatch", [high_hang, long_, over_low, over_up], b2)
own(f"bb hi a qu tp,sh {olympic}", "Tall Clean", [tall_, long_, rack_low, racked], b2)
own(f"bb hi a qu sh,tp {olympic}", "Tall Snatch", [tall_, high_pull, over_low, over_up], b2)
own(f"bb hi i tp,sh qu,gl {olympic}", "Muscle Clean", [low_start, high_pull, racked], b2)
own(f"bb hi i tp,gl qu,ha {olympic}", "Clean High Pull | Snatch High Pull", [low_start, long_, high_pull], b2)
own(f"bb hi i tp,gl qu,ha {olympic}", "Hang Clean Pull | Hang Snatch Pull", [hang_start, Side(hip=(.04, 1.0), torso=94, foot=(.03, A + .08), toes=-30, arm=(4, 2), shrug=.05)], b2)
own(f"bb hi i tp,gl qu,ha {olympic}", "Hang High Pull", [hang_start, high_pull], b2)
own(f"bb hi i tp,gl qu,ha {olympic}", "Clean Pull from Blocks | Snatch Pull from Blocks", [block_start, Side(hip=(.04, 1.0), torso=94, foot=(.03, A + .08), toes=-30, arm=(4, 2), shrug=.05)], b2, blocks)
own(f"bb hi a tp,gl qu,ub {olympic}", "Panda Pull", [low_start, Side(hip=(-.1, .72), torso=84, foot=(0, A), grip=(.1, -.12))], b2)
own(f"bb hi a qu,sh gl,tr {olympic}", "Squat Clean Thruster", [low_start, long_, rack_low, over_up], b2)
own(f"bb hi a qu,gl ha,tp {olympic}", "Clean and Front Squat", [low_start, long_, racked, rack_low, racked], b2)
own(f"bb hi a qu,sh gl,tr {olympic}", "Power Clean and Jerk | Power Clean and Push Press", [low_start, long_, rack_half, racked, low(88, (-.03, .8), **RACK), over_up], b2)
own(f"bb hi a sh,qu tr,gl {olympic}", "Drop Snatch", [up(**BACK), over_low], [barbell(.17)])
own(f"bb hi a sh,qu tr,gl {olympic}", "Jerk Recovery", [Side(hip=(0, .68), foot=(.32, A), foot2=(-.42, A + .1), toes2=-45, **over), over_up], b2)
own(f"bb sq i qu,gl ab {olympic}", "Clean Recovery", [rack_low, racked], [on_chest()])
one_low = Side(hip=(-.33, .56), torso=34, foot=(0, A), hand=(.06, .26), arm2=(40, 30))
one_long = Side(hip=(.04, 1.0), torso=94, foot=(.03, A + .08), toes=-30, arm=(4, 2), arm2=(10, 20))
one_high = Side(hip=(.03, .98), torso=92, foot=(.03, A + .07), toes=-28, grip=(.1, -.12), arm2=(10, 20))
one_rack, one_top = up(**RACK, arm2=(10, 20)), up(arm=(176, 0), arm2=(10, 20))
own("db hi i qu,gl sh,tp", "One-Arm Dumbbell Snatch", [one_low, one_long, one_high, one_top], [hammer()])
own("db hi i qu,gl sh,tp", "Dumbbell Hang Snatch", [Side(hip=(-.22, .8), torso=42, foot=(0, A), hand=(.09, .56), arm2=(30, 20)), one_long, one_high, one_top], [hammer()])
own("db hi i qu,gl ha,tp", "Dumbbell Hang Clean", [Side(hip=(-.22, .8), torso=42, foot=(0, A), hand=(.09, .56)), long_, rack_half, racked], [two(hammer)])
own("db hi i qu,gl ha,tp", "One-Arm Dumbbell Clean", [one_low, one_long, one_rack], [hammer()])
own("db hi i qu,sh gl,tr", "Dumbbell Clean and Press", [db_low, long_, racked, over_up], [two(hammer)])
own("db hi a qu,sh gl,tr", "Dumbbell Clean and Jerk", [db_low, long_, rack_half, racked, low(88, (-.03, .8), **RACK), over_up], [two(hammer)])
own("db hi i qu,sh gl,tr", "One-Arm Dumbbell Clean and Press", [one_low, one_long, one_rack, one_top], [hammer()])
own("db hi b tp,gl qu,sh", "Dumbbell High Pull", [db_low, high_pull], [two(dumbbell)])
own("db hi i qu,sh ch,gl", "Devil's Press", [Side(hip=(.846, .13), torso=2, foot=(0, .1), toes=-80, hand=(1.28, .1)), plank(23, (1.28, .2)), Side(hip=(.9, .74), torso=30, foot=(1.1, A), hand=(1.24, .42)), Side(foot=(1.1, A), leg=(3, 6), arm=(174, 0))], [two(hammer)])
own("db hi i qu,sh ch,gl", "Dumbbell Man Maker", [plank(23, (1.28, .2)), plank(8, (1.28, .2)), plank(23, (1.28, .2)), Side(hip=(.86, .56), torso=62, foot=(1.1, A), **RACK), Side(foot=(1.1, A), leg=(3, 6), arm=(174, 0))], [two(hammer)])
own("kb hi i sh,gl qu,tr", "One-Arm Kettlebell Clean and Press", [between_knees, rack1, up(arm=(178, 0), arm2=(10, 20))], [kettlebell(0, swung_up)])
own("kb hi a sh,gl qu,tr", "Double Kettlebell Clean and Press", [both_knees, up(grip=(.08, -.06)), up(arm=(178, 0))], [two(kettlebell, to=swung_up)])
own("kb hi a sh,qu gl,tr", "Double Kettlebell Long Cycle", [both_knees, up(grip=(.08, -.06)), low(88, (-.03, .8), grip=(.08, -.06)), up(arm=(178, 0))], [two(kettlebell, to=swung_up)])
own("kb hi i tp,gl sh,ha", "Kettlebell High Pull", [between_knees, up(grip=(.2, -.02), arm2=(10, 20))], [kettlebell(0, (.95, -.3))])
own("kb hi i tp,gl qu,sh", "Kettlebell Clean and Squat", [both_knees, up(grip=(.08, -.06)), low(76, (-.2, .47), grip=(.08, -.06)), up(grip=(.08, -.06))], [two(kettlebell)])

# Heavy things
def bag_up(top, *more):
    return [Side(hip=(-.33, .5), torso=26, foot=(0, A), hand=(.12, .2)), low(70, (-.24, .5), arm=(34, 90)), top, *more]


for name, gear, code in (("Sandbag", lambda place=None: sandbag(place), "ot"), ("Medicine Ball", lambda place=None: med_ball() if place is None else shape("front", "dot", .15, lambda f: [place(f)]), "ot")):
    own(f"{code} hi i gl,qu ub,tp +strongman", f"{name} Clean", bag_up(up(arm=(20, 110))), [gear()])
own("ot hi i gl,qu sh,tr +strongman", "Sandbag Clean and Press", bag_up(up(arm=(24, 130)), up(**OVER)), [sandbag()])
own("ot hi a gl,ub qu,lb +strongman", "Sandbag to Shoulder", bag_up(up(grip=(.0, .1))), [sandbag()])
own("ot hi a gl,ub qu,lb +strongman", "Sandbag over Shoulder", bag_up(up(grip=(.0, .1)), up(torso=100, arm=(172, 90))), [sandbag()])
own("ot hi a gl,ub qu,lb +strongman", "Stone to Shoulder | Slam Ball over Shoulder", bag_up(up(grip=(.0, .1))), [shape("front", "dot", .18, lambda f: [plus(hand()(f), (.02, .04))])])
own("ot hi a gl,qu lb,ub +strongman", "Stone over Bar", bag_up(up(arm=(70, 30))), [shape("front", "dot", .18, lambda f: [plus(hand()(f), (.02, .04))])], [post(.62, 1.05), line((.54, 1.06), (.7, 1.06), width=.06)])
own("ot hi a gl,ub sh,tr +strongman", "Keg Clean and Press", bag_up(up(arm=(24, 130)), up(**OVER)), [many(shape("front", "line", .24, lambda f: [plus(hand()(f), (0, -.1)), plus(hand()(f), (0, .1))]), shape("front", "line", .02, lambda f: [plus(hand()(f), (-.1, .06)), plus(hand()(f), (.1, .06))], layer="gap"))])

STEPS = (((24, 6, -4), (4, 8, 0)), ((-18, 12, 6), (14, 44, 6)))


def carried(torso=88, hip=.9, **arms):
    a, b = STEPS
    f = lambda x, y: Side(hip=(0, hip), torso=torso, leg=x, leg2=y, **arms)
    return [f(a[0], b[0]), f(a[1], b[1]), f(b[0], a[0]), f(b[1], a[1])]


keg = many(shape("front", "line", .26, lambda f: [f.at(.26, -.24), f.at(.26, .0)]), shape("front", "line", .02, lambda f: [f.at(.15, -.04), f.at(.37, -.04)], layer="gap"))
stone = lambda place, r=.19: shape("front", "dot", r, lambda f: [place(f)])
ONE_SIDE = dict(arm2=(14, 16))
CARRIES = [
    ("Dumbbell Farmer's Walk", "db b fo,tp ab,gl", HANG2, [two(hammer)]), ("Kettlebell Farmer's Walk", "kb b fo,tp ab,gl", HANG2, [two(kettlebell)]), ("Trap Bar Carry", "ot b fo,tp gl,ab", HANG2, [plates(hand(), .19, "behind")]),
    ("Dumbbell Suitcase Carry", "db b ab,fo tp,gl", dict(arm=(2, 2), **ONE_SIDE), [hammer()]), ("Kettlebell Suitcase Carry", "kb b ab,fo tp,gl", dict(arm=(2, 2), **ONE_SIDE), [kettlebell(0)]),
    ("Kettlebell Front-Rack Carry", "kb i ab,ub qu,gl", dict(grip=(.08, -.06)), [two(kettlebell)]), ("One-Arm Kettlebell Front-Rack Carry", "kb i ab,ub qu,gl", dict(grip=(.08, -.06), **ONE_SIDE), [kettlebell(0)]),
    ("Barbell Front-Rack Carry", "bb a ab,ub qu,gl", RACK, [on_chest()]), ("Barbell Overhead Carry", "bb a sh,ab tp,tr", OVER, [barbell()]), ("Dumbbell Overhead Carry", "db i sh,ab tp,tr", OVER, [two(hammer)]),
    ("Kettlebell Overhead Carry", "kb i sh,ab tp,tr", OVER, [two(kettlebell, to="arm")]), ("One-Arm Kettlebell Overhead Carry", "kb i sh,ab tp,tr", dict(arm=(174, 0), **ONE_SIDE), [kettlebell(0, "arm")]), ("One-Arm Dumbbell Overhead Carry", "db i sh,ab tp,tr", dict(arm=(174, 0), **ONE_SIDE), [hammer()]),
    ("Plate Overhead Carry", "ot b sh,ab tp,tr", OVER, [disc(.16)]), ("Kettlebell Waiter Carry", "kb i sh,ab tr,fo", dict(arm=(120, 60), **ONE_SIDE), [many(shape("front", "dot", .09, lambda f: [plus(hand()(f), (0, .11))]), shape("front", "ring", .05, lambda f: [plus(hand()(f), (0, .22))]))]),
    ("Bottoms-Up Kettlebell Carry", "kb a sh,fo ab", dict(arm=(20, 140), **ONE_SIDE), [kettlebell(0, (0, 1))]), ("Cross-Body Carry", "kb a ab,sh fo,tp", dict(arm=(4, 4), arm2=(174, 0)), [many(kettlebell(0), kettlebell(1, "arm"))]),
    ("Sandbag Bear Hug Carry", "ot i ab,ub gl,qu", HUG, [sandbag(lambda f: f.at(.24, -.14))]), ("Sandbag Shoulder Carry", "ot i ab,tp gl,qu", dict(grip=(.06, .14), **ONE_SIDE), [sandbag(lambda f: f.at(-.02, .16))]),
    ("Zercher Carry", "bb a ab,ub bi,gl", dict(arm=(28, 105)), [plates(lambda f: plus(f.arms[0]["joints"][1], (.05, .05)))]), ("Keg Carry", "ot a ub,ab gl,bi", HUG, [keg]), ("Stone Carry | Husafell Stone Carry", "ot a ub,ab gl,bi", HUG, [stone(lambda f: f.at(.28, -.14))]),
    ("Plate Pinch Carry", "ot b fo ab,tp", HANG2, [shape("front", "ring", .16, lambda f: [plus(hand()(f), (0, -.14))]), shape("front", "dot", .03, lambda f: [plus(hand()(f), (0, -.14))])]), ("Medicine Ball Carry", "ot b ab,ub gl", CHESTED, [med_ball()]),
    ("Bucket Carry", "ot b ab,ub fo,gl", dict(arm=(24, 60)), [shape("front", "area", .03, lambda f: [f.at(.18, -.12), f.at(.42, -.12), f.at(.38, -.42), f.at(.22, -.42)])]),
]
for names, what, arms, gear in CARRIES:
    code, level, main, other = what.split()
    own(f"{code} ca {level} {main} {other}", names, carried(**arms), gear, loop=True)
    tempo(names, .36)
sled_far = lambda x=1.25: many(line((x - .25, .06), (x + .25, .06), width=.07), line((x, .1), (x, .34), width=.13))
tow = shape("behind", "line", .03, lambda f: [(-1.0, .12), plus(f.hip, (-.05, .04))])
own("ot ca i qu,gl ha,ca +strongman", "Forward Sled Drag", carried(64, .86, arm=(20, 60)), [tow], [sled_far(-1.25)], loop=True)
own("ot ca i ub,la bi,fo +strongman", "Hand-over-Hand Sled Pull", [Side(hip=(-.24, .74), torso=100, foot=(.16, A), arm=(84, 0), arm2=(-20, 110)), Side(hip=(-.24, .74), torso=100, foot=(.16, A), arm=(-20, 110), arm2=(84, 0))], [shape("front", "line", .035, lambda f: [(1.1, .16), hand()(f)]), shape("far", "line", .035, lambda f: [(1.1, .16), hand(1)(f)])], [sled_far(1.4)])
own("ot ca i gl,od qu +strongman", "Lateral Sled Drag", [walker(.13, .82, -.16), walker(.3, .78, 0), walker(.13, .82, .16)], [shape("behind", "line", .03, lambda f: [(-1.1, .12), plus((f.hip[0], f.hip[1]), (-.1, .04))])], [many(line((-1.5, .06), (-1.1, .06), width=.07), line((-1.3, .1), (-1.3, .34), width=.13))])
own("ot ca a qu,gl ub,ha +strongman", "Truck Pull", carried(40, .8, arm=(60, 30)), [shape("behind", "line", .035, lambda f: [(-1.0, .34), f.at(-.06, -.1)])], [many(line((-1.75, .42), (-1.05, .42), width=.3), dot(-1.55, .14, .13), dot(-1.2, .14, .13))], loop=True)
