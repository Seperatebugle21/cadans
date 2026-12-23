"""Everything that is pulled: rows, pull-ups, pulldowns, pullovers and climbing."""
from figure import ANKLE as A, Front, Side, mix, plus, way
from gear import *
from register import move
from stances import *

B = [barbell()]
HANGING, ROWED = dict(arm=(58, 0)), dict(arm=(-47, 105))
row = [bent(**HANGING), bent(**ROWED)]
move("Bent Over Barbell Row | Reverse Grip Bent-Over Rows", row, B)
move("Smith Machine Bent Over Row", [bent(hand=(.16, .62)), bent(arm=(-32, 90))], B, [post(.14, 2.0, .035)])
move("Bent Over Two-Dumbbell Row | Bent Over Two-Dumbbell Row With Palms In", row, [two(hammer)])
move("Two-Arm Kettlebell Row", row, [two(kettlebell)])
move("Alternating Kettlebell Row", [bent(arm=HANGING["arm"], arm2=ROWED["arm"]), bent(arm=ROWED["arm"], arm2=HANGING["arm"])], [two(kettlebell)])
move("One-Arm Kettlebell Row", [bent(**HANGING, arm2=(30, 10)), bent(**ROWED, arm2=(30, 10))], [kettlebell()])
at_bench = lambda **k: Side(hip=(0, .91), torso=8, foot=(-.02, A), foot2=(-.42, .5), toes2=186, hand2=(.53, .47), **k)
move("One-Arm Dumbbell Row", [at_bench(arm=(82, 0)), at_bench(arm=(-14, 94))], [hammer()], [pad((-.5, .41), (.68, .41))])
move("Straight Bar Bench Mid Rows", [Side(hip=(-.2, 1.29), torso=24, foot=(0, A + .43), arm=(66, 0)), Side(hip=(-.2, 1.29), torso=24, foot=(0, A + .43), arm=(-39, 105))], B, [pad((-.7, .39), (.16, .39))])
landmine = many(shape("front", "line", .035, lambda f: [(-1.15, .05), plus(hand()(f), (.12, .02))]), plates(lambda f: plus(hand()(f), (.12, .02)), .16))
move("Bent Over Two-Arm Long Bar Row | T-Bar Row with Handle", [bent(24, arm=(66, 0)), bent(24, arm=(-32, 100))], [landmine])
move("Bent Over One-Arm Long Bar Row | One-Arm Long Bar Row", [bent(24, arm=(66, 0), arm2=(38, 10)), bent(24, arm=(-32, 100), arm2=(38, 10))], [landmine])


def prone(torso=38, hip=(-.2, .68), **k):
    return Side(hip=hip, torso=torso, foot=(-.62, .16), toes=-58, **k)


def under(torso=38, hip=(-.2, .68)):
    a, b = plus(hip, plus(way(torso - 90, .145), way(torso, .02))), plus(hip, plus(way(torso - 90, .145), way(torso, .5)))
    return many(line(a, b, width=.08), post(b[0] - .08, b[1] - .06, .04), post(a[0] + .04, a[1] - .02, .04))


supported = [prone(arm=(52, 0)), prone(arm=(-42, 94))]
move("Dumbbell Incline Row | Chest-Supported Dumbbell Row", supported, [two(hammer)], [under()])
move("Incline Bench Pull", supported, B, [under()])
move("Lying T-Bar Row", supported, [many(lever((-.9, .1), hand(), .035, "front"), plates(hand(), .16))], [under()])
move("Middle Back Shrug", [prone(arm=(52, 0), shrug=.03), prone(arm=(40, 12), shrug=-.05)], [two(hammer)], [under()])
high_bench = [pad((-.5, .71), (.62, .71))]
face_down = lambda **k: Side(hip=(0, .85), torso=0, leg=(4, 8, 40), **k)
move("Lying Cambered Barbell Row", [face_down(arm=(90, 0)), face_down(arm=(-16, 106))], B, high_bench)

# Cables and machines
rower = lambda torso, **k: Side(hip=(0, .34), torso=torso, foot=(.74, .33), toes=78, **k)
platform = many(line((-.3, .22), (.22, .22), width=.09), post(-.1, .2, .06), line((.86, .18), (.93, .5), width=.06), post(1.2, 1.3, .07), line((-.1, .05), (1.2, .05), width=.05))
seated = [rower(72, arm=(70, 0)), rower(95, arm=(-32, 92))]
cable = rope(1.17, .72, tower=False)
move("Seated Cable Rows", seated, [cable], [platform])
move("Elevated Cable Rows", [Side(hip=(0, .46), torso=72, foot=(.72, .33), toes=70, arm=(66, 0)), Side(hip=(0, .46), torso=95, foot=(.72, .33), toes=70, arm=(-32, 88))], [cable], [platform, line((-.2, .32), (.16, .32), width=.09)])
move("Seated One-arm Cable Pulley Rows", [rower(72, arm=(70, 0), arm2=(30, 20)), rower(95, arm=(-32, 92), arm2=(40, 20))], [cable], [platform])
on_mat = lambda torso, **k: Side(hip=(0, .12), torso=torso, foot=(.82, .1), toes=80, **k)
move("Band Seated Row", [on_mat(78, arm=(60, 0)), on_mat(95, arm=(-32, 92))], [shape("front", "line", .03, lambda f: [(.92, .16), hand()(f)])])
knees_ = lambda torso=88, **k: Side(hip=(0, .48), torso=torso, foot=(-.42, .06), toes=186, **k)
from_top = rope(.85, 1.95)
move("Kneeling High Pulley Row", [knees_(82, arm=(128, 0)), knees_(94, arm=(-14, 118))], [from_top])
move("Kneeling Single-Arm High Pulley Row", [knees_(82, arm=(128, 0), arm2=(20, 30)), knees_(94, arm=(-14, 118), arm2=(20, 30))], [from_top])
wide_step = lambda torso, **k: Side(hip=(0, .76), torso=torso, foot=(.42, A), foot2=(-.44, A + .04), toes2=-20, **k)
move("Shotgun Row", [wide_step(66, arm=(62, 0), arm2=(20, 20)), wide_step(76, arm=(-34, 90), arm2=(20, 20))], [rope(1.15, .3)])
chest_pad = many(line((-.2, .43), (.18, .43), width=.09), post(0, .41, .07), line((.17, .86), (.17, 1.14), width=.08), line((.2, 1.0), (.62, 1.0), width=.04), post(.62, 1.75, .06))
grips = lambda pivot: many(lever(pivot, hand(), .045, "front"), roller(hand(), .04, layer=GEAR))
move("Leverage Iso Row", [sit(arm=(84, 0)), sit(arm=(-30, 118))], [grips((.62, .55))], [chest_pad])
move("Leverage High Row", [sit(arm=(132, 0)), sit(arm=(-10, 118))], [grips((.72, 1.75))], [chest_pad, line((.62, 1.75), (.74, 1.75), width=.05)])

# With the body as the weight
heels = (.92, .07)


def under_bar(t, hand_, **k):
    return Side(hip=plus(heels, way(t, .846)), torso=t, foot=heels, toes=70, hand=hand_, **k)


bar_at = (-.33, .88)
move("Inverted Row", [under_bar(170, bar_at), under_bar(152, bar_at, flare=.45)], [bar()], [post(-.33, 1.4, .04)])
straps = shape("front", "line", .03, lambda f: [(-.36, 1.95), hand()(f)])
hung = [line((-.7, 1.95), (0, 1.95))]
move("Inverted Row with Straps | Suspended Row", [under_bar(166, (-.42, .93)), under_bar(148, (-.3, .96), flare=.4)], [straps, roller(hand(), .04, layer=GEAR)], hung)
move("Table Row", [under_bar(171, (-.38, .84)), under_bar(156, (-.36, .84), flare=.4)], [], [still("line", .06, (-.42, .87), (.5, .87)), post(-.3, .86), post(.44, .86)])
move("Bodyweight Mid Row", [Side(hip=(.12, .95), torso=196, leg=(92, 30), hand=(-.3, 1.38)), Side(hip=(.12, 1.16), torso=194, leg=(82, 30), hand=(-.3, 1.38))], [bar()], [post(-.3, 1.38, .04), dot(-.3, 1.38, .035)])
sled_ = many(line((1.0, .06), (1.5, .06), width=.07), line((1.26, .1), (1.26, .32), width=.12))
move("Sled Row", [Side(hip=(-.22, .66), torso=84, foot=(.12, A), arm=(76, 0)), Side(hip=(-.22, .66), torso=98, foot=(.12, A), arm=(-34, 96))], [shape("front", "line", .03, lambda f: [(1.02, .1), hand()(f)]), roller(hand(), .04, layer=GEAR)], [sled_])
P = (1.28, .24)
renegade = lambda **k: Side(hip=plus((0, .175), way(23, .846)), torso=23, foot=(0, .175), toes=-70, **k)
bells = many(*[many(shape(s, "dot", .1, lambda f, x=x: [(x, .11)]), shape(s, "line", .035, lambda f, x=x: [(x, .11), (x, .24)])) for s, x in (("far", 1.33),)])
move("Alternating Renegade Row", [renegade(hand=P), renegade(arm=(-34, 104), hand2=P)], [bells, kettlebell()])

# Upright rows and shrugs, from the front
LONG, CHIN = (-3, -3), (112, -66)
raised = [front(arm=LONG), front(arm=CHIN)]
ups = "Upright Barbell Row"
move(ups, raised, [long_bar(.72, .3)])
move("Smith Machine Upright Row", raised, [long_bar(.62, .3)], [line((-.7, .02), (-.7, 1.95), width=.05), line((.7, .02), (.7, 1.95), width=.05)])
move("Standing Dumbbell Upright Row", raised, [bell(0), bell(1)])
move("Upright Cable Row", raised, [shape("middle", "line", .018, lambda f: [(0, .1), (0, f.arms[0][2][1])]), long_bar(.2, 0)], [dot(0, .08, .06)])
move("Upright Row - With Bands", raised, [shape("middle", "line", .03, lambda f, n=n, x=x: [(x, .05), f.arms[n][2]]) for n, x in ((0, .13), (1, -.13))])
one_up = [front(arm=LONG, arm2=(24, -20, .9, .9)), front(arm=CHIN, arm2=(24, -20, .9, .9))]
move("Dumbbell One-Arm Upright Row", one_up, [bell(0)])
move("Smith Machine One-Arm Upright Row", one_up, [shape("middle", "line", .035, lambda f: [(-.68, f.arms[0][2][1]), (.68, f.arms[0][2][1])])], [line((-.7, .02), (-.7, 1.95), width=.05), line((.7, .02), (.7, 1.95), width=.05)])
shrugged = [front(arm=(5, 3), shrug=-.015), front(arm=(5, 3), shrug=.05)]
move("Barbell Shrug", shrugged, [long_bar(.72, .34)])
move("Barbell Shrug Behind The Back", shrugged, [long_bar(.72, .34, stage="behind")])
move("Smith Machine Behind the Back Shrug", shrugged, [long_bar(.62, .34, stage="behind")], [line((-.7, .02), (-.7, 1.95), width=.05), line((.7, .02), (.7, 1.95), width=.05)])
move("Dumbbell Shrug", shrugged, [bell(0, flat=False), bell(1, flat=False)])
move("Cable Shrugs", shrugged, [shape("middle", "line", .018, lambda f: [(0, .1), mix(f.arms[0][2], f.arms[1][2], .5)]), long_bar(.3, 0)], [dot(0, .08, .06)])
move("Leverage Shrug", shrugged, [many(*[shape("middle", "line", .05, lambda f, s=s, n=n: [(s * .62, .55), f.arms[n][2]], layer=PROP) for n, s in ((0, 1), (1, -1))]), bell(0, flat=False), bell(1, flat=False)], [line((-.62, .02), (-.62, .55)), line((.62, .02), (.62, .55))])
move("Calf-Machine Shoulder Shrug", [front(arm=(5, 3), shrug=-.015), front(arm=(5, 3), shrug=.05)], [many(*[shape("front", "line", .08, lambda f, n=n, s=s: [plus(f.arms[n][0], (s * -.03, .09)), plus(f.arms[n][0], (s * .1, .09))], layer=PROP) for n, s in ((0, 1), (1, -1))])], [line((-.5, .02), (-.5, 1.7), width=.05), line((.5, .02), (.5, 1.7), width=.05)])

# On a bar
wide = [hang(.36, 1.16), hang(.36, 1.5)]
rack_ = [high_bar()]
move("Pullups | Wide-Grip Rear Pull-Up", wide, [], rack_)
belt = many(shape("front", "line", .025, lambda f: [f.hip, plus(f.hip, (0, -.5))]), shape("front", "line", .16, lambda f: [plus(f.hip, (0, -.42)), plus(f.hip, (0, -.6))]))
move("Weighted Pull Ups", wide, [belt], rack_)
move("Band Assisted Pull-Up", [hang(.36, 1.16, (8, -30)), hang(.36, 1.5, (8, -30))], [shape("behind", "line", .035, lambda f: [(0, HIGH), plus(mix(f.legs[0][2], f.legs[1][2], .5), (0, -.05))])], rack_)
move("Rocky Pull-Ups/Pulldowns", [hang(.38, 1.16), hang(.38, 1.42), hang(.38, 1.52)], [], rack_)
move("Dead Hang", [hang(.24, 1.075), hang(.24, 1.085)], [], rack_)
move("Scapular Pull-Up", [hang(.24, 1.075, shrug=.06), hang(.24, 1.14)], [], rack_)
move("Mixed Grip Chin", [hang(.2, 1.09), hang(.2, 1.45)], [], rack_)
one_hand = lambda h: Front(hip=(0, h), arm=((.17 + (h - 1.07) * .6, 1.83 + (h - 1.07) * -.1), (.12, HIGH)), arm2=(10, -20), leg=(4, -8, 1, .75))
move("One Arm Chin-Up", [Front(hip=(0, 1.075), arm=holds(1.075, (.16, HIGH)), arm2=(8, 4), leg=(4, -8, 1, .75)), Front(hip=(0, 1.42), arm=holds(1.42, (.16, HIGH)), arm2=(8, 4), leg=(4, -8, 1, .75))], [], rack_)


def sway(x, h, out=.4):
    arms = []
    for side in (1, -1):
        start = (side * .165, h + .465)
        a, _ = reach(start, (side * out - x, HIGH), ARM, FORE, side)
        elbow = plus(start, way(a, ARM))
        arms.append(((side * elbow[0], elbow[1]), (side * (side * out - x), HIGH)))
    return Front(hip=(x, h), arm=arms[0], arm2=arms[1], leg=(4, -8, 1, .75))


move("Side To Side Chins", [hang(.4, 1.18), sway(.16, 1.48), hang(.4, 1.18), sway(-.16, 1.48)], [], rack_, loop=True)


def chin(h, torso=92, x=.0, legs=(8, 55), hold=(.12, HIGH), **k):
    return Side(hip=(x, h), torso=torso, hand=hold, leg=legs, **k)


one_bar = [side_bar(.12)]
move("Chin-Up", [chin(1.06, 88), chin(1.46, 98)], [], one_bar)
move("V-Bar Pullup", [chin(1.02, 88), chin(1.4, 100)], [shape("front", "line", .04, lambda f: [(.12, HIGH), (.12, HIGH - .02)])], one_bar)
move("Gironda Sternum Chins", [chin(1.1, 104, .06), chin(1.4, 146, .3, (18, 30))], [], one_bar)
muscle = [chin(1.06, 88), chin(1.5, 104), Side(hip=(-.02, 1.92), torso=66, hand=(.12, HIGH), leg=(14, 40)), Side(hip=(.02, 2.22), torso=86, hand=(.12, HIGH), leg=(8, 30))]
move("Muscle Up", muscle, [], one_bar)
move("Kipping Muscle Up", [chin(1.08, 96, -.1, (-20, 40)), chin(1.12, 80, .04, (50, 10)), *muscle[1:]], [], one_bar)
long_rope = many(line((-.4, 2.6), (.6, 2.6)), still("line", .045, (.16, 2.6), (.16, .12), layer=GEAR))
climb = lambda h, a, b, legs: Side(hip=(-.06, h), torso=82, hand=(.16, a), hand2=(.11, b), leg=legs)
move("Rope Climb", [climb(.75, 1.72, 1.42, (75, 110)), climb(.95, 1.72, 1.98, (20, 40)), climb(1.05, 1.72, 1.98, (75, 110)), climb(1.2, 2.2, 1.98, (20, 40))], [], [long_rope])
beam = many(line((-.4, 2.3), (.7, 2.3)), box(.26, .56, .45))
lean_back = lambda t, y: Side(hip=plus((.4, .53), way(t, .846)), torso=t, foot=(.4, .53), toes=20, hand=(plus((.4, .53), way(t, 1.35))[0] * .45 + .25, y))
move("London Bridges", [Side(hip=plus((.4, .53), way(100, .846)), torso=100, foot=(.4, .53), hand=(.42, 1.75)), Side(hip=plus((.4, .53), way(150, .846)), torso=150, foot=(.4, .53), toes=40, hand=(-.45, 1.68))], [shape("behind", "line", .04, lambda f: [(.3, 2.3), hand()(f), plus(hand()(f), (.02, -.9))])], [beam])
move("Prone Floor Pull", [Front(hip=(0, 0), arm=(168, 178), leg=(5, 3)), Front(hip=(0, 0), arm=(24, 168), leg=(5, 3))], floor=False)

# Pulldowns
thighs = many(line((-.22, .42), (.2, .42), width=.09), post(0, .4, .07), line((.12, .66), (.34, .66), width=.08), line((.3, .66), (.62, .66), width=.04), post(.62, 2.1, .06), line((.1, 2.1), (.62, 2.1), width=.06))
from_above = many(shape("front", "line", .018, lambda f: [(.14, 2.08), hand()(f)]), shape("front", "dot", .045, lambda f: [hand()(f)]))
move("Close-Grip Front Lat Pulldown | Underhand Cable Pulldowns | V-Bar Pulldown", [sit(arm=(166, 0)), sit(torso=100, arm=(-14, 132))], [from_above], [thighs])
back_seat = many(line((-.22, .42), (.22, .42), width=.09), post(0, .4, .07), line((-.7, .02), (-.7, 2.15), width=.05), line((.7, .02), (.7, 2.15), width=.05), line((-.7, 2.15), (.7, 2.15), width=.05))


def seat_hang(x, y):
    return front_sit(arm=holds(.53, (x, y)))


wire = shape("middle", "line", .018, lambda f: [(0, 2.13), mix(f.arms[0][2], f.arms[1][2], .5)])
wide_bar = [wire, long_bar(.56, 0)]
move("Wide-Grip Lat Pulldown", [seat_hang(.42, 1.52), seat_hang(.44, 1.06)], wide_bar, [back_seat])
move("Wide-Grip Pulldown Behind The Neck", [seat_hang(.42, 1.52), seat_hang(.46, 1.12)], [wire, long_bar(.56, 0, stage="behind")], [back_seat])
single_wire = lambda n, x: many(shape("middle", "line", .018, lambda f: [(x, 2.13), f.arms[n][2]]), bell(n, flat=False))
move("One Arm Lat Pulldown", [front_sit(arm=holds(.53, (.3, 1.54)), arm2=(24, -30, .9, .9)), front_sit(arm=holds(.53, (.34, 1.08)), arm2=(24, -30, .9, .9))], [single_wire(0, .3)], [back_seat])
stretched, pulled = holds(.53, (.32, 1.54)), holds(.53, (.36, 1.08))
move("Full Range-Of-Motion Lat Pulldown", [front_sit(arm=stretched, arm2=pulled), front_sit(arm=pulled, arm2=stretched)], [single_wire(0, .3), single_wire(1, -.3)], [back_seat])
move("Band Lat Pulldown", [knees_(arm=(166, 0)), knees_(94, arm=(-12, 128))], [band(.1, 2.05)], [line((-.35, 2.05), (.5, 2.05))])
arc = [up(torso=74, arm=(128, 6)), up(torso=80, arm=(8, 8))]
move("Straight-Arm Pulldown | Rope Straight-Arm Pulldown", arc, [rope(.95, 1.95)])
move("Cable Incline Pushdown", [incline(150, arm=(176, 4)), incline(150, arm=(40, 4))], [rope(-1.35, 1.35)], [slope(150)])

# Pullovers
P_UP, P_BACK = dict(arm=(90, 6)), dict(arm=(188, 10))
move("Straight-Arm Dumbbell Pullover", [flat(**P_BACK), flat(**P_UP)], [along()], [bench])
move("Bent-Arm Dumbbell Pullover", [flat(arm=(162, 62)), flat(arm=(70, 48))], [along()], [bench])
move("Bent-Arm Barbell Pullover", [flat(arm=(162, 62)), flat(arm=(70, 48))], [barbell()], [bench])
move("Wide-Grip Decline Barbell Pullover", [decline(arm=(170, 14)), decline(arm=(70, 6))], [barbell()], [down_bench])
move("Front Raise And Pullover", [flat(arm=(6, 4)), flat(arm=(90, 6)), flat(arm=(180, 14))], [barbell(.14)], [bench])
