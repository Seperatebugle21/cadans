"""Everything that is pushed away: presses on a bench, push-ups, dips and presses over the head."""
from figure import ANKLE as A, Front, Side, mix, plus, way
from gear import *
from register import move
from stances import *

B = [barbell()]
LOWERED, PRESSED = dict(arm=(-38, 131)), dict(arm=(90, 0))
press = lambda low_=LOWERED, high=PRESSED, **k: [flat(**low_, **k), flat(**high, **k)]
rack = [bench]
move("Barbell Bench Press - Medium Grip | Wide-Grip Barbell Bench Press | Bench Press - Powerlifting", press(), B, rack)
CLOSE = dict(arm=(-22, 118))
move("Close-Grip Barbell Bench Press | Close-Grip EZ-Bar Press | Reverse Triceps Bench Press", press(CLOSE), B, rack)
smith = [bench, post(-.275, 1.7, .035)]
move("Smith Machine Bench Press | Smith Machine Close-Grip Bench Press", press(high=dict(arm=(67.6, 0))), B, smith)
move("Barbell Guillotine Bench Press | Neck Press", press(dict(hand=(-.56, .73))), B, rack)
move("Bench Press - With Bands", press(), [barbell(), band(-.4, .03)], rack)
move("Bench Press with Chains", press(), [barbell(), chain(hand())], rack)
move("Chain Press", press(), [two(dumbbell), chain(hand())], rack)
move("Reverse Band Bench Press", press(), [barbell(), band(-.45, 1.75)], [bench, line((-.75, 1.75), (-.15, 1.75))])
boards = still("line", .11, (-.44, .715), (-.16, .715), stage="front")
move("Board Press", press(dict(arm=(-10, 112))), B, [bench, boards])
move("Pin Presses", press(dict(arm=(2, 98))), B, [bench, post(-.36, .78, .04), line((-.5, .79), (-.22, .79), width=.04)])
move("JM Press", press(dict(arm=(32, 122))), B, rack)
move("Dumbbell Bench Press", press(), [two(dumbbell)], rack)
move("Dumbbell Bench Press with Neutral Grip | Close-Grip Dumbbell Press", press(CLOSE), [two(hammer)], rack)
move("One Arm Dumbbell Bench Press", [flat(**LOWERED, arm2=(20, 8)), flat(**PRESSED, arm2=(20, 8))], [dumbbell()], rack)

UPWARD, INCLINED = dict(arm=(126, 0)), dict(arm=(-16, 144))
rise = [incline(**INCLINED), incline(**UPWARD)]
hill = [slope()]
move("Barbell Incline Bench Press - Medium Grip", rise, B, hill)
move("Smith Machine Incline Bench Press", [incline(**INCLINED), incline(arm=(110.6, 0))], B, [*hill, post(-.218, 1.8, .035)])
move("Incline Dumbbell Press", rise, [two(dumbbell)], hill)
move("Hammer Grip Incline DB Bench Press | Incline Dumbbell Bench With Palms Facing In", rise, [two(hammer)], hill)
SUNK, RAISED = dict(arm=(-52, 126)), dict(arm=(70, 0))
fall = [decline(**SUNK), decline(**RAISED)]
move("Decline Barbell Bench Press | Wide-Grip Decline Barbell Bench Press", fall, B, [down_bench])
move("Decline Dumbbell Bench Press", fall, [two(dumbbell)], [down_bench])
move("Decline Smith Press | Smith Machine Decline Press", [decline(**SUNK), decline(arm=(46.6, 0))], B, [down_bench, post(-.236, 1.6, .035)])
move("Decline Close-Grip Bench To Skull Crusher", [decline(arm=(-34, 112)), decline(**RAISED), decline(arm=(82, 100)), decline(**RAISED)], B, [down_bench])

floor_low = dict(arm=(-2, 94))
lying = lambda **k: Side(hip=(0, .11), torso=180, foot=(.42, A), **k)
on_floor = [lying(**floor_low), lying(**PRESSED)]
move("Floor Press", on_floor, B)
move("Floor Press with Chains", on_floor, [barbell(), chain(hand())])
move("Dumbbell Floor Press", on_floor, [two(dumbbell)])
move("One Arm Floor Press", [lying(**floor_low, arm2=(25, 5)), lying(**PRESSED, arm2=(25, 5))], B)
wrist_back = (-.45, -.9)
move("One-Arm Kettlebell Floor Press", [lying(**floor_low, arm2=(25, 5)), lying(**PRESSED, arm2=(25, 5))], [kettlebell(0, wrist_back)])
move("Extended Range One-Arm Kettlebell Floor Press", [Side(hip=(0, .11), torso=180, foot=(.42, A), leg2=(0, 0), **a, arm2=(35, 5)) for a in (floor_low, PRESSED)], [kettlebell(0, wrist_back)])
move("Leg-Over Floor Press", [Side(hip=(0, .11), torso=180, foot=(.42, A), leg2=(62, 95), **floor_low, arm2=(25, 5)), Side(hip=(0, .11), torso=180, foot=(.42, A), leg2=(62, 95), **PRESSED, arm2=(25, 5))], [kettlebell(0, wrist_back)])
move("Alternating Floor Press", [lying(arm=(-2, 94), arm2=(90, 0)), lying(arm=(90, 0), arm2=(-2, 94))], [two(kettlebell, to=wrist_back)])

# Machines and cables
lean = dict(torso=96, hip=(0, .56), foot=(.42, A))
chair = [line((-.2, .43), (.2, .43), width=.09), line((-.19, .52), (-.25, 1.2), width=.08), post(0, .41, .08)]
handles = lambda pivot: many(lever(pivot, hand(), .045, "front"), roller(hand(), .04, layer=GEAR))
back_low, back_high = sit(**lean, arm=(-6, 100)), sit(**lean, arm=(88, 4))
move("Machine Bench Press | Leverage Chest Press", [back_low, back_high], [handles((.12, 1.72))], [*chair, line((-.25, 1.2), (.12, 1.72), width=.05)])
move("Leverage Incline Chest Press", [sit(**lean, arm=(0, 118)), sit(**lean, arm=(122, 4))], [handles((-.42, .92))], [*chair, post(-.42, .92)])
move("Leverage Decline Chest Press", [sit(**lean, arm=(-24, 100)), sit(**lean, arm=(62, 4))], [handles((.12, 1.72))], [*chair, line((-.25, 1.2), (.12, 1.72), width=.05)])
move("Cable Chest Press", [back_low, back_high], [rope(-.62, 1.12)], chair)
move("Incline Cable Chest Press", [incline(**INCLINED), incline(**UPWARD)], [rope(-.95, .35)], hill)
split_ = dict(hip=(0, .84), torso=84, foot=(.28, A), foot2=(-.3, A + .06), toes2=-35)
move("Standing Cable Chest Press", [Side(**split_, arm=(-12, 104)), Side(**split_, arm=(90, 4))], [rope(-.8, 1.2)])
move("Band Chest Press", [Side(**split_, arm=(-12, 104)), Side(**split_, arm=(90, 4))], [band(-.8, 1.2)], [post(-.82, 1.5)])
move("Svend Press", [up(arm=(2, 122)), up(arm=(84, 4))], [disc(.12)])
walk = lambda n, arm: Side(hip=(.0, .84), torso=74, **(dict(foot=(.3, A), foot2=(-.34, A + .08), toes2=-40) if n else dict(foot2=(.3, A), foot=(-.34, A + .08), toes=-40, toes2=0)), arm=arm)
sledge = many(line((-1.5, .06), (-1.05, .06), width=.07), line((-1.28, .1), (-1.28, .32), width=.12))
move("Forward Drag with Press", [walk(1, (-10, 100)), walk(1, (88, 4)), walk(0, (-10, 100)), walk(0, (88, 4))], [shape("behind", "line", .03, lambda f: [(-1.05, .08), hand()(f)])], [sledge], loop=True)

# Push-ups
H = (1.28, .045)
high, down_ = plank(18.2, H), plank(4, H)
move("Pushups | Push-Up Wide | Pushups (Close and Wide Hand Positions)", [down_, high])
tight = (1.18, .045)
move("Push-Ups - Close Triceps Position", [plank(4, tight), plank(18, tight)])
move("Close-Grip Push-Up off of a Dumbbell", [plank(7, (1.24, .13)), plank(21, (1.24, .13))], [bar_with_heads(lambda f: ((1.13, .075), (1.35, .075)), "front")])
move("Single-Arm Push-Up", [plank(5, H, hand2=None, arm2=(-18, 40)), plank(18.2, H, arm2=(-18, 40))])
lifted = (0, .56)
move("Decline Push-Up | Push-Ups With Feet Elevated", [plank(-15, (1.22, .045), lifted), plank(-1.2, (1.22, .045), lifted)], [], [box(-.26, .16, .42)])
move("Push-Ups With Feet On An Exercise Ball", [plank(-15, (1.22, .045), (0, .57), toes=-95), plank(-1.2, (1.22, .045), (0, .57), toes=-95)], [], [dot(.02, .26, .26)])
over = (1.06, .5)
raised = [plank(25, over), plank(39, over)]
move("Incline Push-Up | Incline Push-Up Medium | Incline Push-Up Wide", raised, [], [pad((.86, .44), (1.36, .44))])
move("Incline Push-Up Close-Grip | Incline Push-Up Reverse Grip", [plank(26, (1.0, .56)), plank(42, (1.0, .56))], [shape("front", "dot", .04, lambda f: [(1.0, .56)])], [post(1.0, 1.5, .035)])
move("Suspended Push-Up", [plank(16, (1.2, .3)), plank(29.5, (1.2, .3))], [shape("front", "line", .03, lambda f: [(1.12, 1.9), hand()(f)]), roller(hand(), .04, layer=GEAR)], [line((.9, 1.9), (1.35, 1.9))])
move("Push Up to Side Plank", [plank(4, H), plank(18.2, H), plank(19, H, arm2=(-92, 0))])
move("Clock Push-Up", [plank(4, H), plank(18.2, H), Side(hip=(.8, .56), torso=20, foot=(0, .3), toes=-70, arm=(60, 10)), plank(18.2, H)])
move("Plyo Kettlebell Pushups", [plank(6, H, hand2=(1.24, .26)), plank(19, H, hand2=(1.24, .26)), plank(19, H, hand2=(1.24, .26), torso=14), plank(6, H, hand2=(1.24, .26))][:2], [shape("far", "dot", .1, lambda f: [(1.29, .11)]), shape("far", "line", .035, lambda f: [(1.29, .11), (1.29, .25)])])
upside = lambda h: Front(hip=(0, h + .505), arm=holds(h + .505, (.33, 2 * h + .97)), leg=(4, 2), turn=180)
move("Handstand Push-Ups", [upside(.345), upside(.545)], [], [line((-.75, 1.95), (.75, 1.95), width=.02)])
move("Pike Push-Up", [Side(hip=(.52, .84), torso=-52, foot=(0, .16), toes=-55, hand=(.98, .045)), Side(hip=(.5, .88), torso=-32, foot=(0, .16), toes=-55, hand=(1.12, .045))][::1])

# Dips
bars = [line((-.34, 1.18), (.36, 1.18), width=.05), post(-.28, 1.17), post(.3, 1.17)]


def dip(torso, x, legs=(4, 70)):
    grip = (x, 1.2)
    return [Side(hip=(0, .89), torso=torso + 4, hand=grip, leg=legs), Side(hip=(0, 1.25), torso=torso, hand=grip, leg=legs)]


move("Dips - Triceps Version | Parallel Bar Dip", dip(88, .02), [], bars)
move("Dips - Chest Version", dip(70, .1, (-6, 70)), [], bars)
move("Ring Dips", dip(86, .03), [shape("front", "line", .03, lambda f: [(.03, 2.2), (.03, 1.27)]), shape("front", "ring", .08, lambda f: [(.03, 1.2)])], [line((-.3, 2.2), (.36, 2.2))])
move("Dip Machine", [sit(hip=(0, .56), torso=92, arm=(-34, 96)), sit(hip=(0, .56), torso=92, arm=(10, 6))], [handles((-.5, .72))], [*chair, post(-.5, .72)])
seat_edge = (-.14, .47)
behind = lambda h, f=(.72, .09), **k: Side(**{"hip": (.06, h), "torso": 93, "hand": seat_edge, "foot": f, "toes": 45, **k})
back_bench = pad((-.62, .41), (-.12, .41))
move("Bench Dips", [behind(.22), behind(.53)], [], [back_bench])
move("Weighted Bench Dip", [behind(.24, (.76, .5)), behind(.55, (.76, .5))], [shape("front", "ring", .14, lambda f: [plus(mix(f.hip, f.legs[0]["joints"][1], .45), (0, .13))]), shape("front", "dot", .03, lambda f: [plus(mix(f.hip, f.legs[0]["joints"][1], .45), (0, .13))])], [back_bench, pad((.66, .39), (1.06, .39))])

# Over the head, seen from the side
TOP = dict(arm=(174, 2))
CHIN = dict(arm=(18, 142))
NAPE = dict(arm=(-10, -165))
standing = [up(**CHIN), up(**TOP)]
move("Standing Military Press | Barbell Shoulder Press", standing, B)
move("Seated Barbell Military Press", [sit(**CHIN), sit(**TOP)], B, [backrest])
nape = lambda who: [who(hand=plus(who().at(-.13, .1), (0, 0))), who(arm=(178, 0))]
move("Standing Barbell Press Behind Neck", nape(up), B)
move("Bradford/Rocky Presses", [sit(**CHIN), sit(arm=(150, 62)), sit(hand=sit().at(-.13, .12))], B, [backrest])
move("Standing Bradford Press", [up(**CHIN), up(arm=(150, 62)), up(hand=up().at(-.13, .12))], B)
dip_ = lambda arms: low(89, (-.02, .8), **arms)
move("Push Press", [up(**CHIN), dip_(CHIN), up(**TOP)], B)
move("Push Press - Behind the Neck", [up(hand=up().at(-.13, .1)), low(89, (-.02, .8), hand=low(89, (-.02, .8)).at(-.13, .1)), up(arm=(178, 0))], B)
lunge_ = lambda h, **k: Side(hip=(0, h), torso=89, foot=(.36, A), foot2=(-.44, A + .09), toes2=-45, **k)
move("Power Jerk", [up(**CHIN), dip_(CHIN), low(88, (-.05, .78), **TOP), up(**TOP)], B)
move("Split Jerk", [up(**CHIN), dip_(CHIN), lunge_(.68, **TOP), up(**TOP)], B)
move("Jerk Balance", [lunge_(.78, **CHIN), lunge_(.64, **TOP)], B)
move("Smith Machine Overhead Shoulder Press", [sit(hand=(.12, 1.12), straight=True), sit(hand=(.12, 1.6), straight=True)], B, [backrest, post(.12, 2.0, .035)])
seat_press = [sit(**CHIN), sit(**TOP)]
move("Machine Shoulder (Military) Press | Leverage Shoulder Press", seat_press, [handles((-.5, 1.05))], [backrest, post(-.5, 1.05)])
move("Anti-Gravity Press", [Side(hip=(-.12, .62), torso=36, foot=(-.62, .16), toes=-60, arm=(30, 140)), Side(hip=(-.12, .62), torso=36, foot=(-.62, .16), toes=-60, arm=(168, 0))], B, [line((-.16, .43), (.42, .85), width=.08), post(.2, .68, .04), post(-.1, .45, .04)])

# Over the head, seen from the front
SHOULDERS, ABOVE = (38, 168), (170, 178)
D = [bell(0), bell(1)]
to_top = [front(arm=SHOULDERS), front(arm=ABOVE)]
move("Dumbbell Shoulder Press | Standing Dumbbell Press", to_top, D)
seat_front = [line((-.22, .42), (.22, .42), width=.09), post(0, .4, .06)]
sit_top = [front_sit(arm=SHOULDERS), front_sit(arm=ABOVE)]
move("Seated Dumbbell Press", sit_top, D, seat_front)
move("Seated Cable Shoulder Press | Cable Shoulder Press", sit_top, [shape("behind", "line", .018, lambda f: [(.5, .1), f.arms[0][2]]), shape("behind", "line", .018, lambda f: [(-.5, .1), f.arms[1][2]]), bell(0, flat=False), bell(1, flat=False)], [*seat_front, dot(.5, .1, .05), dot(-.5, .1, .05)])
move("Alternating Cable Shoulder Press", [front(arm=SHOULDERS, arm2=ABOVE), front(arm=ABOVE, arm2=SHOULDERS)], [shape("behind", "line", .018, lambda f: [(.5, .1), f.arms[0][2]]), shape("behind", "line", .018, lambda f: [(-.5, .1), f.arms[1][2]]), bell(0, flat=False), bell(1, flat=False)], [dot(.5, .1, .05), dot(-.5, .1, .05)])
move("Standing Alternating Dumbbell Press | See-Saw Press (Alternating Side Press)", [front(arm=SHOULDERS, arm2=ABOVE), front(arm=ABOVE, arm2=SHOULDERS)], D)
AT_SIDE = (30, -28, .9, .9)
move("Dumbbell One-Arm Shoulder Press", [front(arm=SHOULDERS, arm2=AT_SIDE), front(arm=ABOVE, arm2=AT_SIDE)], [bell(0)])
ends = [bell(0, flat=False), bell(1, flat=False)]
NARROW = (14, 172)
move("Standing Palms-In Dumbbell Press", [front(arm=NARROW), front(arm=ABOVE)], ends)
move("Standing Palm-In One-Arm Dumbbell Press", [front(arm=NARROW, arm2=AT_SIDE), front(arm=ABOVE, arm2=AT_SIDE)], ends[:1])
move("Arnold Dumbbell Press", [front_sit(arm=(6, 186, .8, .95)), front_sit(arm=(62, 172)), front_sit(arm=ABOVE)], D, seat_front)
move("Cuban Press", [front(arm=(6, 4)), front(arm=(90, 0)), front(arm=(90, 178)), front(arm=ABOVE)], D)
bands = [shape("behind", "line", .03, lambda f, n=n, x=x: [(x, .04), f.arms[n][2]]) for n, x in ((0, .14), (1, -.14))]
move("Shoulder Press - With Bands | Band Overhead Press", to_top, bands)

kb = lambda n=0: many(shape("front", "line", .035, lambda f: [f.arms[n][2], plus(f.arms[n][2], ((1 if n == 0 else -1) * .09, -.07))]), shape("front", "dot", .09, lambda f: [plus(f.arms[n][2], ((1 if n == 0 else -1) * .12, -.1))]))
both = [kb(0), kb(1)]
K = (16, 176)
move("Two-Arm Kettlebell Military Press", [front(arm=K), front(arm=ABOVE)], both)
move("Kettlebell Seated Press", [front_sit(arm=K, arm2=AT_SIDE), front_sit(arm=ABOVE, arm2=AT_SIDE)], [kb()], seat_front)
move("Alternating Kettlebell Press | Kettlebell Seesaw Press", [front(arm=K, arm2=ABOVE), front(arm=ABOVE, arm2=K)], both)
move("Kettlebell Arnold Press", [front(arm=(4, 188, .8, .9), arm2=AT_SIDE), front(arm=(60, 172), arm2=AT_SIDE), front(arm=ABOVE, arm2=AT_SIDE)], [kb()])
move("One-Arm Kettlebell Military Press To The Side", [front(arm=K, arm2=AT_SIDE), front(arm=(150, 158), arm2=AT_SIDE)], [kb()])
move("One-Arm Kettlebell Para Press", [front(arm=(52, 174), arm2=AT_SIDE), front(arm=ABOVE, arm2=AT_SIDE)], [kb()])
crouch = dict(hip=(0, .82), leg=((.17, .47), (.13, A), 1, 1))
move("Double Kettlebell Push Press | Two-Arm Kettlebell Jerk", [front(arm=K), front(arm=K, **crouch), front(arm=ABOVE)], both)
move("One-Arm Kettlebell Push Press", [front(arm=K, arm2=AT_SIDE), front(arm=K, arm2=AT_SIDE, **crouch), front(arm=ABOVE, arm2=AT_SIDE)], [kb()])
over_kb = lambda n=0: kettlebell(n, (-.35, -.93))
one = dict(arm2=(10, 20))
move("One-Arm Kettlebell Jerk", [up(grip=(.08, -.04), **one), low(89, (-.02, .8), grip=(.08, -.04), **one), low(88, (-.05, .78), arm=(176, 0), **one), up(arm=(176, 0), **one)], [over_kb()])
move("Double Kettlebell Jerk", [up(grip=(.08, -.04)), low(89, (-.02, .8), grip=(.08, -.04)), low(88, (-.05, .78), arm=(176, 0)), up(arm=(176, 0))], [two(kettlebell, to=(-.35, -.93))])
move("One-Arm Kettlebell Split Jerk", [up(grip=(.08, -.04), **one), low(89, (-.02, .8), grip=(.08, -.04), **one), lunge_(.68, arm=(176, 0), **one), up(arm=(176, 0), **one)], [over_kb()])
