"""Squats, deadlifts, lifts from the ground, lunges, hips and lower legs."""
from figure import ANKLE as A, Front, Side, plus, way
from gear import *
from register import move, tempo
from stances import BACK, RACK, low, up

OUT = dict(arm=(88, 0))
GOBLET = dict(grip=(.16, -.1))


def squat(arms, gear=(), props=(), torso=62, hip=(-.25, .5), **k):
    return [up(**arms), low(torso, hip, **arms)], gear, props


# Squats
back = squat(BACK, [on_back()])
move("Barbell Squat | Barbell Full Squat | Olympic Squat | Speed Squats | Weighted Squat | Barbell Squat | Narrow Stance Squats", *back)
move("Squat with Chains", *squat(BACK, [on_back(), chain(lambda f: f.at(-.1, .03))]))
move("Squat with Bands | Squats - With Bands", *squat(BACK, [on_back(), between_places(lambda f: f.at(-.1, .03), lambda f: (0, .03))]))
move("Reverse Band Power Squat", *squat(BACK, [on_back(), between_places(lambda f: f.at(-.1, .03), lambda f: (-.02, 2.1))], [line((-.35, 2.1), (.3, 2.1), width=.05)]))
move("Squat with Plate Movers | Smith Machine Squat", *squat(BACK, [on_back()], [post(-.02, 2.0, .035)], torso=74, hip=(-.2, .5)))
bench_low = [box(-.62, -.2, .4)]
to_box = dict(torso=60, hip=(-.33, .5))
move("Barbell Squat To A Bench | Box Squat | Speed Box Squat", *squat(BACK, [on_back()], bench_low, **to_box))
move("Box Squat with Chains", *squat(BACK, [on_back(), chain(lambda f: f.at(-.1, .03))], bench_low, **to_box))
move("Box Squat with Bands", *squat(BACK, [on_back(), between_places(lambda f: f.at(-.1, .03), lambda f: (0, .03))], bench_low, **to_box))
move("Reverse Band Box Squat", *squat(BACK, [on_back(), between_places(lambda f: f.at(-.1, .03), lambda f: (-.05, 2.1))], [*bench_low, line((-.4, 2.1), (.3, 2.1), width=.05)], **to_box))
front = dict(torso=76, hip=(-.2, .47))
move("Front Barbell Squat | Front Squat (Clean Grip)", *squat(RACK, [on_chest()], **front))
move("Front Barbell Squat To A Bench", *squat(RACK, [on_chest()], bench_low, torso=72, hip=(-.33, .5)))
move("Frankenstein Squat", *squat(OUT, [on_chest()], **front))
move("Zercher Squats", *squat(dict(arm=(28, 105)), [plates(lambda f: plus(f.arms[0]["joints"][1], (.05, .05)))], **front))
move("Overhead Squat", *squat(dict(arm=(172, 0)), [barbell()], torso=74, hip=(-.2, .47)))
move("One-Arm Overhead Kettlebell Squats", *squat(dict(arm=(174, 0), arm2=(60, 10)), [kettlebell(0, "arm")], torso=74, hip=(-.2, .47)))
move("Bodyweight Squat | Sit Squats", [up(), low(60, **OUT)])
move("Freehand Jump Squat", [low(55, arm=(-40, 5)), Side(hip=(0, 1.2), arm=(165, 5), leg=(3, 8, 55))])
move("Weighted Jump Squat", [low(62, **BACK), Side(hip=(0, 1.15), leg=(3, 8, 55), **BACK)], [on_back()])
move("Goblet Squat", *squat(GOBLET, [kettlebell(0)], **front))
move("Front Squats With Two Kettlebells", *squat(RACK, [kettlebell(0, (.75, -.65))], **front))
move("Dumbbell Squat", *squat(dict(arm=(2, 0)), [two(hammer)], torso=66, hip=(-.24, .55)))
move("Dumbbell Squat To A Bench", *squat(dict(arm=(2, 0)), [two(hammer)], bench_low, torso=64, hip=(-.33, .5)))
move("Barbell Hack Squat", [up(arm=(-12, 0)), Side(hip=(-.12, .5), torso=74, foot=(0, A + .05), toes=-14, arm=(-26, 0))], [barbell()])
move("Jerk Dip Squat", [up(**RACK), low(88, (-.02, .78), **RACK)], [on_chest()])
move("Weighted Sissy Squat", [up(arm=(10, 100)), Side(hip=(.08, .52), torso=118, foot=(-.1, A + .09), toes=-38, arm=(10, 100))], [disc(.15)])
move("Kneeling Squat", [Side(foot=(-.43, .06), toes=185, leg=(0, 90), **BACK), Side(hip=(-.32, .22), torso=66, foot=(-.43, .06), toes=185, **BACK)], [on_back()])
move("Kneeling Jump Squat", [Side(foot=(-.43, .06), toes=185, leg=(20, 110), torso=70, **BACK), low(62, **BACK)], [on_back()])
single = dict(leg2=(130, 5), arm=(88, 0))
move("One Leg Barbell Squat", [Side(hip=(0, .87), torso=85, foot=(.1, A), foot2=(-.62, .5), toes2=195, **BACK), Side(hip=(-.02, .5), torso=78, foot=(.14, A), foot2=(-.62, .5), toes2=195, **BACK)], [on_back()], [pad((-.95, .42), (-.52, .42))])
move("Smith Machine Pistol Squat", [up(leg2=(35, 5), **BACK), low(68, (-.2, .4), leg2=(118, 5), **BACK)], [on_back()], [post(-.04, 2.0, .035)])
move("Kettlebell Pistol Squat", [up(leg2=(35, 5), **GOBLET), low(62, (-.2, .37), leg2=(125, 5), **GOBLET)], [kettlebell(0)])
move("Single-Leg High Box Squat", [up(leg2=(35, 5)), low(60, (-.3, .56), leg2=(108, 5), arm=(80, 0))], [], [box(-.62, -.18, .46)])

wide = lambda hip, arm, **k: Front(hip=(0, hip), leg=((.42, .46), (.36, A), 1, 1, (.09, -.04)), arm=arm, **k)
tall = lambda arm, **k: Front(hip=(0, .88), leg=((.21, .48), (.36, A), 1, 1, (.09, -.04)), arm=arm, **k)
move("Wide Stance Barbell Squat", [tall((40, 158, .75, .85)), wide(.5, (40, 158, .75, .85))], [long_bar(.75, .4)])
move("Plie Dumbbell Squat", [tall((-22, -22)), wide(.5, (-22, -22))], [upright()])
move("Jefferson Squats", [tall((0, 0)), wide(.5, (0, 0), size=.92)], [long_bar(.5, .34)])
move("Squat Jerk", [up(**RACK), low(90, (-.02, .8), **RACK), low(74, (-.2, .47), arm=(172, 0))], [barbell()])
move("Kettlebell Turkish Get-Up (Squat style)", [Side(hip=(0, .12), torso=180, arm=(90, 0), arm2=(20, 5), foot=(.38, A), leg2=(0, 0)), Side(hip=(0, .12), torso=115, arm=(150, 0), hand2=(-.42, .04), foot=(.38, A), leg2=(68, 0)), Side(hip=(.16, .45), torso=74, foot=(.38, A), foot2=(.34, A), arm=(172, 0), arm2=(70, 10)), Side(foot=(.38, A), leg=(3, 6), arm=(176, 0))], [kettlebell(0, "arm")])

# Squats in a machine
sled = lambda f: None


def press(angle, near_, far_, hip=(0, .34), torso=152, **k):
    return [Side(hip=hip, torso=torso, foot=plus(hip, way(angle, near_)), toes=angle + 90, arm=(20, 20), straight=True, **k), Side(hip=hip, torso=torso, foot=plus(hip, way(angle, far_)), toes=angle + 90, arm=(20, 20), **k)]


seat = [line((-.62, .52), (-.02, .2), width=.09), line((-.02, .2), (.12, .27), width=.09), post(-.45, .4, .05)]
rail = lambda angle, x=0, y=.12: line(plus((x, y), way(angle, .25)), plus((x, y), way(angle, 1.25)), width=.04)
move("45° Leg Press | Leg Press | Narrow Stance Leg Press", press(42, .46, .82), [at_foot()], [*seat, rail(42, .12, .14)])
move("Smith Machine Leg Press", press(82, .46, .82, (0, .13), 180), [at_foot()], [post(-.12, 1.6, .035)])
move("Calf Press On The Leg Press Machine | Calf Press", [Side(hip=(0, .34), torso=152, foot=plus((0, .34), way(42, .74)), toes=150, arm=(20, 20), straight=True), Side(hip=(0, .34), torso=152, foot=plus((0, .34), way(42, .8)), toes=100, arm=(20, 20))], [at_foot(tilt=0, off=.05)], [*seat, rail(42, .12, .14)])


def hack(torso=112, slide=.4, **k):
    top = (-.18, .98)
    return [Side(hip=top, torso=torso, foot=(.12, .2), toes=-25, grip=(.1, .02), **k), Side(hip=plus(top, way(torso + 180, slide)), torso=torso, foot=(.12, .2), toes=-25, grip=(.1, .02), **k)]


def rests(f, a, b):
    return [f.at(-.15, a), plus(f.hip, plus(way(f.torso + 90, .15), way(f.torso, b)))]


back_pad = shape("behind", "line", .07, lambda f: rests(f, .14, -.08), layer=PROP)
move("Hack Squat | Narrow Stance Hack Squats", hack(), [back_pad], [line((-.02, .1), (.36, -.0 + .03), width=.06), line((-.24, .1), (-.72, 1.55), width=.045)])
move("Lying Machine Squat", [Side(hip=(-.02, .42), torso=172, foot=(.8, .52), toes=95, grip=(.1, .02)), Side(hip=(.32, .37), torso=172, foot=(.8, .52), toes=95, grip=(.1, .02))], [back_pad], [line((-.95, .24), (.85, .24), width=.04), line((.88, .24), (.88, .8), width=.07), post(-.7, .24), post(.6, .24)])
move("Chair Squat", [up(leg=(8, 6), torso=88, arm=(20, 70)), low(92, (-.32, .5), arm=(20, 70))], [plates(lambda f: f.at(-.02, .06))], [post(-.36, 1.9, .035)])

# From the ground
START = dict(hip=(-.34, .58), torso=30, foot=(0, A), hand=(.07, .225))
HANG = dict(arm=(6, 2))
pull = [Side(**START), up(**HANG)]
move("Barbell Deadlift | Clean Deadlift | Axle Deadlift | Snatch Deadlift", pull, [barbell(.2)])
move("Deadlift with Chains", pull, [barbell(.2), chain(hand())])
move("Deadlift with Bands", pull, [barbell(.2), band(0, .03)])
move("Reverse Band Deadlift", pull, [barbell(.2), band(.06, 2.0)], [line((-.3, 2.0), (.4, 2.0))])
move("Deficit Deadlift", [Side(hip=(-.36, .66), torso=17, foot=(0, A + .13), hand=(.07, .225)), Side(foot=(0, A + .13), leg=(3, 6), **HANG)], [barbell(.2)], [box(-.18, .26, .13)])
move("Trap Bar Deadlift | Rickshaw Deadlift | Leverage Deadlift | Car Deadlift", [Side(hip=(-.27, .53), torso=50, foot=(0, A), hand=(.0, .34)), up(arm=(2, 2))], [plates(hand(), .2, "behind")])
move("Cable Deadlifts", [Side(hip=(-.27, .52), torso=52, foot=(0, A), hand=(.04, .33)), up(arm=(5, 2))], [rope(.22, .04, tower=False)], [box(-.2, .3, .05)])
move("Kettlebell Deadlift", [Side(hip=(-.33, .55), torso=36, foot=(0, A), hand=(.05, .32)), up(arm=(4, 2))], [kettlebell(0)])
from_blocks = [Side(hip=(-.33, .68), torso=36, foot=(0, A), hand=(.08, .5)), up(**HANG)]
move("Rack Pulls", from_blocks, [barbell(.2)], [line((.16, .03), (.16, .46), width=.04), line((-.02, .44), (.3, .44), width=.04)])
move("Rack Pull with Bands", from_blocks, [barbell(.2), band(.02, .03)], [line((.16, .03), (.16, .46), width=.04), line((-.02, .44), (.3, .44), width=.04)])
sumo = [wide(.52, (-12, -4), size=.72), tall((-12, -6))]
move("Sumo Deadlift", sumo, [long_bar(.72, .42)])
move("Sumo Deadlift with Bands", sumo, [long_bar(.72, .42), band(-.42, .03, 1), band(.42, .03, 0)])
move("Sumo Deadlift with Chains", sumo, [long_bar(.72, .42), shape("behind", "line", .035, lambda f: [(-.62, f.arms[0][2][1]), (-.62, .03)]), shape("behind", "line", .035, lambda f: [(.62, f.arms[0][2][1]), (.62, .03)])])
move("Reverse Band Sumo Deadlift", sumo, [long_bar(.72, .42), shape("behind", "line", .03, lambda f: [(-.6, f.arms[0][2][1]), (-.5, 2.05)]), shape("behind", "line", .03, lambda f: [(.6, f.arms[0][2][1]), (.5, 2.05)])], [line((-.75, 2.05), (.75, 2.05))])
move("One-Arm Side Deadlift", [low(70, (-.24, .52), arm=(2, 0), arm2=(20, 40)), up(arm=(2, 0), arm2=(10, 20))], [shape("front", "line", .04, lambda f: [plus(hand()(f), (-.62, 0)), plus(hand()(f), (.62, 0))]), shape("front", "line", .07, lambda f: [plus(hand()(f), (-.58, -.16)), plus(hand()(f), (-.58, .16))]), shape("front", "line", .07, lambda f: [plus(hand()(f), (.58, -.16)), plus(hand()(f), (.58, .16))])])

HINGED = dict(hip=(-.24, .86), torso=12, foot=(0, A))
hinge = [up(**HANG), Side(**HINGED, hand=(.13, .43))]
move("Romanian Deadlift | Stiff-Legged Barbell Deadlift | Wide Stance Stiff Legs", hinge, [barbell(.17)])
move("Smith Machine Stiff-Legged Deadlift", hinge, [barbell(.17)], [post(.13, 2.0, .035)])
move("Romanian Deadlift from Deficit", [Side(foot=(0, A + .15), leg=(3, 6), **HANG), Side(hip=(-.24, 1.01), torso=4, foot=(0, A + .15), hand=(.13, .5))], [barbell(.17)], [box(-.18, .26, .15)])
move("Dumbbell Romanian Deadlift | Stiff-Legged Dumbbell Deadlift", hinge, [two(dumbbell)])
move("Kettlebell One-Legged Deadlift", [up(arm=(4, 2)), Side(hip=(-.03, .9), torso=4, foot=(0, A), arm=(84, 0), leg2=(-8, 5, 0))], [kettlebell(0)])
bow = [up(**BACK), Side(**{**HINGED, "torso": 18}, **BACK)]
move("Good Morning | Stiff Leg Barbell Good Morning", bow, [on_back()])
move("Good Morning off Pins | Hanging Bar Good Morning", bow, [on_back()], [line((.12, .03), (.12, .84), width=.04), line((.0, .82), (.34, .82), width=.04)])
move("Band Good Morning", bow, [between_places(lambda f: f.at(-.08, .03), lambda f: (.02, .03))])
move("Bodyweight Good Morning", [up(grip=(-.02, .16)), Side(**{**HINGED, "torso": 18}, grip=(-.02, .16))])
move("Seated Good Mornings", [Side(hip=(0, .53), torso=88, foot=(.42, A), **BACK), Side(hip=(0, .53), torso=32, foot=(.42, A), **BACK)], [on_back()], [pad((-.25, .42), (.22, .42))])
through = [Side(hip=(-.25, .82), torso=18, foot=(0, A), hand=(-.16, .58)), up(arm=(12, 2))]
move("Pull Through", through, [rope(-1.0, .25)])
move("Band Good Morning (Pull Through)", through, [band(-1.0, .2)], [post(-1.0, .5)])

# Cleans and snatches
low_start = Side(**START)
long_ = Side(hip=(.04, 1.0), torso=94, foot=(.03, A + .08), toes=-30, arm=(4, 2))
high_pull = Side(hip=(.03, .98), torso=92, foot=(.03, A + .07), toes=-28, grip=(.1, -.16))
racked = up(**RACK)
rack_low = low(76, (-.2, .47), **RACK)
rack_half = low(82, (-.12, .74), **RACK)
hang_start = Side(hip=(-.22, .8), torso=42, foot=(0, A), hand=(.09, .62))
knee_start = Side(hip=(-.27, .74), torso=32, foot=(0, A), hand=(.1, .47))
block_start = Side(hip=(-.3, .66), torso=36, foot=(0, A), hand=(.08, .45))
blocks = [box(-.0, .3, .22)]
over = dict(arm=(176, 0))
over_low, over_half, over_up = low(76, (-.2, .47), **over), low(84, (-.1, .76), **over), up(**over)
b2 = [barbell(.2)]
move("Clean", [low_start, long_, rack_low, racked], b2)
move("Power Clean", [low_start, long_, rack_half, racked], b2)
move("Clean from Blocks", [block_start, long_, rack_low, racked], b2, blocks)
move("Power Clean from Blocks", [block_start, long_, rack_half, racked], b2, blocks)
move("Hang Clean", [hang_start, long_, rack_low, racked], b2)
move("Hang Clean - Below the Knees", [knee_start, long_, rack_low, racked], b2)
move("Smith Machine Hang Power Clean", [hang_start, long_, rack_half, racked], b2, [post(.08, 2.0, .035)])
move("Clean Pull", [low_start, Side(hip=(.04, 1.0), torso=94, foot=(.03, A + .08), toes=-30, arm=(4, 2), shrug=.05)], b2)
move("Clean Shrug | Snatch Shrug", [up(**HANG), Side(hip=(.03, 1.0), torso=92, foot=(.03, A + .08), toes=-30, arm=(4, 2), shrug=.06)], b2)
move("Clean and Jerk", [low_start, long_, rack_low, racked, low(88, (-.03, .8), **RACK), Side(hip=(0, .72), foot=(.32, A), foot2=(-.42, A + .1), toes2=-45, **over), over_up], b2)
move("Clean and Press", [low_start, long_, racked, over_up], b2)
split_rack = Side(hip=(0, .62), torso=88, foot=(.36, A), foot2=(-.48, A + .08), toes2=-45, **RACK)
move("Split Clean", [low_start, long_, split_rack, racked], b2)
move("Snatch", [low_start, long_, over_low, over_up], b2)
move("Power Snatch", [low_start, long_, over_half, over_up], b2)
move("Muscle Snatch", [low_start, high_pull, over_up], b2)
move("Snatch from Blocks", [block_start, long_, over_low, over_up], b2, blocks)
move("Power Snatch from Blocks", [block_start, long_, over_half, over_up], b2, blocks)
move("Hang Snatch", [hang_start, long_, over_low, over_up], b2)
move("Hang Snatch - Below Knees", [knee_start, long_, over_low, over_up], b2)
move("Snatch Pull", [low_start, high_pull], b2)
move("Split Snatch", [low_start, long_, Side(hip=(0, .6), torso=88, foot=(.36, A), foot2=(-.48, A + .08), toes2=-45, **over), over_up], b2)
move("Snatch Balance | Heaving Snatch Balance", [up(**BACK), low(88, (-.03, .8), **BACK), over_low], [barbell(.17)])
move("Rack Delivery", [up(grip=(.1, -.02)), up(grip=(.16, .1))], [barbell(.17)])

# The same with a dumbbell or kettlebell
kb = [kettlebell(0)]
between_knees = Side(hip=(-.25, .78), torso=34, foot=(0, A), hand=(-.12, .55), arm2=(30, 10))
rack1 = up(grip=(.08, -.06), arm2=(10, 20))
move("Dumbbell Clean", [Side(hip=(-.33, .56), torso=34, foot=(0, A), hand=(.06, .28)), long_, rack_half, racked], [two(hammer)])
turned = [kettlebell(0, "arm")]
move("Kettlebell Dead Clean", [Side(hip=(-.33, .55), torso=36, foot=(0, A), hand=(.05, .32), arm2=(30, 10)), rack1], [kettlebell(0)])
move("One-Arm Kettlebell Clean | Kettlebell Hang Clean | One-Arm Open Palm Kettlebell Clean", [between_knees, rack1], kb)
move("Alternating Hang Clean | Double Kettlebell Alternating Hang Clean", [Side(hip=(-.2, .82), torso=44, foot=(0, A), arm=(40, 0), grip2=(.08, -.06)), Side(hip=(-.2, .82), torso=44, foot=(0, A), grip=(.08, -.06), arm2=(40, 0))], [two(kettlebell)])
both_knees = Side(hip=(-.25, .78), torso=34, foot=(0, A), hand=(-.12, .55))
move("Two-Arm Kettlebell Clean | Open Palm Kettlebell Clean", [both_knees, up(grip=(.08, -.06))], [two(kettlebell)])
move("Bottoms-Up Clean From The Hang Position", [between_knees, up(arm=(15, 135), arm2=(10, 20))], [kettlebell(0, "arm")])
move("One-Arm Kettlebell Clean and Jerk", [between_knees, rack1, low(88, (-.03, .8), grip=(.08, -.06), arm2=(10, 20)), up(arm=(178, 0), arm2=(10, 20))], [kettlebell(0, (-.35, -.93))])
move("One-Arm Kettlebell Snatch", [between_knees, Side(hip=(.03, .98), torso=92, foot=(.03, A + .07), toes=-28, grip=(.1, -.12), arm2=(10, 20)), up(arm=(178, 0), arm2=(10, 20))], [kettlebell(0, (-.35, -.93))])
move("Double Kettlebell Snatch", [both_knees, high_pull, up(arm=(178, 0))], [kettlebell(0, (-.35, -.93))])
move("One-Arm Kettlebell Split Snatch", [between_knees, Side(hip=(0, .68), torso=88, foot=(.34, A), foot2=(-.44, A + .1), toes2=-45, arm=(178, 0), arm2=(10, 20)), up(arm=(178, 0), arm2=(10, 20))], [kettlebell(0, (-.35, -.93))])
move("One-Arm Kettlebell Swings", [between_knees, up(arm=(88, 0), arm2=(-20, 10))], [kettlebell(0, "arm")])
move("Vertical Swing", [both_knees, up(arm=(120, 0))], [along(0, .11)])
move("Kettlebell Sumo High Pull", [wide(.5, (-14, -14), size=.8), tall((95, -52, .9, .8))], [shape("front", "line", .04, lambda f: [f.arms[0][2], plus(f.arms[0][2], (-f.arms[0][2][0], -.1))]), shape("front", "line", .04, lambda f: [f.arms[1][2], plus(f.arms[1][2], (-f.arms[1][2][0], -.1))]), shape("front", "dot", .1, lambda f: [(0, f.arms[0][2][1] - .17)])])
move("Kettlebell Thruster", [low(76, (-.2, .47), **RACK), up(arm=(178, 0))], [kettlebell(0, (-.35, -.93))])

# Lunges
def split(hip, front_=.42, back_=-.42, torso=88, **k):
    return Side(hip=(.0, hip), torso=torso, foot=(front_, A), foot2=(back_, A + .09), toes2=-48, **k)


def lunge(arms, gear=(), **k):
    return [up(**arms), Side(hip=(.12, .5), torso=86, foot=(.5, A), foot2=(-.36, A + .1), toes2=-52, **arms)], gear


def rear(arms, gear=()):
    return [up(**arms), Side(hip=(-.3, .5), torso=80, foot=(.06, A), foot2=(-.78, A + .1), toes2=-52, **arms)], gear


hang_two = dict(arm=(2, 2))
move("Barbell Lunge", *lunge(BACK, [on_back()]))
move("Dumbbell Lunges", *lunge(hang_two, [two(hammer)]))
move("Dumbbell Rear Lunge", *rear(hang_two, [two(hammer)]))
move("Bodyweight Reverse Lunge", *rear(dict(arm=(20, 70))))


def walking(arms, gear=()):
    near_low = Side(hip=(.06, .5), torso=88, foot=(.44, A), foot2=(-.42, A + .1), toes2=-52, **arms)
    far_low = Side(hip=(.06, .5), torso=88, foot2=(.44, A), foot=(-.42, A + .1), toes=-52, toes2=0, **arms)
    pass_ = lambda one: Side(hip=(.03, .9), torso=88, **({"foot": (.03, A), "leg2": (55, 75)} if one else {"foot2": (.03, A), "leg": (55, 75)}), **arms)
    return [near_low, pass_(True), far_low, pass_(False)], gear


move("Barbell Walking Lunge", *walking(BACK, [on_back()]), loop=True)
move("Bodyweight Walking Lunge", *walking(dict(arm=(15, 70))), loop=True)
move("Split Squat with Dumbbells", [split(.8, **hang_two), split(.5, **hang_two)], [two(hammer)])
move("Smith Single-Leg Split Squat", [split(.8, **BACK), split(.5, **BACK)], [on_back()], [post(-.1, 2.0, .035)])
rear_up = lambda hip, **k: Side(hip=(-.02, hip), torso=84, foot=(.2, A), foot2=(-.62, .5), toes2=195, **k)
bench_back = [pad((-.98, .42), (-.54, .42))]
move("Bulgarian Split Squat", [rear_up(.86, **hang_two), rear_up(.52, **hang_two)], [two(hammer)], bench_back)
move("Bodyweight Bulgarian Split Squat", [rear_up(.86, arm=(20, 80)), rear_up(.52, arm=(20, 80))], [], bench_back)
move("Suspended Split Squat", [rear_up(.86, arm=(20, 80)), rear_up(.52, arm=(20, 80))], [shape("behind", "line", .03, lambda f: [(-.64, 1.95), (-.62, .46)])], [line((-.9, 1.95), (-.35, 1.95))])
move("Elevated Back Lunge", [Side(foot=(0, A + .18), leg=(3, 6), **BACK), Side(hip=(-.3, .6), torso=80, foot=(.06, A + .18), foot2=(-.78, A + .1), toes2=-52, **BACK)], [on_back()], [box(-.16, .32, .18)])
step = lambda arms: [Side(hip=(.06, .84), torso=74, foot=(.5, .4 + A), foot2=(0, A), **arms), Side(hip=(.5, 1.32), foot=(.5, .4 + A), leg2=(6, 20), **arms)]
stool = [box(.26, .78, .4)]
move("Barbell Step Ups", step(BACK), [on_back()], stool)
move("Dumbbell Step Ups", step(hang_two), [two(hammer)], stool)
move("Step-up with Knee Raise", [Side(hip=(.06, .84), torso=74, foot=(.5, .4 + A), foot2=(0, A), arm=(-20, 80), arm2=(30, 80)), Side(hip=(.5, 1.32), foot=(.5, .4 + A), leg2=(92, 95), arm=(30, 80), arm2=(-20, 80))], [], stool)
side_low = Front(hip=(-.24, .52), leg=((.13, .5), (.36, A)), leg2=((.38, .43), (.32, A), 1, 1, (.09, -.04)), lean=94, arm=(40, 158, .75, .85))
move("Barbell Side Split Squat", [tall((40, 158, .75, .85)), Front(hip=(-.2, .55), lean=90, leg=((.3, .33), (.56, A), 1, 1, (.08, -.04)), leg2=((.2, .46), (.16, A), 1, 1, (.09, -.04)), arm=(40, 158, .75, .85))], [long_bar(.75, .4)])
move("Lunge Pass Through", [Side(hip=(.12, .5), torso=80, foot=(.5, A), foot2=(-.36, A + .1), toes2=-52, arm=(35, 5), arm2=(-20, 10)), Side(hip=(.12, .5), torso=76, foot=(.5, A), foot2=(-.36, A + .1), toes2=-52, arm=(-14, 5), arm2=(35, 5))], [kettlebell(0)])
move("Lunge Sprint", [split(.52, arm=(60, 90), arm2=(-30, 90)), Side(hip=(.1, .95), torso=84, foot=(.12, A + .1), toes=-40, leg2=(85, 100), arm=(-30, 90), arm2=(60, 90))], [on_back(.14)], [post(-.1, 2.0, .035)])
move("Kettlebell Turkish Get-Up (Lunge style)", [Side(hip=(0, .12), torso=180, arm=(90, 0), arm2=(20, 5), foot=(.38, A), leg2=(0, 0)), Side(hip=(0, .12), torso=115, arm=(150, 0), hand2=(-.42, .04), foot=(.38, A), leg2=(68, 0)), Side(hip=(0, .5), torso=88, foot=(.4, A), foot2=(-.42, .07), toes2=185, arm=(172, 0), arm2=(10, 15)), Side(foot=(.38, A), leg=(3, 6), arm=(176, 0), arm2=(10, 15))], [kettlebell(0, "arm")])

# Hips
bridge_low = dict(torso=172, foot=(.42, A))
floor_bridge = lambda **k: [Side(hip=(0, .11), torso=176, foot=(.42, A), **k), Side(hip=(.02, .4), torso=211, curl=8, head=30, foot=(.42, A), **{**k})]
move("Barbell Glute Bridge", floor_bridge(arm=(28, 10)), [on_hips(.17)])
move("Butt Lift (Bridge) | Pelvic Tilt Into Bridge | Hip Lift with Band", floor_bridge(arm=(0, 2)))
move("Single Leg Glute Bridge", [Side(hip=(0, .11), torso=176, foot=(.42, A), leg2=(35, 5), arm=(0, 2)), Side(hip=(.02, .4), torso=211, curl=8, head=30, foot=(.42, A), leg2=(4, 5), arm=(-12, 2))])
bench_side = [box(-.75, -.42, .4)]
thrust = lambda hip, torso, **k: Side(hip=hip, torso=torso, foot=(.42, A), head=16, **k)
move("Barbell Hip Thrust", [thrust((-.06, .24), 142, arm=(26, 10)), thrust((-.02, .48), 176, arm=(26, 10))], [on_hips(.17)], bench_side)
move("Single-Leg Hip Thrust", [thrust((-.06, .24), 142, arm=(-60, 40), leg2=(80, 90)), thrust((-.02, .48), 176, arm=(-60, 40), leg2=(80, 90))], [], bench_side)
move("Physioball Hip Bridge", [thrust((-.02, .3), 150, arm=(26, 10)), thrust((.0, .52), 180, arm=(26, 10))], [], [dot(-.5, .24, .24)])

lying_back = [line((-.42, .78), (.12, .78), width=.09), post(-.15, .76), line((-.86, .8), (-.86, .2), width=.04), dot(-.82, .74, .05), dot(-.82, .97, .05)]
hyper = lambda down, up_, arms: [Side(hip=(0, .93), torso=down, foot=(-.84, .86), toes=250, **arms), Side(hip=(0, .93), torso=up_, foot=(-.84, .86), toes=250, **arms)]
move("Hyperextensions (Back Extensions)", hyper(-70, 4, dict(arm=(60, 130))), [], lying_back)
move("Weighted Ball Hyperextension", [Side(hip=(0, .52), torso=-34, foot=(-.66, .09), toes=-60, arm=(80, 90)), Side(hip=(0, .52), torso=22, foot=(-.66, .09), toes=-60, arm=(80, 90))], [med_ball(.1, .03)], [dot(.02, .23, .23)])
move("Hyperextensions With No Hyperextension Bench", [Side(hip=(0, .56), torso=-38, foot=(-.8, .56), toes=250, arm=(60, 130)), Side(hip=(0, .56), torso=4, foot=(-.8, .56), toes=250, arm=(60, 130))], [], [pad((-.95, .42), (.08, .42))])
move("Reverse Hyperextension", [Side(hip=(.0, .95), torso=2, leg=(82, 12), hand=(.62, .72), toes=0), Side(hip=(.0, .95), torso=2, leg=(4, 4), hand=(.62, .72))], [], [line((.02, .8), (.55, .8), width=.09), post(.28, .78, .06), line((.62, .8), (.62, .66), width=.04)])
kneel = dict(foot=(-.43, .06), toes=186)
move("Natural Glute Ham Raise | Floor Glute-Ham Raise | Prone Manual Hamstring", [Side(leg=(0, 90), arm=(20, 100), **kneel), Side(hip=(.36, .3), torso=33, arm=(70, 60), **kneel)], [], [box(-.56, -.34, .16, "front")])
move("Glute Ham Raise", [Side(hip=(.36, .9), torso=16, foot=(-.43, .76), toes=186, arm=(30, 120)), Side(hip=(.06, 1.14), torso=88, foot=(-.43, .76), toes=186, arm=(30, 120))], [], [dot(.02, .62, .13), line((-.62, .6), (-.62, 1.0), width=.06), line((-.62, .62), (.02, .62), width=.05), post(-.3, .6)])
ankle_band = shape("front", "line", .03, lambda f: [(-.55, .1), f.legs[0]["joints"][2]])
hold_ = dict(hand=(.5, 1.08))
post_front = [post(.56, 1.3)]
move("Hip Extension with Bands", [Side(torso=84, foot2=(0, A), leg2=None, hip=(0, .925), leg=(8, 4), toes2=0, **hold_), Side(torso=78, foot2=(0, A), hip=(0, .925), leg=(-36, 4), toes2=0, **hold_)], [shape("front", "line", .03, lambda f: [(.55, .1), f.legs[0]["joints"][2]])], post_front)
move("One-Legged Cable Kickback", [Side(torso=70, foot2=(0, A), hip=(0, .925), leg=(20, 10), hand=(.5, 1.0)), Side(torso=62, foot2=(0, A), hip=(0, .925), leg=(-28, 5), hand=(.5, 1.0))], [rope(.75, .12, foot=True, grip=False)])
move("Hip Flexion with Band", [Side(hip=(0, .925), foot2=(0, A), leg=(-14, 10), arm=(-30, 60)), Side(hip=(0, .925), foot2=(0, A), leg=(72, 60), arm=(-30, 60))], [shape("front", "line", .03, lambda f: [(-.6, .12), f.legs[0]["joints"][2]])], [post(-.62, .5)])
four = lambda **k: Side(hip=(-.24, .49), torso=6, hand=(.24, .04), foot2=(-.67, .06), toes2=186, **k)
move("Glute Kickback", [four(leg=(84, 90)), four(leg=(-4, 80))])
move("Leg Lift", [Side(hip=(0, .925), torso=80, foot2=(0, A), leg=(8, 4), **hold_), Side(hip=(0, .925), torso=72, foot2=(0, A), leg=(-40, 4), **hold_)], [], post_front)
stand1 = lambda leg, **k: Front(hip=(0, .925), leg=leg, leg2=(1, 1), arm=(35, -40, .9, .9), arm2=(8, 6), **k)
move("Cable Hip Adduction", [stand1((32, 32)), stand1((-14, -12))], [shape("front", "line", .018, lambda f: [(1.0, .12), f.legs[0][2]])], [column(1.0, .12)])
move("Band Hip Adductions", [stand1((32, 32)), stand1((-14, -12))], [shape("front", "line", .03, lambda f: [(.95, .12), f.legs[0][2]])], [post(.95, .5)])
move("Monster Walk", [Front(hip=(0, .86), leg=((.13, .47), (.1, A)), arm=(28, -30, .8, .8)), Front(hip=(0, .82), leg=((.27, .46), (.36, A)), arm=(28, -30, .8, .8))], [shape("front", "line", .035, lambda f: [f.legs[0][2], f.legs[1][2]])])
sit_front = lambda w: Front(hip=(0, .52), leg=((w, .5), (w, .12)), arm=(16, -4, .9, .75), size=.98)
machine_seat = [line((-.2, .4), (.2, .4), width=.09), line((-.19, .5), (-.19, 1.15), width=.05), line((.19, .5), (.19, 1.15), width=.05), post(0, .38, .08)]
knees = lambda off: many(*[shape("front", "line", .07, lambda f, n=n, s=s: [plus(f.legs[n][1], (s * off, .07)), plus(f.legs[n][1], (s * off, -.12))], layer=PROP) for n, s in ((0, 1), (1, -1))])
move("Thigh Abductor", [sit_front(.11), sit_front(.36)], [knees(.1)], machine_seat)
move("Thigh Adductor", [sit_front(.36), sit_front(.11)], [knees(-.09)], machine_seat)

# Front and back of the thigh, and lower legs
chair = [line((-.22, .5), (.2, .5), width=.09), line((-.2, .56), (-.3, 1.1), width=.08), post(-.02, .48, .07)]
sitting = lambda **k: Side(hip=(-.06, .62), torso=98, hand=(.02, .56), **k)
shin_pad = many(lever((.36, .58), shin(.85, .1)), roller(shin(.85, .1)))
move("Leg Extensions", [sitting(leg=(82, 94)), sitting(leg=(82, 6))], [shin_pad], chair)
move("Single-Leg Leg Extension", [sitting(leg=(82, 94), leg2=(82, 90)), sitting(leg=(82, 6), leg2=(82, 90))], [shin_pad], chair)
calf_pad = many(lever((.36, .58), shin(.85, -.1)), roller(shin(.85, -.1)))
move("Seated Leg Curl", [sitting(leg=(82, 8)), sitting(leg=(82, 105))], [calf_pad], [*chair, line((.12, .8), (.3, .8), width=.08)])
move("Seated Band Hamstring Curl", [sitting(leg=(82, 20)), sitting(leg=(82, 105))], [shape("front", "line", .03, lambda f: [(1.25, .3), f.legs[0]["joints"][2]])], [*chair, post(1.27, .6)])
prone = lambda leg: Side(hip=(0, .56), torso=2, leg=leg, hand=(.6, .42), head=-8)
bench_flat = [pad((-.36, .43), (.62, .43))]
move("Lying Leg Curls", [prone((0, 4, 40)), prone((0, 112, 40))], [many(lever((-.42, .52), shin(.85, -.1)), roller(shin(.85, -.1)))], bench_flat)
move("Standing Leg Curl", [Side(hip=(0, .925), torso=80, foot2=(0, A), leg=(2, 4), hand=(.42, 1.05)), Side(hip=(0, .925), torso=80, foot2=(0, A), leg=(2, 105), hand=(.42, 1.05))], [roller(shin(.85, -.1))], [post(.46, 1.3), line((.14, .62), (.46, .62), width=.06)])
move("Ball Leg Curl", [Side(hip=(0, .33), torso=200, head=20, foot=(.8, .5), toes=88, arm=(0, 2)), Side(hip=(0, .42), torso=208, head=26, foot=(.4, .52), toes=60, arm=(-8, 2))], [shape("behind", "dot", .22, lambda f: [plus(f.legs[0]["joints"][2], (.0, -.29))], layer=PROP)])
move("Platform Hamstring Slides", [Side(hip=(0, .16), torso=186, head=6, foot=(.82, .1), toes=80, arm=(0, 2)), Side(hip=(0, .36), torso=206, head=24, foot=(.38, .1), toes=20, arm=(-8, 2))], [shape("front", "line", .05, lambda f: [plus(f.legs[0]["joints"][2], (-.08, -.07)), plus(f.legs[0]["joints"][2], (.16, -.07))], layer=PROP)])

HEEL = dict(foot=(.06, .177 + .13), toes=-40)
FLAT = dict(foot=(0, A + .13), toes=16)
edge = [box(.06, .34, .13)]


def calf(arms, gear=(), props=(), block=True):
    if block:
        return [Side(hip=(0, 1.02), torso=90, foot=(0, .155), toes=10, **arms), Side(hip=(.04, 1.155), torso=90, foot=(.045, .305), toes=-40, **arms)], gear, [box(.07, .36, .13), *props]
    return [Side(hip=(0, .925), torso=90, foot=(0, A), **arms), Side(hip=(.04, 1.025), torso=90, foot=(.059, .177), toes=-40, **arms)], gear, props


move("Bodyweight Calf Raise", *calf(dict(hand=(.42, 1.28)), (), [post(.46, 1.45)]))
move("Standing Barbell Calf Raise | Rocking Standing Calf Raise", *calf(BACK, [on_back()], block=False))
move("Smith Machine Calf Raise", *calf(BACK, [on_back()], [post(-.06, 2.1, .035)]))
move("Standing Dumbbell Calf Raise", *calf(hang_two, [two(hammer)]))
move("Calf Raise On A Dumbbell", *calf(dict(hand=(.42, 1.28)), (), [post(.46, 1.45)]))
move("Calf Raises - With Bands", *calf(RACK, [between_places(lambda f: f.at(.1, .0), lambda f: (.1, .03))], block=False))
shoulder_pad = shape("front", "line", .09, lambda f: [f.at(-.14, .1), f.at(.13, .1)], layer=PROP)
move("Standing Calf Raises", *calf(dict(grip=(.2, .04)), [shoulder_pad], [post(-.3, 1.75)]))
move("Smith Machine Reverse Calf Raises", [Side(hip=(0, .925), foot=(0, A), **BACK), Side(hip=(-.03, .945), foot=(-.02, A + .02), toes=28, **BACK)], [on_back()], [post(-.06, 2.0, .035)])
move("Donkey Calf Raises", [Side(hip=(0, 1.02), torso=4, foot=(0, .155), toes=10, hand=(.66, .72)), Side(hip=(.04, 1.155), torso=-2, foot=(.045, .305), toes=-40, hand=(.66, .72))], [], [box(.07, .36, .13), line((.5, .68), (.84, .68), width=.06), post(.66, .66)])


def seated_calf(gear, arms=None, **k):
    arms = arms or dict(arm=(38, 28))
    return [Side(hip=(0, .56), torso=88, foot=(.42, .135), toes=12, **arms, **k), Side(hip=(0, .56), torso=88, foot=(.46, .29), toes=-38, **arms, **k)], gear, [pad((-.24, .45), (.16, .45)), box(.5, .76, .1)]


on_knee = lambda f: plus(f.legs[0]["joints"][1], (-.02, .11))
move("Barbell Seated Calf Raise", *seated_calf([plates(on_knee, .16)], dict(arm=(38, 28))))
move("Seated Calf Raise", *seated_calf([many(shape("front", "line", .09, lambda f: [plus(on_knee(f), (-.1, 0)), plus(on_knee(f), (.08, 0))], layer=PROP), lever((.85, .62), on_knee))]))
move("Dumbbell Seated One-Leg Calf Raise", *seated_calf([bar_with_heads(lambda f: (plus(on_knee(f), (-.1, 0)), plus(on_knee(f), (.1, 0))), "front")]))
move("Balance Board", [Side(hip=(0, 1.03), foot=(0, .2), toes=10, arm=(60, 10), arm2=(-40, 10)), Side(hip=(0, 1.03), foot=(0, .2), toes=-10, arm=(-40, 10), arm2=(60, 10))], [shape("behind", "line", .045, lambda f: [plus((.03, .13), way(f.legs[0]["toes"], -.3)), plus((.03, .13), way(f.legs[0]["toes"], .3))], layer=PROP)], [dot(.03, .05, .05)])
move("Wall Sit", [Side(hip=(-.3, .52), torso=90, foot=(.1, A), arm=(10, 10))], [], [wall(-.46)])

tempo("Freehand Jump Squat | Weighted Jump Squat | Kneeling Jump Squat", .5, rest=.12)
tempo("Barbell Walking Lunge | Bodyweight Walking Lunge", .7)
tempo("Lunge Sprint", .5, rest=.1)
tempo("One-Arm Kettlebell Swings", .6, rest=.1)
