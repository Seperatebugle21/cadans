"""Curls, triceps, raises, shrugs, turning the upper arm, flyes, wrists and neck that we added ourselves."""
from figure import ANKLE as A, Front, Side, mix, plus, way
from gear import *
from stances import *
from moves_arms import *  # after the general ones, because some names mean something else there
from register import like, own, tempo
from stances import kneel, split_stand

ALONE = dict(arm2=(10, 20))
KB = [two(kettlebell, to="arm")]
KETTLE = [kettlebell(0, "arm")]
RING = [disc(.13)]
BAND = [band(.02, .03), roller(hand(), .035, layer=GEAR)]
one_way = lambda a, b, who=up, **k: [who(**a, **k), who(**b, **k)]

# Curls that stand
own("bb iso i bi fo", "Barbell Cheat Curl", [up(torso=80, arm=(12, 6)), up(torso=94, arm=(8, 136))], B)
own("bb iso i bi fo", "Strict Barbell Curl | Barbell Curl against a Wall", one_way(HELD, CURLED), B, [wall(-.13)])
own("bb iso i bi fo", "Barbell 21s Curl", [up(**HELD), up(arm=(6, 84)), up(**HELD), up(arm=(6, 84)), up(**CURLED), up(arm=(6, 84)), up(**CURLED), up(**HELD)], B, loop=True)
own("bb iso i bi fo", "Paused Barbell Curl", [up(**HELD), up(arm=(6, 84)), up(**CURLED)], B)
tempo("Paused Barbell Curl", .7, rest=.8)
own("bb iso i bi fo", "Eccentric Barbell Curl", curl, B)
tempo("Eccentric Barbell Curl", 2.4, rest=.3)
own("bb iso b bi fo", "Seated Barbell Curl", [sit(arm=(8, 76)), sit(**CURLED)], B, [backrest])
own("bb iso b bi fo", "Fat-Grip Barbell Curl | Axle Bar Curl", curl, [shape("front", "dot", .055, lambda f: [hand()(f)]), shape("behind", "ring", .15, lambda f: [hand()(f)])])
own("bb iso b fo,bi -", "Reverse EZ-Bar Curl", curl, EZ)
own("bb iso b bi fo", "Wide-Grip EZ-Bar Curl", curl, EZ)
own("bb iso b bi fo", "Seated EZ-Bar Curl", [sit(arm=(8, 76)), sit(**CURLED)], EZ, [backrest])
own("bb iso i bi fo", "EZ-Bar Drag Curl", [up(**HELD), up(arm=(-46, 128))], EZ)
own("bb iso b bi fo", "Swiss Bar Hammer Curl", curl, [many(barbell(.13), hammer())])
own("bb iso b bi fo", "Landmine Curl", [up(torso=84, arm=(24, 6), arm2=(20, 40)), up(torso=84, arm=(24, 116), arm2=(20, 40))], [many(shape("front", "line", .04, lambda f: [(1.3, .05), hand()(f)]), shape("front", "ring", .13, lambda f: [plus(hand()(f), (.07, -.03))]))])
own("db iso b bi fo", "Dumbbell Drag Curl", [up(**HELD), up(arm=(-46, 128))], DB)
own("db iso b bi fo", "Dumbbell Waiter Curl", [up(arm=(6, 24)), up(arm=(10, 132))], [upright()])
own("db iso b bi fo", "One-Arm Dumbbell Curl", one_way(HELD, CURLED, **ALONE), [dumbbell()])
own("db iso b bi,fo -", "One-Arm Hammer Curl", one_way(HELD, CURLED, **ALONE), [hammer()])
own("db iso b bi,fo -", "Seated Hammer Curl", sits, HM, [backrest])
own("db iso b bi fo", "Seated Alternating Dumbbell Curl", [sit(arm=(2, 8), arm2=(8, 136)), sit(arm=(8, 136), arm2=(2, 8))], DB, [backrest])
own("db iso b bi,fo -", "Seated Alternating Hammer Curl", [sit(arm=(2, 8), arm2=(8, 136)), sit(arm=(8, 136), arm2=(2, 8))], HM, [backrest])
own("db iso i bi fo", "Dumbbell Curl with Static Hold", [up(arm=(2, 8), arm2=(6, 84)), up(arm=(8, 136), arm2=(6, 84))], DB)
own("db iso i bi fo 20", "Dumbbell Curl Hold", [up(arm=(6, 84)), up(arm=(6, 82))], DB)
own("db iso i bi,fo -", "Seated Zottman Curl", sits, [many(dumbbell(1), dumbbell(0))], [backrest])
own("db iso i bi,fo -", "Incline Zottman Curl", hang_back, [many(dumbbell(1), dumbbell(0))], ramp)
own("db iso b bi fo", "Fat-Grip Dumbbell Curl", curl, [many(two(dumbbell), roller(hand(), .05, layer=GEAR))])
own("db iso b bi,fo -", "Spider Hammer Curl", spider, HM, [face_pad])
own("db iso b bi fo", "One-Arm Spider Curl", [laid(arm=(38, 6), arm2=(60, 60)), laid(arm=(42, 118), arm2=(60, 60))], [dumbbell()], [face_pad])
own("db iso i bi fo", "Incline Dumbbell Curl from the Side", [Front(hip=(0, .5), size=.66, leg=((.2, .48), (.24, A)), arm=a) for a in ((26, 28), (30, 170, 1, .9))], [bell(0), bell(1)], slope_front)
own("db iso b fo,bi -", "Reverse Dumbbell Preacher Curl", pr, DB, pad_)
own("db iso b bi fo", "Kneeling Dumbbell Curl", one_way(HELD, CURLED, kneel), DB)
own("db pv b bi,sh tr", "Dumbbell Curl and Press", [up(**HELD), up(**CURLED), up(arm=(174, 0))], DB)
own("db pv b bi,sh tr,fo", "Hammer Curl and Press", [up(**HELD), up(**CURLED), up(arm=(174, 0))], HM)
own("db pv b sh,bi tr", "Seated Dumbbell Curl and Press", [sit(**HELD), sit(**CURLED), sit(arm=(174, 0))], DB, [backrest])
own("db lu i qu,bi gl,ha", "Dumbbell Lunge with Curl", [up(**HELD), Side(hip=(.12, .5), torso=86, foot=(.5, A), foot2=(-.36, A + .1), toes2=-52, **HELD), Side(hip=(.12, .5), torso=86, foot=(.5, A), foot2=(-.36, A + .1), toes2=-52, **CURLED)], HM)
own("db sq b qu,bi gl,ha", "Dumbbell Squat with Curl", [low(66, (-.24, .55), arm=(2, 2)), up(**HELD), up(**CURLED)], HM)
own("kb iso b bi fo", "Kettlebell Curl", curl, KB)
own("kb iso b bi,fo -", "Kettlebell Hammer Curl", curl, [two(kettlebell)])
own("kb iso b bi fo", "One-Arm Kettlebell Curl", one_way(HELD, CURLED, **ALONE), KETTLE)
own("kb iso b bi fo", "Two-Hand Kettlebell Curl", [up(arm=(6, 10)), up(arm=(10, 128))], [kettlebell(0)])
own("kb iso b bi fo", "Kettlebell Concentration Curl", [conc(4), conc(122)], KETTLE, [stool])
own("kb iso b bi fo", "Kettlebell Preacher Curl", pr, KB, pad_)
own("kb iso a bi,fo sh", "Bottoms-Up Kettlebell Curl", [up(arm=(2, 60), arm2=(10, 20)), up(arm=(8, 132), arm2=(10, 20))], [kettlebell(0, (0, 1))])
own("ot iso b bi fo", "Plate Curl", curl, RING)
own("ot iso b bi,fo -", "Plate Hammer Curl", curl, [two(lambda n=0, stage=None: shape(stage or "front", "line", .05, lambda f: [plus(hand(n)(f), (0, .13)), plus(hand(n)(f), (0, -.13))]))])
own("ot iso b bi fo,ub", "Sandbag Curl", [up(arm=(8, 12)), up(arm=(14, 120))], [sandbag()])
own("ot iso b bi fo", "Medicine Ball Curl", [up(arm=(8, 12)), up(arm=(12, 124))], [med_ball()])
own("bw iso b bi fo", "Towel Curl with Own Leg", [Side(hip=(0, .925), foot2=(0, A), leg=(60, 90), arm=(30, 10), torso=74), Side(hip=(0, .925), foot2=(0, A), leg=(78, 90), arm=(12, 100), torso=94)], [shape("front", "line", .04, lambda f: [hand()(f), plus(f.legs[0]["joints"][1], (.02, -.06))])])

# Curls with a cable, a band or a machine
own("cb iso b bi fo", "One-Arm Cable Curl behind the Body | Bayesian Cable Curl", [split_stand(80, (.02, .86), arm=(-40, 6), **ALONE), split_stand(80, (.02, .86), arm=(-30, 128), **ALONE)], [rope(-.95, .12)])
own("cb iso b bi,fo -", "One-Arm Cable Hammer Curl", one_way(HELD, CURLED, **ALONE), [near_floor])
own("cb iso b fo,bi -", "One-Arm Reverse Cable Curl", one_way(HELD, CURLED, **ALONE), [near_floor])
own("cb iso b bi fo", "Cable Drag Curl", [up(**HELD), up(arm=(-46, 128))], [near_floor])
own("cb iso b bi fo", "Wide-Grip Cable Curl | Close-Grip Cable Curl", curl, [near_floor])
own("cb iso b bi fo", "Seated Cable Curl", sits, [rope(.8, .12)], [backrest])
own("cb iso b bi fo", "Kneeling Cable Curl", one_way(HELD, CURLED, kneel), [rope(.62, .12)])
own("cb iso i bi fo", "Cable Spider Curl", spider, [rope(.75, .12)], [face_pad])
own("cb iso b bi fo", "Cable Concentration Curl", [conc(4), conc(122)], [rope(.95, .12)], [stool])
own("cb iso b bi fo", "Incline Cable Curl", hang_back, [rope(-1.15, .12)], ramp)
own("cb iso b bi fo", "One-Arm Cable Preacher Curl", [preach(arm=(40, 4), arm2=(-10, 20)), preach(arm=(40, 124), arm2=(-10, 20))], [rope(1.0, .12)], pad_)
own("cb iso b bi fo", "One-Arm High Cable Curl", [front(arm=(92, 94), **rest), front(arm=(94, 232, 1, .95), **rest)], [sky[0], sky[2]], towers[:1])
own("cb iso i bi fo", "Cable Squat Curl", [low(66, (-.26, .5), arm=(74, 4)), low(66, (-.26, .5), arm=(74, 118))], [rope(.95, .12)])
own("cb iso b bi fo", "Cross-Body Cable Curl", [front(arm=(-6, -12), **rest), front(arm=(6, 160, 1, .9), **rest)], [shape("middle", "line", .018, lambda f: [(-.85, .12), f.arms[0][2]]), S[0]], [column(-.85, .12)])
own("bd iso b bi fo", "Band Curl", curl, BAND)
own("bd iso b fo,bi -", "Band Reverse Curl", curl, BAND)
own("bd iso b bi,fo -", "Band Hammer Curl", curl, BAND)
own("bd iso b bi fo", "One-Arm Band Curl", one_way(HELD, CURLED, **ALONE), BAND)
own("bd iso b bi fo", "Seated Band Curl", sits, [band(.36, .03), roller(hand(), .035, layer=GEAR)], [backrest])
own("bd iso b bi fo", "Band Concentration Curl", [conc(4), conc(122)], [band(.36, .03), roller(hand(), .035, layer=GEAR)], [stool])
own("bd iso b bi fo", "Band Preacher Curl", pr, [shape("front", "line", .03, lambda f: [(1.0, .12), hand()(f)]), roller(hand(), .035, layer=GEAR)], [*pad_, post(1.02, .4)])
own("bd iso b bi fo", "High Band Curl", [front(arm=(92, 94)), front(arm=(94, 232, 1, .95))], [shape("middle", "line", .03, lambda f, n=n, x=x: [(x, 1.62), f.arms[n][2]]) for n, x in ((0, 1.05), (1, -1.05))], [post(1.08, 1.75), post(-1.08, 1.75)])
own("mc iso b bi fo", "Smith Machine Drag Curl", [up(**HELD), up(arm=(-46, 128))], B, [post(.02, 2.0, .035)])
own("mc iso b bi fo", "One-Arm Machine Bicep Curl", [preach(arm=(40, 4), arm2=(-10, 20)), preach(arm=(40, 124), arm2=(-10, 20))], [machine], pad_)
own("mc iso b bi,fo -", "Machine Hammer Curl", pr, [machine], pad_)
hung_from = many(shape("front", "line", .028, lambda f: [(.55, 1.95), hand()(f)]), roller(hand(), .04, layer=GEAR))
leaning_back = lambda t, arm: Side(hip=plus((.36, .1), way(t, .83)), torso=t, foot=(.36, .1), toes=25, arm=arm)
own("ot iso i bi fo,ub", "Suspended Biceps Curl", [leaning_back(130, (84, 4)), leaning_back(116, (84, 112))], [hung_from], [line((.3, 1.95), (.8, 1.95))])
own("ot iso a bi fo,ub", "Ring Biceps Curl", [leaning_back(136, (84, 4)), leaning_back(120, (84, 112))], [hung_from], [line((.3, 1.95), (.8, 1.95))])

# Triceps, lying down
own("bb iso i tr -", "Barbell Skull Crusher", *CRUSH(flat, 98, B, [bench]))
own("bb iso i tr ch", "PJR Pullover", [flat(arm=(150, 100)), flat(arm=(96, 2))], EZ, [bench])
own("db iso i tr ch", "Dumbbell PJR Pullover", [flat(arm=(150, 100)), flat(arm=(96, 2))], [along(0, .1)], [bench])
own("db iso i tr -", "Rolling Dumbbell Triceps Extension", [flat(arm=(120, 118)), flat(arm=(70, 116)), flat(arm=(92, 2))], HM, [bench])
own("kb iso i tr -", "Kettlebell Skull Crusher", *CRUSH(flat, 98, KB, [bench]))
own("ot iso b tr -", "Plate Skull Crusher", *CRUSH(flat, 98, RING, [bench]))
laying = lambda **k: Side(**{**dict(hip=(0, .11), torso=180, foot=(.44, A)), **k})
for name, gear, code in (("Barbell", B, "bb"), ("EZ-Bar", EZ, "bb"), ("Dumbbell", HM, "db"), ("Kettlebell", KB, "kb")):
    own(f"{code} iso i tr -", f"{name} Floor Skull Crusher", *CRUSH(laying, 98, gear, [], 104))
own("bb iso i tr -", "Incline EZ-Bar Skull Crusher", *CRUSH(incline, 146, EZ, [slope()], 104))
own("db iso i tr -", "Incline Dumbbell Triceps Extension", *CRUSH(incline, 146, HM, [slope()], 104))
own("cb iso i tr -", "Decline Cable Triceps Extension", *CRUSH(decline, 78, [rope(-1.3, .2)], [down_bench]))
own("bb iso i tr ch", "California Press", [flat(arm=(60, 118)), flat(arm=(92, 0))], EZ, [bench])
own("db iso i tr -", "One-Arm Tate Press", [front_flat(arm=(150, 205, .9, 1), arm2=(40, -20, .8, .8)), front_flat(arm=(172, 184), arm2=(40, -20, .8, .8))], [bell(0, turned=90)], [end_of_bench])
own("db iso i tr -", "Incline Tate Press", [Front(hip=(0, .5), size=.62, leg=((.2, .48), (.24, A)), arm=a) for a in ((150, 205, .9, 1), (172, 184))], [bell(0, turned=90), bell(1, turned=90)], slope_front)
own("mc iso i tr -", "Smith Machine Skull Crusher", *CRUSH(flat, 98, B, [bench, post(-.2, 1.9, .035)]))
own("db iso i tr -", "Stability Ball Dumbbell Triceps Extension", *CRUSH(on_ball, 98, HM, [big_ball]))
own("bb iso i tr -", "Stability Ball Skull Crusher", *CRUSH(on_ball, 98, EZ, [big_ball]))

# Triceps, above the head
own("bb iso b tr -", "EZ-Bar Overhead Triceps Extension", *UPSIDE(up, EZ))
own("bb iso b tr -", "Seated EZ-Bar Overhead Triceps Extension | Seated Barbell Overhead Triceps Extension", *UPSIDE(sit, EZ, [backrest]))
own("db iso b tr -", "Double Dumbbell Overhead Triceps Extension", *UPSIDE(up, HM))
own("db iso b tr -", "Kneeling Dumbbell Overhead Triceps Extension", *UPSIDE(kneel, [along(0, .1)]))
own("kb iso b tr -", "One-Arm Kettlebell Overhead Triceps Extension", *UPSIDE(up, KETTLE, arm2=(20, 60)))
own("kb iso b tr -", "Seated Kettlebell Overhead Triceps Extension", *UPSIDE(sit, KETTLE, [backrest]))
own("ot iso b tr -", "Plate Overhead Triceps Extension", *UPSIDE(up, RING))
own("ot iso b tr -", "Medicine Ball Overhead Triceps Extension", *UPSIDE(up, [med_ball(off=.02)]))
under_feet = many(shape("behind", "line", .03, lambda f: [(-.06, .03), hand()(f)]), roller(hand(), .035, layer=GEAR))
own("bd iso b tr -", "Band Overhead Triceps Extension", *UPSIDE(up, [under_feet]))
own("bd iso b tr -", "One-Arm Band Overhead Triceps Extension", *UPSIDE(up, [under_feet], arm2=(20, 60)))
own("cb iso b tr -", "One-Arm Cable Overhead Triceps Extension", [step_(arm=(140, 128), arm2=(20, 60)), step_(arm=(140, 4), arm2=(20, 60))], [rope(-.75, 1.5)])
own("cb iso b tr -", "Seated Cable Overhead Triceps Extension", *UPSIDE(sit, [rope(-.8, .3)], [backrest]))
own("cb iso b tr -", "Kneeling Cable Overhead Triceps Extension", [Side(hip=(0, .48), torso=70, foot=(-.42, .06), toes=186, arm=(140, 126)), Side(hip=(0, .48), torso=70, foot=(-.42, .06), toes=186, arm=(140, 4))], [rope(-.8, 1.7)])
own("mc iso b tr -", "Machine Overhead Triceps Extension", *UPSIDE(sit, [many(lever((-.35, 1.3), hand(), .045, "behind"), roller(hand(), .04, layer=GEAR))], [backrest]))

# Triceps, pressing down and to the back
own("cb iso b tr -", "One-Arm Reverse-Grip Pushdown | One-Arm Rope Pushdown", [up(torso=84, arm=(2, 104), **ALONE), up(torso=84, arm=(4, 2), **ALONE)], [ropes])
own("cb iso b tr -", "Kneeling Triceps Pushdown", [kneel(84, arm=(2, 104)), kneel(84, arm=(4, 2))], [rope(.45, 1.95)])
own("cb iso b tr -", "Triceps Pushdown with Back to the Cable", [up(torso=80, arm=(2, 100)), up(torso=80, arm=(4, 2))], [rope(-.35, 1.95)])
own("cb iso b tr -", "Cross-Body Cable Triceps Extension", [front(arm=(10, -140, .9, .8), arm2=(10, -140, .9, .8)), front(arm=(24, 26))], [shape("middle", "line", .018, lambda f: [(-1.05, 1.62), f.arms[0][2]]), shape("middle", "line", .018, lambda f: [(1.05, 1.62), f.arms[1][2]]), *S], towers)
own("bd iso b tr -", "Band Triceps Pushdown", down, [band(.4, 1.95), roller(hand(), .035, layer=GEAR)], [line((.15, 1.97), (.7, 1.97))])
own("bd iso b tr -", "One-Arm Band Triceps Pushdown", [up(torso=84, arm=(2, 104), **ALONE), up(torso=84, arm=(4, 2), **ALONE)], [band(.4, 1.95), roller(hand(), .035, layer=GEAR)], [line((.15, 1.97), (.7, 1.97))])
own("cb iso b tr -", "Cable Triceps Kickback", [bent(18, arm=(-4, 88), arm2=(50, 10)), bent(18, arm=(-6, 6), arm2=(50, 10))], [rope(1.05, .3)])
own("bd iso b tr -", "Band Triceps Kickback", back_kick, [shape("front", "line", .03, lambda f: [(.3, .04), hand()(f)]), roller(hand(), .035, layer=GEAR)])
own("kb iso b tr -", "Kettlebell Triceps Kickback", [bent(18, arm=(-4, 88), arm2=(50, 10)), bent(18, arm=(-6, 6), arm2=(50, 10))], [kettlebell()])
own("db iso i tr -", "Incline Dumbbell Kickback", [laid(arm=(-4, 92)), laid(arm=(-6, 6))], HM, [face_pad])
own("db iso i tr ab", "Plank Triceps Kickback", [Side(hip=(0, .5), torso=16, foot=(-.74, A + .02), toes=-60, hand2=(.62, .06), arm=(-4, 88)), Side(hip=(0, .5), torso=16, foot=(-.74, A + .02), toes=-60, hand2=(.62, .06), arm=(-6, 6))], [hammer()])
own("ot iso i tr ch,ab", "Suspended Triceps Extension", [Side(hip=(-.32, .84), torso=58, foot=(-.72, .1), toes=-40, arm=(130, 112)), Side(hip=(-.42, .88), torso=66, foot=(-.72, .1), toes=-40, arm=(124, 0))], [straps_from(.38, 1.95)], [line((.1, 1.95), (.66, 1.95))])
own("bw iso i tr ch", "Kneeling Bodyweight Triceps Extension", [Side(hip=(-.2, .36), torso=8, foot=(-.72, .08), toes=186, arm=(98, 112)), Side(hip=(-.2, .44), torso=24, foot=(-.72, .08), toes=186, arm=(112, 0))])

# Raises
TO_SIDE = [("Kettlebell", "kb", [shape("front", "dot", .085, lambda f, n=n: [plus(f.arms[n][2], (0, -.1))]) for n in (0, 1)]), ("Plate", "ot", [shape("front", "line", .05, lambda f, n=n: [plus(f.arms[n][2], (0, .12)), plus(f.arms[n][2], (0, -.12))]) for n in (0, 1)])]
for name, code, gear in TO_SIDE:
    own(f"{code} iso b sh tp", f"{name} Lateral Raise", lateral, gear)
own("db iso i sh tp", "Dumbbell Lateral Raise to Overhead | Lu Raise", [front(arm=SIDE_DOWN), front(arm=SIDE_UP), front(arm=(168, 172))], S)
own("db iso b sh tp", "Bent-Arm Lateral Raise", [front(arm=(6, -70, 1, .5)), front(arm=(88, 60, 1, .5))], S)
own("db iso b sh tp", "Seated Bent-Arm Lateral Raise", [front_sit(arm=(8, -70, 1, .5)), front_sit(arm=(88, 60, 1, .5))], S, fseat)
own("db iso b sh tp 20", "Lateral Raise Hold", [front(arm=(86, 88)), front(arm=(84, 86))], S)
own("db iso i sh tp", "Alternating Lateral Raise", [front(arm=SIDE_DOWN, arm2=SIDE_UP), front(arm=SIDE_UP, arm2=SIDE_DOWN)], S)
own("db iso i sh tp", "Leaning Dumbbell Lateral Raise", [Front(hip=(.1, .89), lean=74, arm=a, arm2=(96, 100), leg=((-.1, .5), (-.3, A))) for a in ((-8, -10), (86, 88))], S[:1], [post(-.52, 1.9, .06)])
own("cb iso i sh tp", "Leaning Cable Lateral Raise", [Front(hip=(.1, .89), lean=74, arm=a, arm2=(96, 100), leg=((-.1, .5), (-.3, A))) for a in ((-14, -18), (86, 88))], [shape("middle", "line", .018, lambda f: [(-.55, .12), f.arms[0][2]]), S[0]], [column(-.55, .12, 1.95)])
own("cb iso b sh tp", "Double Cable Lateral Raise", [front(arm=(-6, -8)), front(arm=SIDE_UP)], [shape("behind", "line", .018, lambda f: [(-1.0, .12), f.arms[0][2]]), shape("behind", "line", .018, lambda f: [(1.0, .12), f.arms[1][2]]), *S], [column(-1.0, .12), dot(1.0, .12, .05), line((1.05, .02), (1.05, 1.95), width=.07)])
own("bd iso b sh tp", "One-Arm Band Lateral Raise", [front(arm=SIDE_DOWN, **rest), front(arm=SIDE_UP, **rest)], [shape("middle", "line", .03, lambda f: [(-.12, .04), f.arms[0][2]])])
own("mc iso b sh tp", "Machine Lateral Raise", [front_sit(arm=(12, -60, 1, .4)), front_sit(arm=(88, 40, 1, .4))], [shape("front", "line", .08, lambda f, n=n, s=s: [plus(f.arms[n][1], (s * .02, .07)), plus(f.arms[n][1], (s * -.12, .07))], layer=PROP) for n, s in ((0, 1), (1, -1))], pec)
own("db iso i sh ch", "Egyptian Lateral Raise", [front(arm=(6, 4), arm2=(100, 170, .6, .6)), front(arm=(96, 98), arm2=(100, 170, .6, .6))], S[:1])
own("bb iso b sh ch", "Barbell Front Raise | EZ-Bar Front Raise", raise_, B)
own("kb iso b sh ch", "Kettlebell Front Raise", raise_, [kettlebell(0)])
own("bd iso b sh ch", "Band Front Raise", raise_, BAND)
own("cb iso b sh ch", "One-Arm Cable Front Raise | Rope Front Raise", one_way(FWD_DOWN, FWD_UP, **ALONE), [through])
own("db iso b sh ch", "Seated Dumbbell Front Raise", [sit(arm=(10, 4)), sit(arm=(88, 4))], DB, [backrest])
own("db iso b sh ch", "Hammer-Grip Front Raise", raise_, HM)
own("ot iso b sh ch", "Medicine Ball Front Raise", [up(arm=(8, 6)), up(arm=(90, 2))], [med_ball()])
own("ot iso i sh tp", "Plate Front Raise to Overhead", [up(arm=(8, 4)), up(arm=(172, 4))], [disc(.15)])
own("db iso b sh ub", "Empty Can Raise", [front(arm=(9, 7)), front(arm=(80, 82, .8, .8))], [bell(0, turned=30), bell(1, turned=30)])
own("bd iso b sh ub", "Band Scaption", [front(arm=(9, 7)), front(arm=(84, 86, .85, .85))], [shape("middle", "line", .03, lambda f, n=n, x=x: [(x, .04), f.arms[n][2]]) for n, x in ((0, .12), (1, -.12))])
Y_UP = [front(arm=(9, 7)), front(arm=(140, 142))]
own("db iso b sh,ub tp", "Dumbbell Y Raise", Y_UP, S)
own("cb iso i sh,ub tp", "Cable Y Raise", [front(arm=(-10, -14)), front(arm=(138, 140))], [shape("behind", "line", .018, lambda f: [(-.9, .12), f.arms[0][2]]), shape("behind", "line", .018, lambda f: [(.9, .12), f.arms[1][2]]), *S], [column(-.9, .12), line((.95, .02), (.95, 1.95), width=.07)])
own("bd iso b sh,ub tp", "Band Y Raise", Y_UP, [shape("middle", "line", .03, lambda f, n=n, x=x: [(x, .04), f.arms[n][2]]) for n, x in ((0, .12), (1, -.12))])

# On the belly on a sloping bench: the letters
own("db iso b ub,sh tp", "Incline Y Raise", [laid(arm=(38, 4)), laid(arm=(150, 4))], HM, [face_pad])
letter = lambda arm: Front(hip=(0, .8), size=.4, leg=((.13, .7), (.16, .6)), arm=arm)
slope_end = [line((0, .64), (0, 1.02), width=.24), post(0, .62, .06)]
own("db iso b ub,sh tp", "Incline T Raise | Chest-Supported Rear Delt Fly", [letter((2, 0)), letter((90, 92))], S, slope_end)
own("db iso b ub,sh tp", "Incline W Raise", [letter((2, 0)), letter((70, 150, .8, .7))], S, slope_end)
own("db iso b tp,ub sh", "Incline Shrug Raise | Prone Trap Raise", [laid(arm=(38, 2), shrug=-.02), laid(arm=(38, 2), shrug=.05)], HM, [face_pad])

# Rows to the chin
RISE = [up(arm=(4, 4)), up(arm=(62, 120), flare=.6)]
for name, gear, code in (("EZ-Bar", EZ, "bb"), ("Kettlebell", [kettlebell(0)], "kb"), ("Plate", RING, "ot"), ("Sandbag", [sandbag()], "ot")):
    own(f"{code} pv b sh,tp bi", f"{name} Upright Row", RISE, gear)
own("cb pv b sh,tp bi", "Rope Upright Row | One-Arm Cable Upright Row", RISE, [near_floor])
own("bb pv i sh,tp bi", "Snatch-Grip Upright Row", [up(arm=(6, 2), flare=.6), up(arm=(60, 96), flare=.9)], B)

# Back of the shoulder
bow_wire = lambda: [shape("middle", "line", .018, lambda f: [(-.85, .12), f.arms[0][2]]), shape("middle", "line", .018, lambda f: [(.85, .12), f.arms[1][2]])]
own("cb iso b sh,ub tp", "Bent-Over Cable Rear Delt Fly", [front(**BOW, arm=(-20, -30)), front(**BOW, arm=(88, 92))], [*bow_wire(), *S], [column(-.85, .12), line((.9, .02), (.9, 1.95), width=.07)])
own("bd iso b sh,ub tp", "Band Rear Delt Fly", open_, [shape("middle", "line", .03, lambda f, n=n: [(0, .04), f.arms[n][2]]) for n in (0, 1)])
own("kb iso b sh,ub tp", "Kettlebell Rear Delt Fly", open_, TO_SIDE[0][2])
own("ot iso b sh,ub tp", "Plate Rear Delt Fly", open_, TO_SIDE[1][2])
own("db iso b sh,ub tp", "One-Arm Dumbbell Rear Delt Fly", [front(**BOW, arm=(2, 0), arm2=(10, -8, .8, .8)), front(**BOW, arm=(88, 92), arm2=(10, -8, .8, .8))], S[:1])
own("cb iso b sh,ub tp", "One-Arm Cable Rear Delt Fly", [Front(arm=((.1, 1.5), (-.06, 1.6)), arm2=(30, -28, .9, .9), hip=(0, .925)), front(arm=(92, 94), **rest)], [shape("middle", "line", .018, lambda f: [(-1.05, 1.62), f.arms[0][2]]), S[0]], towers[1:])
own("mc iso b sh,ub tp", "One-Arm Reverse Machine Fly", [Front(hip=(0, .53), leg=((.17, .5), (.18, A)), arm=((.18, .93), (.06, 1.02)), arm2=(20, -20, .8, .8)), front_sit(arm=(84, 96), arm2=(20, -20, .8, .8))], [shape("behind", "line", .05, lambda f: [(.2, 1.82), plus(f.arms[0][2], (0, .06))], layer=PROP), S[0]], pec)
own("db iso b sh,ub tp", "Dumbbell Rear Delt Row", [bent(20, arm=(70, 0)), bent(20, arm=(-22, 92), flare=.55)], DB)
own("ot iso i sh,ub tp", "Suspended Rear Delt Fly", [Side(hip=(-.02, .86), torso=112, foot=(.24, .1), toes=20, arm=(86, 0)), Side(hip=(.06, .9), torso=102, foot=(.24, .1), toes=20, arm=(80, 8), flare=1)], [hung_from], [line((.3, 1.95), (.8, 1.95))])
bands = [stretch_band]
own("bd iso b ub,sh tp", "Underhand Band Pull-Apart", [level(.24, 0), level(.74, 0)], bands)
own("bd iso b ub,sh tp", "Overhead Band Pull-Apart", [front(arm=(168, 184)), front(arm=(120, 122))], bands)
own("bd iso b ub,sh tp", "Diagonal Band Pull-Apart", [level(.24, 0), Front(arm=((.46, 1.56), (.68, 1.74)), arm2=((.4, 1.18), (.58, .98)), hip=(0, .925))], bands)
own("bd iso b ub,sh tp", "Band W Raise", [Front(arm=((.24, 1.16), (.2, 1.4)), hip=(0, .925)), Front(arm=((.36, 1.16), (.62, 1.44)), hip=(0, .925))], bands)
own("bd iso b sh ch,ub", "Band Shoulder Dislocate", [up(arm=(20, 0)), up(arm=(170, 0)), up(arm=(250, 0))], [roller(hand(), .045, layer=GEAR)])
own("ot iso b sh ch,ub", "Stick Shoulder Dislocate", [up(arm=(20, 0)), up(arm=(170, 0)), up(arm=(250, 0))], [roller(hand(), .035, layer=GEAR)])

# Shrugs
SH = lambda who=up, **k: [who(arm=(3, 2), shrug=-.01, **k), who(arm=(3, 2), shrug=.055, **k)]
own("kb iso b tp fo", "Kettlebell Shrug", SH(), [two(kettlebell)])
own("ot iso b tp fo", "Trap Bar Shrug", SH(), [plates(hand(), .19, "behind")])
own("bb iso b tp fo", "Snatch-Grip Barbell Shrug", [up(arm=(5, 2), flare=.7, shrug=-.01), up(arm=(5, 2), flare=.7, shrug=.055)], [barbell()])
own("db iso b tp fo", "One-Arm Dumbbell Shrug", [up(arm=(3, 2), shrug=-.01, **ALONE), up(arm=(3, 2), shrug=.055, **ALONE)], [hammer()])
own("db iso b tp fo", "Seated Dumbbell Shrug", SH(sit), HM, [stool])
own("db iso b tp,ub -", "Incline Dumbbell Shrug", [laid(arm=(38, 2), shrug=-.02), laid(arm=(38, 2), shrug=.05)], DB, [face_pad])
own("mc iso b tp fo", "Smith Machine Shrug", SH(), [barbell()], [post(.03, 2.0, .035)])
own("ot iso b tp fo", "Plate Shrug", SH(), [two(lambda n=0, stage=None: shape(stage or "front", "ring", .15, lambda f: [plus(hand(n)(f), (0, -.13))]))])
own("bd iso b tp fo", "Band Shrug", SH(), BAND)
own("cb iso b tp fo", "One-Arm Cable Shrug", [up(arm=(3, 2), shrug=-.01, **ALONE), up(arm=(3, 2), shrug=.055, **ALONE)], [rope(.4, .12)])
own("bb iso i tp sh", "Overhead Barbell Shrug", [up(arm=(176, 0), shrug=-.01), up(arm=(176, 0), shrug=.05)], [barbell(.15)])
own("db iso i tp sh", "Overhead Dumbbell Shrug", [up(arm=(176, 0), shrug=-.01), up(arm=(176, 0), shrug=.05)], HM)
own("bb iso b tp fo 20", "Barbell Shrug Hold", [up(arm=(3, 2), shrug=.05), up(arm=(3, 2), shrug=.045)], [barbell()])

# Turning the upper arm, and the shoulder blades
own("bd iso b sh ub", "Double Band External Rotation", [Front(arm=((.215, 1.12), (.16, 1.0)), hip=(0, .925)), Front(arm=((.215, 1.12), (.44, 1.1)), hip=(0, .925))], bands)
own("cb iso i sh ub", "Cable External Rotation at 90 Degrees", [up(arm=(88, 2), arm2=(10, 20)), up(arm=(88, 92), arm2=(10, 20))], [rope(1.0, 1.1)])
own("bd iso i sh ub", "Band External Rotation at 90 Degrees", [up(arm=(88, 2), arm2=(10, 20)), up(arm=(88, 92), arm2=(10, 20))], [shape("front", "line", .03, lambda f: [(.95, 1.1), hand()(f)]), roller(hand(), .035, layer=GEAR)], [post(.97, 1.5)])
own("cb iso i sh ch", "Cable Internal Rotation at 90 Degrees", [up(arm=(88, 92), arm2=(10, 20)), up(arm=(88, 0), arm2=(10, 20))], [rope(-.9, 1.6)])
own("db iso i sh ub", "Standing Dumbbell External Rotation | Dumbbell Cuban Rotation", [front(arm=(88, 0, 1, 1)), front(arm=(90, 176, 1, 1))], S)
own("bb iso i sh ub", "Barbell Cuban Rotation", [up(arm=(88, -88), flare=.8), up(arm=(88, 88), flare=.8)], [barbell(.12)])
own("db iso b sh ub", "Seated Dumbbell External Rotation on Knee", [Side(hip=(0, .11), torso=88, leg=(108, 80), leg2=(76, 30), arm=(82, 0), toes=0, arm2=(-24, 4)), Side(hip=(0, .11), torso=88, leg=(108, 80), leg2=(76, 30), arm=(82, 90), arm2=(-24, 4))], [dumbbell()])
own("db iso b sh ub", "Prone External Rotation", [front_flat(arm=(88, 0)), front_flat(arm=(88, 92))], S, E)
own("bw iso b sh,ub tp", "Wall Slide", [front(arm=(70, 170, 1, .95)), front(arm=(158, 176))], [], [line((-.75, .02), (-.75, 1.98), width=.03), line((.75, .02), (.75, 1.98), width=.03), line((-.75, 1.98), (.75, 1.98), width=.03)])
own("db iso b ch,sh -", "Dumbbell Serratus Punch", [flat(arm=(90, 0), shrug=-.03), flat(arm=(90, 0), shrug=.05)], HM, [bench])
own("cb iso b ch,sh -", "Cable Serratus Punch", [up(arm=(88, 0), shrug=0, torso=84, **ALONE), up(arm=(96, 0), torso=78, **ALONE)], [rope(-.8, 1.35)])
own("bd iso b ub,sh -", "Band Scapular Retraction", [up(arm=(88, 0)), up(torso=95, arm=(82, 6))], [shape("front", "line", .03, lambda f: [(1.0, 1.3), hand()(f)]), roller(hand(), .035, layer=GEAR)], [post(1.02, 1.6)])
halo = lambda gear, code, name: own(f"{code} iso b sh ub,ab", name, [up(arm=(60, 116)), up(arm=(120, 112)), up(arm=(176, 100)), up(arm=(120, 112))], gear, loop=True)
halo([disc(.13)], "ot", "Plate Halo")
halo([along(0, .1)], "db", "Dumbbell Halo")
own("bw iso b sh -", "Small Arm Circle", [front(arm=(84, 86)), front(arm=(90, 92)), front(arm=(97, 99)), front(arm=(90, 92))], loop=True)
tempo("Small Arm Circle", .2, rest=0)

# Flyes
own("db iso b ch sh", "Dumbbell Floor Fly", [Front(hip=(0, .12), size=.2, leg=((.12, .36), (.14, .06)), arm=a) for a in ((86, 96), SHUT)], S)
own("kb iso b ch sh", "Kettlebell Fly", fly, TO_SIDE[0][2], E)
own("ot iso b ch sh", "Plate Fly", fly, TO_SIDE[1][2], E)
own("db iso i ch sh,ab", "Stability Ball Dumbbell Fly", fly, S, [dot(0, .22, .22)])
own("bd iso b ch sh", "Band Chest Fly | One-Arm Band Chest Fly", [front(arm=(96, 92)), Front(hip=(0, .925), arm=((.26, 1.22), (.05, 1.24)))], [shape("middle", "line", .03, lambda f: [(1.05, 1.4), f.arms[0][2]]), shape("middle", "line", .03, lambda f: [(-1.05, 1.4), f.arms[1][2]])], [post(1.08, 1.7), post(-1.08, 1.7)])
mid_wires = [shape("middle", "line", .018, lambda f: [(1.05, 1.32), f.arms[0][2]]), shape("middle", "line", .018, lambda f: [(-1.05, 1.32), f.arms[1][2]]), *S]
own("cb iso b ch sh", "Mid Cable Chest Fly", [front(arm=(94, 90)), Front(hip=(0, .925), arm=((.26, 1.22), (.05, 1.26)))], mid_wires, towers)
own("cb iso b ch sh", "One-Arm Mid Cable Chest Fly", [front(arm=(94, 90), **rest), Front(hip=(0, .925), arm=((.26, 1.22), (.05, 1.26)), arm2=(30, -28, .9, .9))], [mid_wires[0], S[0]], towers[:1])
own("cb iso b ch sh", "One-Arm Low Cable Chest Fly", [front(arm=(38, 34), **rest), Front(hip=(0, .925), arm=((.24, 1.24), (.08, 1.42)), arm2=(30, -28, .9, .9))], [floor_wires[0], S[0]], towers[:1])
own("cb iso b ch sh", "Seated Cable Chest Fly", [front_sit(arm=(94, 90)), Front(hip=(0, .53), leg=((.17, .5), (.18, A)), arm=((.26, .9), (.05, .94)))], [shape("middle", "line", .018, lambda f: [(1.05, 1.0), f.arms[0][2]]), shape("middle", "line", .018, lambda f: [(-1.05, 1.0), f.arms[1][2]]), *S], [*towers, *fseat])
own("cb iso b ch sh", "Kneeling Cable Crossover", [front_kneel(arm=(118, 112)), front_kneel(arm=(14, -26, .9, .85))], wires, towers)
own("cb iso b ch sh", "Decline Cable Fly", [sunk(arm=OPEN), sunk(arm=SHUT)], floor_wires, [*towers, line((-.1, .4), (.1, .4), width=.09), post(0, .4, .06)])
own("mc iso b ch sh", "One-Arm Machine Chest Fly", [front_sit(arm=(84, 96), arm2=(20, -20, .8, .8)), Front(hip=(0, .53), leg=((.17, .5), (.18, A)), arm=((.18, .93), (.06, 1.02)), arm2=(20, -20, .8, .8))], [shape("behind", "line", .05, lambda f: [(.2, 1.82), plus(f.arms[0][2], (0, .06))], layer=PROP), S[0]], pec)
own("db iso b ch sh", "One-Arm Incline Dumbbell Fly", [steep(arm=OPEN, arm2=(40, -20, .8, .8)), steep(arm=SHUT, arm2=(40, -20, .8, .8))], S[:1], slope_front)
own("db iso b ch sh", "Standing Dumbbell Chest Fly", [front(arm=(20, 22)), Front(hip=(0, .925), arm=((.22, 1.24), (.05, 1.4)))], S)

# Wrists
own("bb iso b fo -", "Standing Reverse Wrist Curl", two_of(up(arm=(4, 6))), [wrist(-90, -30)])
own("bb iso b fo -", "Behind-the-Back Finger Curl", two_of(up(arm=(-24, 4))), [wrist(-80, -160)])
own("db iso b fo -", "Standing Dumbbell Wrist Curl", two_of(up(arm=(4, 84))), [wrist(*PALM_UP, "bell")])
own("db iso b fo -", "Standing Dumbbell Reverse Wrist Curl", two_of(up(arm=(4, 84))), [wrist(*PALM_DOWN, "bell")])
own("cb iso b fo -", "Cable Reverse Wrist Curl", two_of(on_thighs()), [wrist(*PALM_DOWN, "cable")], [*seat_w, column(1.25, .12, 1.4)])
own("cb iso b fo -", "Behind-the-Back Cable Wrist Curl", two_of(up(arm=(-24, 4))), [wrist(-96, -176, "bell")], [column(-1.0, .12, 1.4)])
own("kb iso b fo -", "Kettlebell Wrist Curl", two_of(on_thighs()), [wrist(*PALM_UP, "bell")], seat_w)
own("ot iso b fo -", "Plate Wrist Curl", two_of(on_thighs()), [wrist(*PALM_UP)], seat_w)


def by_band(a, b):
    def draw(d, now):
        wrist(a, b, None)(d, now)
        n = max(len(d.frames) - 1, 1)
        if now == "front":
            d.add(GEAR, "line", .03, "", lambda f, i: [(.36, .04), plus(hand()(f), way(mix(a, b, i / n), .1))])
    return draw


own("bd iso b fo -", "Band Wrist Curl", two_of(on_thighs()), [by_band(*PALM_UP)], seat_w)
own("bd iso b fo -", "Band Reverse Wrist Curl", two_of(on_thighs()), [by_band(*PALM_DOWN)], seat_w)


def stick(a, b, half=False):
    """A bar in the hand that turns, with the weight at one end."""
    def draw(d, now):
        n = max(len(d.frames) - 1, 1)
        if now == "front":
            t = lambda i: mix(a, b, i / n)
            d.add(GEAR, "line", .035, "", lambda f, i: [plus(hand()(f), way(t(i), -.05)), plus(hand()(f), way(t(i), .28))])
            d.add(GEAR, "line", .13, "", lambda f, i: [plus(hand()(f), way(t(i), .25)), plus(hand()(f), way(t(i), .27))])
    return draw


own("db iso b fo -", "Radial Deviation", two_of(up(arm=(2, 4), arm2=(10, 20))), [stick(-20, 34)])
own("db iso b fo -", "Ulnar Deviation", two_of(up(arm=(2, 4), arm2=(10, 20))), [stick(200, 146)])
own("db iso b fo -", "Seated Dumbbell Pronation and Supination", two_of(Front(hip=(0, .53), leg=((.17, .5), (.18, A)), arm=((.215, .74), (.3, .62)), arm2=(20, -20, .8, .8))), [rolled(0, 180)], fseat)
own("ot iso b fo -", "Lever Bar Rotation", two_of(up(arm=(4, 86), arm2=(10, 20))), [stick(20, 160)])
own("ot iso b fo -", "Reverse Wrist Roller", two_of(up(arm=(4, 84))), [rolling])


def gripper(a, b):
    def draw(d, now):
        n = max(len(d.frames) - 1, 1)
        if now == "front":
            d.add(GEAR, "line", .035, "", lambda f, i: [plus(hand()(f), (0, .05)), plus(plus(hand()(f), (0, .05)), way(-90 - mix(a, b, i / n), .2))])
            d.add(GEAR, "line", .035, "", lambda f, i: [plus(hand()(f), (0, .05)), plus(plus(hand()(f), (0, .05)), way(-90 + mix(a, b, i / n), .2))])
            d.add(GEAR, "ring", .035, "", lambda f, i: [plus(hand()(f), (0, .07))])
    return draw


own("ot iso b fo -", "Hand Gripper", two_of(up(arm=(4, 84), arm2=(10, 20))), [gripper(24, 5)])
own("ot iso i fo - 20", "Hand Gripper Hold", two_of(up(arm=(4, 84), arm2=(10, 20))), [gripper(6, 4)])
own("bd iso b fo -", "Finger Extension with Band", two_of(up(arm=(4, 84), arm2=(10, 20))), [gripper(6, 26)])
own("ot iso b fo -", "Ball Squeeze", [up(arm=(4, 84), arm2=(10, 20)), up(arm=(4, 86), arm2=(10, 20))], [shape("front", "dot", .06, lambda f: [plus(hand()(f), (.03, .02))])])
own("ot iso b fo -", "Towel Wring", [up(arm=(20, 74)), up(arm=(26, 82))], [shape("front", "line", .05, lambda f: [plus(hand()(f), (0, .1)), plus(hand()(f), (0, -.26))])])
own("bb iso i fo,tp - 30", "Barbell Hold", [up(arm=(3, 2)), up(arm=(3, 3))], [barbell()])
own("db iso b fo,tp - 30", "Dumbbell Hold", [up(arm=(3, 2)), up(arm=(3, 3))], HM)
own("bb iso a fo,ab tp 20", "One-Arm Barbell Hold | Suitcase Barbell Hold", [up(arm=(3, 2), **ALONE), up(arm=(3, 3), **ALONE)], [shape("front", "line", .035, lambda f: [plus(hand()(f), (-.75, 0)), plus(hand()(f), (.75, 0))]), shape("front", "line", .05, lambda f: [plus(hand()(f), (-.66, .17)), plus(hand()(f), (-.66, -.17))]), shape("front", "line", .05, lambda f: [plus(hand()(f), (.66, .17)), plus(hand()(f), (.66, -.17))])])
own("db iso i fo - 20", "Hex Dumbbell Head Hold", [front(arm=(9, 6)), front(arm=(9, 6), shrug=.008)], [bell(0, turned=90), bell(1, turned=90)])
own("bw iso b fo sh", "Knuckle Rock on Hands and Knees", [Side(hip=(-.02, .49), torso=6, foot=(-.42, .06), toes=186, hand=(.5, .05)), Side(hip=(.08, .49), torso=6, foot=(-.42, .06), toes=186, hand=(.5, .05))])

# Neck
own("bw iso b ne -", "Lying Neck Flexion", [Side(hip=(0, .11), torso=180, head=-6, foot=(.44, A), arm=(0, 2)), Side(hip=(0, .11), torso=180, head=40, foot=(.44, A), arm=(0, 2))])
own("bw iso b ne -", "Lying Neck Extension", [Side(hip=(0, .56), torso=0, leg=(0, 0, 40), head=44, arm=(90, 60)), Side(hip=(0, .56), torso=0, leg=(0, 0, 40), head=-20, arm=(90, 60))], [], past)
own("bw iso b ne -", "Chin Tuck", [up(head=20, arm=(4, 6)), up(head=2, arm=(4, 6))])
own("bw iso b ne -", "Wall Neck Press", [Side(hip=(-.1, .92), torso=84, foot=(-.16, A), head=4, arm=(4, 6)), Side(hip=(-.1, .92), torso=83, foot=(-.16, A), head=-2, arm=(4, 6))], [], [wall(.19), dot(.13, 1.62, .06)])
around = lambda x, y: shape("front", "line", .03, lambda f: [(x, y), plus(f.skull, (.02, .02))])
own("bd iso b ne -", "Band Neck Extension", [up(head=36, arm=(4, 6)), up(head=-16, arm=(4, 6))], [around(.9, 1.6)], [post(.92, 1.8)])
own("bd iso b ne -", "Band Neck Flexion", [up(head=-16, arm=(4, 6)), up(head=36, arm=(4, 6))], [around(-.9, 1.6)], [post(-.92, 1.8)])
side_head = lambda t: Front(tilt=t, arm=(7, 5), hip=(0, .925))
own("bd iso b ne -", "Band Neck Side Bend", [side_head(-26), side_head(22)], [shape("front", "line", .03, lambda f: [(-.95, 1.6), f.skull])], [post(-.97, 1.8)])
own("bw iso b ne -", "Neck Side Bend", [side_head(0), side_head(30), side_head(0), side_head(-30)], loop=True)
own("cb iso b ne -", "Cable Neck Extension", [sit(head=40, arm=(24, 40)), sit(head=-14, arm=(24, 40))], [shape("front", "line", .018, lambda f: [(.9, 1.0), plus(f.skull, (.02, .02))])], [stool, column(.9, 1.0)])
own("ot iso b ne -", "Standing Head Harness Neck Extension", [up(torso=60, hip=(-.1, .92), head=52, arm=(28, 40)), up(torso=60, hip=(-.1, .92), head=-14, arm=(28, 40))], [harness])
