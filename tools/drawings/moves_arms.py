"""Work for one joint: curls, triceps, raises, flyes, wrists and neck."""
from figure import ANKLE as A, Front, Side, mix, plus, way
from gear import *
from register import move
from stances import *

EZ = [barbell(.13)]
B = [barbell(.15)]
DB, HM = [two(dumbbell)], [two(hammer)]
HELD, CURLED = dict(arm=(2, 8)), dict(arm=(8, 136))
curl = [up(**HELD), up(**CURLED)]
move("Barbell Curl | Close-Grip Standing Barbell Curl | Wide-Grip Standing Barbell Curl | Reverse Barbell Curl", curl, B)
move("EZ-Bar Curl | Close-Grip EZ Bar Curl", curl, EZ)
move("Close-Grip EZ-Bar Curl with Band", curl, [*EZ, band(.02, .03)])
move("Drag Curl", [up(**HELD), up(arm=(-46, 128))], B)
move("Reverse Plate Curls", curl, [disc(.13)])
move("Dumbbell Bicep Curl | Standing Dumbbell Reverse Curl", curl, DB)
move("Hammer Curls", curl, HM)
other = lambda a, b: [up(arm=a["arm"], arm2=b["arm"]), up(arm=b["arm"], arm2=a["arm"])]
move("Dumbbell Alternate Bicep Curl", other(HELD, CURLED), DB)
move("Alternate Hammer Curl", other(HELD, CURLED), HM)
sits = [sit(**HELD), sit(**CURLED)]
move("Seated Dumbbell Curl", sits, DB, [backrest])
move("Zottman Curl", curl, [many(dumbbell(1), dumbbell(0))])
low_front = lambda x: shape("middle", "line", .018, lambda f: [(x, .08), f.arms[0][2]])
move("Cross Body Hammer Curl", [front(), front(arm=(4, -142, 1, .85)), front(), front(arm2=(4, -142, 1, .85))], [cross_bell(0), cross_bell(1)], loop=True)
OUTW = (8, 152, 1, .92)
move("Standing Inner-Biceps Curl", [front(arm=(8, 26)), front(arm=OUTW)], [bell(0), bell(1)])
fseat = [line((-.22, .42), (.22, .42), width=.09), post(0, .4, .06)]
move("Seated Dumbbell Inner Biceps Curl", [front_sit(arm=(14, 24)), front_sit(arm=(14, 154, 1, .92))], [bell(0), bell(1)], fseat)
near_floor = rope(.62, .12)
move("Standing Biceps Cable Curl | Reverse Cable Curl | Cable Hammer Curls - Rope Attachment", curl, [near_floor])
alone = dict(arm2=(10, 20))
move("Standing One-Arm Cable Curl", [up(**HELD, **alone), up(**CURLED, **alone)], [near_floor])
sky = [shape("middle", "line", .018, lambda f: [(1.05, 1.62), f.arms[0][2]]), shape("middle", "line", .018, lambda f: [(-1.05, 1.62), f.arms[1][2]]), bell(0, flat=False), bell(1, flat=False)]
towers = [line((1.1, .02), (1.1, 1.95), width=.07), line((-1.1, .02), (-1.1, 1.95), width=.07)]
move("High Cable Curls | Overhead Cable Curl", [front(arm=(92, 94)), front(arm=(94, 232, 1, .95))], sky, towers)

# On a bench or a pad
lean_in = dict(hip=(0, .56), torso=80, foot=(.36, A), foot2=(-.05, A))
preach = lambda **k: Side(**lean_in, **k)
pad_ = [line((.17, .98), (.46, .68), width=.08), post(.36, .76, .05), line((-.2, .44), (.14, .44), width=.09), post(-.03, .42, .06)]
pr = [preach(arm=(40, 4)), preach(arm=(40, 124))]
move("Preacher Curl | Reverse Barbell Preacher Curls", pr, EZ, pad_)
move("Two-Arm Dumbbell Preacher Curl | Zottman Preacher Curl", pr, DB, pad_)
move("Preacher Hammer Dumbbell Curl", pr, HM, pad_)
move("One Arm Dumbbell Preacher Curl", [preach(arm=(40, 4), arm2=(-10, 20)), preach(arm=(40, 124), arm2=(-10, 20))], [dumbbell()], pad_)
move("Cable Preacher Curl", pr, [rope(1.0, .12)], pad_)
machine = many(lever((.36, .72), hand(), .045, "front"), roller(hand(), .04, layer=GEAR))
move("Machine Preacher Curls | Machine Bicep Curl", pr, [machine], pad_)
laid = lambda t=52, hip=(-.16, .66), **k: Side(hip=hip, torso=t, foot=(-.55, .16), toes=-58, **k)
face_pad = many(line(plus((-.16, .66), plus(way(-38, .145), way(52, .02))), plus((-.16, .66), plus(way(-38, .145), way(52, .46))), width=.08), post(.16, .86, .04), post(.0, .6, .04))
spider = [laid(arm=(38, 6)), laid(arm=(42, 118))]
move("Spider Curl", spider, EZ, [face_pad])
move("Barbell Curls Lying Against An Incline", spider, B, [face_pad])
move("Dumbbell Prone Incline Curl", spider, DB, [face_pad])
move("Standing One-Arm Dumbbell Curl Over Incline Bench", [up(torso=80, arm=(42, 4), arm2=(20, 40)), up(torso=80, arm=(42, 124), arm2=(20, 40))], [dumbbell()], [line((.2, 1.24), (.48, .84), width=.08), post(.4, .93, .04)])
inc = lambda t=128, **k: Side(hip=(0, .5), torso=t, foot=(.44, A), **k)
hang_back = [inc(arm=(-38, 4)), inc(arm=(-32, 132))]
ramp = [slope(128)]
move("Incline Dumbbell Curl | Flexor Incline Dumbbell Curls | Incline Inner Biceps Curl", hang_back, DB, ramp)
move("Alternate Incline Dumbbell Curl", [inc(arm=(-38, 4), arm2=(-32, 132)), inc(arm=(-32, 132), arm2=(-38, 4))], DB, ramp)
move("Incline Hammer Curls", hang_back, HM, ramp)
tall_bench = [pad((-.68, .71), (.08, .71))]
move("Lying Supine Dumbbell Curl", [Side(hip=(0, .85), torso=180, leg=(20, 60), arm=(-60, 6)), Side(hip=(0, .85), torso=180, leg=(20, 60), arm=(-50, 128))], DB, tall_bench)
over_end = lambda **k: Side(hip=(0, .85), torso=0, leg=(4, 8, 40), **k)
move("Lying High Bench Barbell Curl", [over_end(arm=(88, 4)), over_end(arm=(88, 116))], B, [pad((-.5, .71), (.4, .71))])
on_floor = lambda **k: Side(hip=(0, .11), torso=180, foot=(.8, .1), toes=80, **k)
move("Lying Cable Curl", [on_floor(arm=(4, 8)), on_floor(arm=(8, 128))], [rope(1.1, .2)])
move("Lying Close-Grip Bar Curl On High Pulley", [flat(arm=(92, 0)), flat(arm=(92, 128))], [rope(-.35, 1.95, tower=False)], [bench, line((-1.25, 1.98), (-.3, 1.98), width=.06), post(-1.25, 1.98, .07)])
conc = lambda e, **k: sit(torso=56, hip=(0, .53), arm=(32, e), **{"arm2": (40, 60), **k})
move("Concentration Curls", [conc(4), conc(122)], [dumbbell()], [stool])
move("Seated Close-Grip Concentration Barbell Curl", [conc(4, arm2=(32, 4)), conc(122, arm2=(32, 122))], EZ, [stool])
move("Standing Concentration Curl", [bent(22, arm=(66, 4), arm2=(40, 10)), bent(22, arm=(66, 122), arm2=(40, 10))], [dumbbell()])

# Triceps
CRUSH = lambda who, a, gear, props=(), e=112, **k: ([who(arm=(a, e), **k), who(arm=(a, 2), **k)], gear, props)
move("EZ-Bar Skullcrusher | Lying Triceps Press", *CRUSH(flat, 98, EZ, [bench]))
move("Lying Close-Grip Barbell Triceps Extension Behind The Head", *CRUSH(flat, 122, B, [bench], 104))
move("Lying Close-Grip Barbell Triceps Press To Chin", *CRUSH(flat, 86, B, [bench], 120))
move("Lying Dumbbell Tricep Extension", *CRUSH(flat, 98, HM, [bench]))
move("Dumbbell Tricep Extension -Pronated Grip", *CRUSH(flat, 98, DB, [bench]))
move("Band Skull Crusher", *CRUSH(flat, 98, [band(-.8, .3)], [bench, post(-.82, .5)]))
move("Cable Lying Triceps Extension", *CRUSH(flat, 100, [rope(-1.25, .3)], [bench]))
single_ = dict(arm2=(20, 8))
move("One Arm Pronated Dumbbell Triceps Extension | One Arm Supinated Dumbbell Triceps Extension", *CRUSH(flat, 98, [dumbbell()], [bench], **single_))
move("Decline EZ Bar Triceps Extension", *CRUSH(decline, 78, EZ, [down_bench]))
move("Decline Dumbbell Triceps Extension", *CRUSH(decline, 78, HM, [down_bench]))
move("Incline Barbell Triceps Extension", *CRUSH(incline, 146, B, [slope()], 104))
move("Cable Incline Triceps Extension", *CRUSH(incline, 146, [rope(-1.2, .3)], [slope()], 104))
move("Tate Press", [front_flat(arm=(150, 205, .9, 1)), front_flat(arm=(172, 184))], [bell(0, turned=90), bell(1, turned=90)], [end_of_bench])
UPSIDE = lambda who, gear, props=(), **k: ([who(arm=(170, 128), **k), who(arm=(174, 4), **k)], gear, props)
move("Standing Overhead Barbell Triceps Extension", *UPSIDE(up, B))
move("Standing Dumbbell Triceps Extension", *UPSIDE(up, [along(0, .1)]))
move("Seated Triceps Press", *UPSIDE(sit, [along(0, .1)], [backrest]))
move("Kettlebell Overhead Triceps Extension", *UPSIDE(up, [kettlebell(0, "arm")]))
move("Standing One-Arm Dumbbell Triceps Extension", *UPSIDE(up, [dumbbell()], arm2=(20, 60)))
move("Dumbbell One-Arm Triceps Extension", *UPSIDE(sit, [dumbbell()], [backrest], arm2=(20, 60)))
move("Standing Towel Triceps Extension", *UPSIDE(up, [between_places(hand(), lambda f: plus(hand()(f), (-.08, -.34)), .05), shape("behind", "line", .09, lambda f: [plus(hand()(f), (-.08, -.34)), (-.42, 1.0)], layer="far")]))
move("Speed Band Overhead Triceps", *UPSIDE(up, [band(-.06, .03, stage="middle")]))
step_ = lambda **k: Side(hip=(0, .84), torso=72, foot=(.3, A), foot2=(-.32, A + .06), toes2=-35, **k)
forward = lambda gear, **k: ([step_(arm=(140, 128), **k), step_(arm=(140, 4), **k)], gear)
move("Cable Rope Overhead Triceps Extension", *forward([rope(-.75, 1.85)]))
move("Triceps Overhead Extension with Rope", *forward([rope(-.75, .3)]))
move("Low Cable Triceps Extension", *UPSIDE(up, [rope(-.62, .12)]))
move("Standing Low-Pulley One-Arm Triceps Extension", *UPSIDE(up, [rope(-.62, .12)], arm2=(20, 60)))
on_knees = lambda **k: Side(hip=(0, .48), torso=60, foot=(-.42, .06), toes=186, **k)
move("Kneeling Cable Triceps Extension", [on_knees(arm=(140, 126)), on_knees(arm=(140, 4))], [rope(-.8, 1.3)], [box(.4, .75, .5)])
move("Chain Handle Extension", *UPSIDE(up, [shape("front", "line", .035, lambda f: [hand()(f), (hand()(f)[0], .05)])]))
heavy = many(line((-1.6, .06), (-1.15, .06), width=.07), line((-1.38, .1), (-1.38, .32), width=.12))
move("Sled Overhead Triceps Extension", *forward([shape("front", "line", .03, lambda f: [(-1.15, .08), hand()(f)])]), [heavy])
ropes = rope(.42, 1.95)
down = [up(torso=84, arm=(2, 104)), up(torso=84, arm=(4, 2))]
move("Triceps Pushdown | Triceps Pushdown - Rope Attachment | Triceps Pushdown - V-Bar Attachment | Reverse Grip Triceps Pushdown", down, [ropes])
move("Cable One Arm Tricep Extension", [up(torso=84, arm=(2, 104), **alone), up(torso=84, arm=(4, 2), **alone)], [ropes])
move("Machine Triceps Extension", [preach(arm=(46, 118)), preach(arm=(46, 4))], [machine], pad_)
back_kick = [bent(18, arm=(-4, 88)), bent(18, arm=(-6, 6))]
move("Standing Bent-Over Two-Arm Dumbbell Triceps Extension", back_kick, HM)
move("Standing Bent-Over One-Arm Dumbbell Triceps Extension", [bent(18, arm=(-4, 88), arm2=(50, 10)), bent(18, arm=(-6, 6), arm2=(50, 10))], [hammer()])
at_bench = lambda **k: Side(hip=(0, .91), torso=8, foot=(-.02, A), foot2=(-.42, .5), toes2=186, hand2=(.53, .47), **k)
move("Tricep Dumbbell Kickback", [at_bench(arm=(-2, 88)), at_bench(arm=(-4, 6))], [hammer()], [pad((-.5, .41), (.68, .41))])
fold = lambda e, **k: sit(torso=26, arm=(-4, e), **k)
move("Seated Bent-Over Two-Arm Dumbbell Triceps Extension", [fold(84), fold(6)], HM, [stool])
move("Seated Bent-Over One-Arm Dumbbell Triceps Extension", [fold(84, arm2=(50, 40)), fold(6, arm2=(50, 40))], [hammer()], [stool])
rail = (1.0, .86)
move("Body Tricep Press", [Side(hip=plus((0, .175), way(33, .846)), torso=33, foot=(0, .175), toes=-60, hand=rail), Side(hip=plus((0, .175), way(48, .846)), torso=48, foot=(0, .175), toes=-60, hand=rail)], [shape("front", "dot", .04, lambda f: [rail])], [post(1.0, 1.5, .035)])
move("Body-Up", [plank(9.5, None, arm=(78, 96)), plank(18.2, (1.3, .045))])

# Raises
S = [bell(0, flat=False), bell(1, flat=False)]
SIDE_DOWN, SIDE_UP = (7, 5), (90, 92)
lateral = [front(arm=SIDE_DOWN), front(arm=SIDE_UP)]
move("Side Lateral Raise", lateral, S)
move("Power Partials", [front(arm=SIDE_DOWN), front(arm=(40, 42))], S)
move("Seated Side Lateral Raise", [front_sit(arm=(12, 10)), front_sit(arm=SIDE_UP)], S, fseat)
rest = dict(arm2=(30, -28, .9, .9))
move("One-Arm Side Laterals", [front(arm=SIDE_DOWN, **rest), front(arm=SIDE_UP, **rest)], S[:1])
move("Iron Cross", [front(arm=(168, 172)), front(arm=SIDE_UP)], S)
move("Lateral Raise - With Bands", lateral, [shape("middle", "line", .03, lambda f, n=n, x=x: [(x, .04), f.arms[n][2]]) for n, x in ((0, .12), (1, -.12))])
crossed = shape("middle", "line", .018, lambda f: [(-.85, .12), f.arms[0][2]])
move("Standing Low-Pulley Deltoid Raise", [front(arm=(-8, -14), **rest), front(arm=SIDE_UP, **rest)], [crossed, S[0]], [column(-.85, .12)])
move("Cable Seated Lateral Raise", [front_sit(arm=(12, 10)), front_sit(arm=SIDE_UP)], [shape("middle", "line", .018, lambda f: [(-.85, .12), f.arms[0][2]]), shape("middle", "line", .018, lambda f: [(.85, .12), f.arms[1][2]]), *S], [*fseat, dot(.85, .12, .05), dot(-.85, .12, .05)])
move("Dumbbell Scaption", [front(arm=(9, 7)), front(arm=(84, 86, .85, .85))], S)
move("Dumbbell Raise", [front(arm=(2, 0)), front(arm=(72, -10, .95, .9))], S)
FWD_DOWN, FWD_UP = dict(arm=(6, 4)), dict(arm=(88, 4))
raise_ = [up(**FWD_DOWN), up(**FWD_UP)]
move("Front Two-Dumbbell Raise", raise_, DB)
move("Front Dumbbell Raise | Alternating Deltoid Raise", [up(arm=(6, 4), arm2=(88, 4)), up(arm=(88, 4), arm2=(6, 4))], DB)
move("Single Dumbbell Raise", raise_, [hammer()])
move("Front Plate Raise", raise_, [disc(.15)])
through = rope(-.6, .12)
move("Front Cable Raise", raise_, [through])
move("Standing Front Barbell Raise Over Head", [up(**FWD_DOWN), up(arm=(172, 4))], B)
move("Standing Dumbbell Straight-Arm Front Delt Raise Above Head", [up(**FWD_DOWN), up(arm=(172, 4))], DB)
move("Side Laterals to Front Raise", [front(arm=SIDE_DOWN), front(arm=SIDE_UP), front(arm=(80, 80, .25, .25)), front(arm=SIDE_DOWN)], S)
lie_front = [inc(134, arm=(-6, 4)), inc(134, arm=(88, 4))]
hill = [slope(134)]
move("Front Incline Dumbbell Raise", lie_front, DB, hill)
move("Barbell Incline Shoulder Raise | Smith Incline Shoulder Raise", [incline(arm=(126, 0), shrug=-.02), Side(hip=(0, .5), torso=142, curl=4, foot=(.44, A), arm=(126, 0), shrug=.05)], [barbell()], [slope()])
move("Dumbbell Incline Shoulder Raise", [incline(arm=(126, 0), shrug=-.02), Side(hip=(0, .5), torso=142, curl=4, foot=(.44, A), arm=(126, 0), shrug=.05)], DB, [slope()])
move("Straight Raises on Incline Bench", [laid(arm=(38, 4)), laid(arm=(128, 4))], B, [face_pad])
def wheel(d, now):
    """A plate that is turned like the wheel of a car."""
    n = len(d.frames) - 1
    if now == "front":
        d.add(GEAR, "ring", .17, "", lambda f, i: [mix(f.arms[0][2], f.arms[1][2], .5)])
        d.add(GEAR, "line", .035, "", lambda f, i: [plus(mix(f.arms[0][2], f.arms[1][2], .5), way(70 - 140 * i / n, -.17)), plus(mix(f.arms[0][2], f.arms[1][2], .5), way(70 - 140 * i / n, .17))])


move("Car Drivers", [Front(arm=((.2, 1.26), (.16, 1.22 + s * .06)), arm2=((.2, 1.26), (.16, 1.22 - s * .06)), hip=(0, .925)) for s in (1, -1)], [wheel])

# Bent over, seen from the front
BOW = dict(hip=(0, .9), size=.34)
open_ = [front(**BOW, arm=(2, 0)), front(**BOW, arm=(88, 92))]
move("Reverse Flyes | Reverse Flyes With External Rotation", open_, S)
move("Bent Over Dumbbell Rear Delt Raise With Head On Bench", open_, S, [line((-.24, .98), (.24, .98), width=.1)])
low_bow = dict(hip=(0, .56), size=.34, leg=((.17, .5), (.18, A)))
move("Seated Bent-Over Rear Delt Raise", [front(**low_bow, arm=(8, -28, .8, .8)), front(**low_bow, arm=(88, 92))], S, fseat)
move("Bent Over Low-Pulley Side Lateral", [front(**BOW, arm=(-6, -14), arm2=(10, -8, .8, .8)), front(**BOW, arm=(88, 92), arm2=(10, -8, .8, .8))], [crossed, S[0]], [column(-.85, .12)])
high_end = [line((-.12, .7), (.12, .7), width=.09), post(0, .68, .06)]
lay = lambda **k: Front(hip=(0, .82), size=.3, leg=((.13, .76), (.16, .7)), **k)
move("Lying Rear Delt Raise | Dumbbell Lying Rear Lateral Raise", [lay(arm=(2, 0)), lay(arm=(88, 92))], S, high_end)
move("Dumbbell Lying One-Arm Rear Lateral Raise", [lay(arm=(2, 0), arm2=(20, -20, .8, .8)), lay(arm=(88, 92), arm2=(20, -20, .8, .8))], S[:1], high_end)
move("Barbell Rear Delt Row", [bent(20, arm=(70, 0)), bent(20, arm=(-22, 92), flare=.55)], [barbell()])
stretch_band = shape("middle", "line", .035, lambda f: [f.arms[0][2], f.arms[1][2]])
level = lambda a, b: Front(arm=((a * .55 + .165 * .45, 1.38), (a, 1.36)), hip=(0, .925))
move("Band Pull Apart", [level(.24, 0), level(.74, 0)], [stretch_band])
move("Back Flyes - With Bands", [level(.2, 0), level(.74, 0)], [shape("middle", "line", .03, lambda f, n=n: [(0, 1.32), f.arms[n][2]]) for n in (0, 1)], [post(0, 1.6, .06)])
move("Cable Rear Delt Fly", [Front(arm=((.1, 1.5), (-.06, 1.6)), hip=(0, .925)), front(arm=(92, 94))], [shape("middle", "line", .018, lambda f: [(-1.05, 1.62), f.arms[0][2]]), shape("middle", "line", .018, lambda f: [(1.05, 1.62), f.arms[1][2]]), *S], towers)
move("Sled Reverse Flye", [front(arm=(16, -20, .5, .4)), front(arm=(86, 88))], [shape("middle", "line", .03, lambda f, n=n: [(0, .25), f.arms[n][2]]) for n in (0, 1)], [line((-.22, .07), (.22, .07), width=.08), line((0, .1), (0, .3), width=.14)])
pec = [line((-.22, .42), (.22, .42), width=.09), post(0, .4, .08), line((0, .6), (0, 1.75), width=.26)]
arms_of = many(*[shape("behind", "line", .05, lambda f, n=n, s=s: [(s * .2, 1.82), plus(f.arms[n][2], (0, .06))], layer=PROP) for n, s in ((0, 1), (1, -1))])
wide_, together = front_sit(arm=(84, 96)), Front(hip=(0, .53), leg=((.17, .5), (.18, A)), arm=((.18, .93), (.06, 1.02)))
move("Reverse Machine Flyes", [together, wide_], [arms_of, *S], pec)
move("Butterfly", [wide_, together], [arms_of, *S], pec)
move("Face Pull", [up(torso=94, arm=(92, 0)), up(torso=96, arm=(74, 118), flare=.75)], [rope(1.0, 1.55)])
move("Low Pulley Row To Neck", [Side(hip=(0, .34), torso=88, foot=(.74, .33), toes=78, arm=(66, 0)), Side(hip=(0, .34), torso=94, foot=(.74, .33), toes=78, arm=(70, 122), flare=.75)], [rope(1.17, .5, tower=False)], [line((-.3, .22), (.22, .22), width=.09), post(-.1, .2, .06), line((.86, .18), (.93, .5), width=.06), post(1.2, 1.3, .07), line((-.1, .05), (1.2, .05), width=.05)])
move("Cable Rope Rear-Delt Rows", [Side(hip=(0, .34), torso=88, foot=(.74, .33), toes=78, arm=(76, 0)), Side(hip=(0, .34), torso=94, foot=(.74, .33), toes=78, arm=(56, 116), flare=.75)], [rope(1.17, .85, tower=False)], [line((-.3, .22), (.22, .22), width=.09), post(-.1, .2, .06), line((.86, .18), (.93, .5), width=.06), post(1.2, 1.3, .07), line((-.1, .05), (1.2, .05), width=.05)])

# Turning the upper arm
IN, MID, OUT = (3, -84, 1, .92), (3, -20, 1, .22), (3, 84, 1, .92)
turn = lambda order: [front(arm=a, **rest) for a in order]
pull_from = lambda x, w: shape("middle", "line", w, lambda f: [(x, 1.12), f.arms[0][2]])
move("External Rotation with Band", turn((IN, MID, OUT)), [pull_from(-.9, .03)], [post(-.92, 1.4)])
move("Internal Rotation with Band", turn((OUT, MID, IN)), [pull_from(.95, .03)], [post(.97, 1.4)])
move("External Rotation with Cable", turn((IN, MID, OUT)), [pull_from(-.9, .018), S[0]], [column(-.9, 1.12)])
move("Cable Internal Rotation", turn((OUT, MID, IN)), [pull_from(1.0, .018), S[0]], [column(1.0, 1.12)])
side_lie = lambda arm, **k: Front(hip=(0, .6), turn=90, arm=arm, arm2=(150, 190), leg=(-4, -3), **k)
flat_side = [line((-.8, .4), (.5, .4), width=.09), post(-.6, .4), post(.3, .4)]
move("External Rotation", [side_lie(a) for a in (IN, MID, OUT)], [cross_bell(0)], flat_side)
move("Lying One-Arm Lateral Raise", [side_lie((4, 2)), side_lie((86, 88))], [bell(0, flat=False)], flat_side)
tilted = lambda arm: Front(hip=(0, .88), lean=138, tilt=-6, arm=arm, arm2=(120, 170, .8, .8), leg=(8, 2))
move("One-Arm Incline Lateral Raise", [tilted((-20, -22)), tilted((84, 86))], [bell(0, flat=False)], [line((-.22, .82), (-.62, 1.2), width=.09), post(-.5, 1.08), post(-.26, .84)])

# Flyes
OPEN, SHUT = (82, 104), (170, 190)
fly = [front_flat(arm=OPEN), front_flat(arm=SHUT)]
E = [end_of_bench]
move("Dumbbell Flyes", fly, S, E)
move("One-Arm Flat Bench Dumbbell Flye", [front_flat(arm=OPEN, arm2=(40, -20, .8, .8)), front_flat(arm=SHUT, arm2=(40, -20, .8, .8))], S[:1], E)
floor_wires = [shape("middle", "line", .018, lambda f: [(1.05, .12), f.arms[0][2]]), shape("middle", "line", .018, lambda f: [(-1.05, .12), f.arms[1][2]]), *S]
move("Flat Bench Cable Flyes", fly, floor_wires, [*E, *towers])
steep = lambda **k: Front(hip=(0, .5), size=.62, leg=((.2, .48), (.24, A)), **k)
slope_front = [line((0, .5), (0, 1.0), width=.3), line((-.15, .4), (.15, .4), width=.09), post(0, .4, .06)]
fly_up = [steep(arm=OPEN), steep(arm=SHUT)]
move("Incline Dumbbell Flyes | Incline Dumbbell Flyes - With A Twist", fly_up, S, slope_front)
move("Incline Cable Flye", fly_up, floor_wires, [*slope_front, *towers])
sunk = lambda **k: Front(hip=(0, .56), size=.2, leg=((.13, .66), (.16, .42)), **k)
move("Decline Dumbbell Flyes", [sunk(arm=OPEN), sunk(arm=SHUT)], S, [line((-.1, .4), (.1, .4), width=.09), post(0, .4, .06), line((-.22, .4), (.22, .4), width=.06)])
top_view = [line((0, -.05), (0, .62), width=.3)]
above = lambda arm: Front(hip=(0, 0), arm=arm, leg=(6, 4, .75, .4))
move("Around The Worlds", [above((10, 8)), above((90, 92)), above((168, 172))], [bell(0), bell(1)], top_view, floor=False)
cross_low = [front(arm=(118, 112)), front(arm=(14, -26, .9, .85))]
wires = [shape("middle", "line", .018, lambda f: [(1.05, 1.9), f.arms[0][2]]), shape("middle", "line", .018, lambda f: [(-1.05, 1.9), f.arms[1][2]]), *S]
move("Cable Crossover", cross_low, wires, towers)
move("Cable Iron Cross", [front(arm=(128, 124)), front(arm=(10, 6))], wires, towers)
move("Single-Arm Cable Crossover", [front(arm=(118, 112), **rest), front(arm=(14, -26, .9, .85), **rest)], [wires[0], S[0]], towers[:1])
move("Low Cable Crossover", [front(arm=(38, 34)), Front(hip=(0, .925), arm=((.24, 1.24), (.08, 1.42)))], floor_wires, towers)
move("Cross Over - With Bands", [front(arm=(96, 92)), Front(hip=(0, .925), arm=((.26, 1.22), (.05, 1.24)))], [shape("middle", "line", .03, lambda f: [(1.05, 1.4), f.arms[0][2]]), shape("middle", "line", .03, lambda f: [(-1.05, 1.4), f.arms[1][2]])], [post(1.08, 1.7), post(-1.08, 1.7)])
prone_front = lambda h, arm, **k: Front(hip=(0, h), size=.36, leg=((.1, h - .1), (.12, .16)), arm=arm, **k)
move("Bodyweight Flyes", [prone_front(.46, ((.17, .33), (.18, .14))), prone_front(.24, ((.42, .3), (.66, .14)))], [shape("front", "ring", .11, lambda f, n=n: [plus(f.arms[n][2], (0, -.02))]) for n in (0, 1)])
move("Isometric Wipers", [Front(hip=(x, .3), size=.36, leg=((.1 , .2), (.12, .1)), arm=a, arm2=b) for x, a, b in ((.2, ((.38, .28), (.26, .05)), ((.42, .3), (.66, .05))), (-.2, ((.42, .3), (.66, .05)), ((.38, .28), (.26, .05))))])


# Wrists
def wrist(a, b, what="bar", n=0):
    """A hand that bends at the wrist, from one angle to the other."""
    def draw(d, now):
        if now != "front":
            return
        last = max(len(d.frames) - 1, 1)
        end = lambda f, i: plus(hand(n)(f), way(mix(a, b, i / last), .1))
        d.add("body", "line", .07, "hand", lambda f, i: [hand(n)(f), end(f, i)])
        if what == "bar":
            d.add(GEAR, "ring", .12, "", lambda f, i: [end(f, i)])
            d.add(GEAR, "dot", .035, "", lambda f, i: [end(f, i)])
        elif what == "bell":
            d.add(GEAR, "dot", .068, "", lambda f, i: [end(f, i)])
            d.add("gap", "dot", .024, "", lambda f, i: [end(f, i)])
        elif what == "cable":
            d.add(GEAR, "line", .018, "", lambda f, i: [(1.25, .12), end(f, i)])
            d.add(GEAR, "dot", .04, "", lambda f, i: [end(f, i)])
    return draw


PALM_UP, PALM_DOWN = (-52, 58), (-58, 42)
on_thighs = lambda **k: sit(torso=62, arm=(33, 86), **k)
two_of = lambda pose: [pose, pose]
seat_w = [stool]
move("Seated Palm-Up Barbell Wrist Curl", two_of(on_thighs()), [wrist(*PALM_UP)], seat_w)
move("Seated Palms-Down Barbell Wrist Curl", two_of(on_thighs()), [wrist(*PALM_DOWN)], seat_w)
move("Finger Curls", two_of(on_thighs()), [wrist(-80, 40)], seat_w)
move("Seated Dumbbell Palms-Up Wrist Curl", two_of(on_thighs()), [wrist(*PALM_UP, "bell")], seat_w)
move("Seated Dumbbell Palms-Down Wrist Curl", two_of(on_thighs()), [wrist(*PALM_DOWN, "bell")], seat_w)
free = dict(arm2=(20, 30))
move("Seated One-Arm Dumbbell Palms-Up Wrist Curl", two_of(on_thighs(**free)), [wrist(*PALM_UP, "bell")], seat_w)
move("Seated One-Arm Dumbbell Palms-Down Wrist Curl", two_of(on_thighs(**free)), [wrist(*PALM_DOWN, "bell")], seat_w)
move("Seated Two-Arm Palms-Up Low-Pulley Wrist Curl | Cable Wrist Curl", two_of(on_thighs()), [wrist(*PALM_UP, "cable")], [*seat_w, column(1.25, .12, 1.4)])
kneeling = Side(hip=(-.2, .47), torso=72, foot=(-.62, .06), toes=186, hand=(.36, .56))
over_bench = [pad((.08, .44), (.34, .44))]
move("Palms-Up Barbell Wrist Curl Over A Bench", two_of(kneeling), [wrist(*PALM_UP)], over_bench)
move("Palms-Down Wrist Curl Over A Bench", two_of(kneeling), [wrist(*PALM_DOWN)], over_bench)
move("Palms-Up Dumbbell Wrist Curl Over A Bench", two_of(kneeling), [wrist(*PALM_UP, "bell")], over_bench)
move("Palms-Down Dumbbell Wrist Curl Over A Bench", two_of(kneeling), [wrist(*PALM_DOWN, "bell")], over_bench)
move("Standing Palms-Up Barbell Behind The Back Wrist Curl", two_of(up(arm=(-24, 4))), [wrist(-96, -176)])
move("Wrist Rotations with Straight Bar", two_of(up(arm=(4, 84))), [wrist(-48, 48)])


def rolling(d, now):
    n = len(d.frames) - 1
    if now == "front":
        d.add(GEAR, "line", .025, "", lambda f, i: [hand()(f), plus(hand()(f), (0, -1.05 + .85 * i / n))])
        d.add(GEAR, "line", .2, "", lambda f, i: [plus(hand()(f), (0, -1.1 + .85 * i / n)), plus(hand()(f), (0, -1.12 + .85 * i / n))])
        d.add(GEAR, "dot", .045, "", lambda f, i: [hand()(f)])


move("Wrist Roller", two_of(up(arm=(86, 4))), [rolling])
pinch = many(*[shape("front", "line", .05, lambda f, n=n, s=s: [plus(f.arms[n][2], (0, -.01)), plus(f.arms[n][2], (0, -.34))]) for n, s in ((0, 1), (1, -1))])
move("Plate Pinch", [front(arm=(9, 6)), front(arm=(9, 6), shrug=.008)], [pinch])
move("Standing Olympic Plate Hand Squeeze", [up(arm=(4, 4)), up(arm=(4, 8))], [shape("front", "ring", .2, lambda f: [plus(hand()(f), (0, -.2))]), shape("front", "dot", .04, lambda f: [plus(hand()(f), (0, -.2))])])


def rolled(a, b):
    def draw(d, now):
        n = max(len(d.frames) - 1, 1)
        if now == "front":
            end = lambda i, s: way(mix(a, b, i / n), s * .1)
            d.add(GEAR, "line", .038, "", lambda f, i: [plus(f.arms[0][2], end(i, -1)), plus(f.arms[0][2], end(i, 1))])
            for s in (-1, 1):
                d.add(GEAR, "dot", .045, "", lambda f, i, s=s: [plus(f.arms[0][2], end(i, s))])
    return draw


move("Dumbbell Lying Supination", two_of(side_lie(IN)), [rolled(90, 0)], flat_side)
move("Dumbbell Lying Pronation", two_of(side_lie(IN)), [rolled(0, 90)], flat_side)

# Neck
on_head = lambda angle: many(shape("front", "ring", .12, lambda f: [plus(f.skull, way(angle, .16))]), shape("front", "dot", .03, lambda f: [plus(f.skull, way(angle, .16))]))
past = [pad((-.5, .42), (.36, .42))]


def plate_on(side, **base):
    """The head moves against a plate that both hands hold on it."""
    def pose(h):
        f = Side(head=h, **base)
        place = plus(f.skull, way(f.torso - h + side * 90, .14))
        return Side(head=h, hand=place, flare=.7, **base)
    return pose, many(shape("front", "ring", .12, lambda f: [f.arms[0]["joints"][2]]), shape("front", "dot", .03, lambda f: [f.arms[0]["joints"][2]]))


pose, held_plate = plate_on(1, hip=(0, .56), torso=0, leg=(0, 0, 40))
move("Lying Face Down Plate Neck Resistance", [pose(40), pose(-20)], [held_plate], past)
pose, held_plate = plate_on(-1, hip=(0, .56), torso=180, foot=(.44, A))
move("Lying Face Up Plate Neck Resistance", [pose(-30), pose(30)], [held_plate], [pad((-.5, .42), (.08, .42))])
harness = many(shape("front", "line", .025, lambda f: [plus(f.skull, (.02, .02)), plus(f.skull, (.06, -.62))]), shape("front", "ring", .14, lambda f: [plus(f.skull, (.06, -.76))]), shape("front", "dot", .03, lambda f: [plus(f.skull, (.06, -.76))]))
move("Seated Head Harness Neck Resistance", [sit(torso=58, head=52, arm=(24, 40)), sit(torso=58, head=-14, arm=(24, 40))], [harness], [stool])
held_head = lambda h: Side(leg=(3, 6), head=h, hand=plus(up(head=h).skull, (.1, .03)))
move("Isometric Neck Exercise - Front And Back", [held_head(-4), held_head(10)])
sided = lambda t: Front(tilt=t, arm=((.42, 1.5), (.115 + .004 * t, 1.66)), arm2=(8, 4), hip=(0, .925))
move("Isometric Neck Exercise - Sides", [sided(-4), sided(10)])
