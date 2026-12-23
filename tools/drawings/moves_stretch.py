"""Stretching, loosening up and rolling over foam. Help from somebody else is left out: only the stretch is drawn."""
import math

from figure import ANKLE as A, Front, Side, mix, plus, way
from gear import *
from moves_core import swung
from register import ALL, move, tempo
from stances import *

def strap(n=0, foot=0):
    return shape("front", "line", .03, lambda f: [hand(n)(f), f.legs[foot]["joints"][3]])


long_sit = lambda torso, hip=(0, .11), **k: Side(**{"hip": hip, "torso": torso, "foot": (.84, .08), "toes": 82, **k})
back_ = dict(hip=(0, .11), torso=180)

# Two that push a bar which turns around its end
before = set(ALL)
jam = many(shape("front", "line", .04, lambda f: [(1.35, .05), plus(hand()(f), (-.1, .06))]), shape("front", "ring", .15, lambda f: [plus(hand()(f), (.06, -.04))]))
jammer = lambda **k: Side(hip=(-.06, .84), torso=78, foot=(.2, A), foot2=(-.34, A + .06), toes2=-35, **k)
move("Landmine Linear Jammer", [jammer(arm=(4, 124)), jammer(arm=(128, 4))], [jam])
move("Single-Arm Linear Jammer", [jammer(arm=(4, 124), arm2=(-10, 40)), jammer(arm=(128, 4), arm2=(-10, 40))], [jam])
prone_bench = lambda a, b: Side(hip=(0, .56), torso=0, leg=(a, 4, 40), leg2=(b, 4, 40), hand=(.62, .42), head=-6)
move("Flutter Kicks", [prone_bench(-10, 16), prone_bench(16, -10)], [], [pad((.06, .42), (.74, .42))])

# Legs up and hamstrings
move("90/90 Hamstring", [Side(**back_, leg=(90, 88), leg2=(2, 4, 0), arm=(48, 30)), Side(**back_, leg=(90, 8, 0), leg2=(2, 4, 0), arm=(48, 30))])
raised = lambda a, k=4, **m: Side(**back_, leg=(a, k, 0), leg2=(2, 4, 0), **m)
move("Hamstring Stretch", [raised(70, arm=(60, 24)), raised(92, arm=(66, 14))], [strap()])
move("Lying Hamstring", [raised(66), raised(92)])
move("Leg-Up Hamstring Stretch", [raised(64, 10, arm=(72, 6)), raised(100, 8, arm=(88, 10))])
move("IT Band and Glute Stretch", [raised(80, arm=(60, 24)), Side(**back_, leg=(68, 2, 0), leg2=(2, 4, 0), arm=(54, 14))], [strap()])
move("One Knee To Chest", [raised(60, 90, arm=(40, 40)), raised(122, 126, arm=(44, 50))])
move("Hug Knees To Chest", [Side(**back_, leg=(70, 96), arm=(40, 40)), Side(hip=(0, .12), torso=178, curl=16, leg=(124, 128), arm=(46, 48))])
move("Ankle On The Knee", [Side(**back_, foot=(.42, A), leg2=(72, 120), arm=(30, 20)), Side(**back_, leg=(108, 100), leg2=(100, 130), arm=(46, 40))])
move("Lying Glute", [raised(80, 96), raised(116, 90)])
move("Lower Back Curl", [Side(hip=(0, .11), torso=1, arm=(4, 4), leg=(0, 0, 60)), Side(hip=(0, .11), torso=12, curl=-26, arm=(-6, 4), leg=(0, 0, 60))])
move("Superman", [Side(hip=(0, .11), torso=1, arm=(178, 2), leg=(0, 0, 60)), Side(hip=(0, .11), torso=10, curl=-14, arm=(180, 2), leg=(-8, 2, 60))])
move("Seated Floor Hamstring Stretch", [long_sit(92, hand=(.42, .2)), long_sit(56, curl=18, hand=(.78, .2))])
move("Seated Hamstring and Calf Stretch", [long_sit(94, hand=(.42, .3)), long_sit(66, curl=16, hand=(.62, .36), toes=100)], [strap()])
move("Seated Calf Stretch", [long_sit(80, hand=(.5, .36), toes=70), long_sit(70, curl=12, hand=(.6, .34), toes=108)], [strap()])
move("Peroneals Stretch | Posterior Tibialis Stretch", [long_sit(92, foot=(.84, .14), foot2=(.44, A), toes2=0, hand=(.44, .38), toes=74), long_sit(92, foot=(.84, .14), foot2=(.44, A), toes2=0, hand=(.4, .42), toes=108)], [strap()])
move("Upper Back-Leg Grab", [long_sit(84, hand=(.4, .1)), long_sit(44, curl=30, hand=(.42, .06))])
move("Seated Hamstring", [long_sit(92, arm=(30, 10)), long_sit(66, curl=14, arm=(70, 6))])
straddle = lambda size, a: Front(hip=(0, .12), size=size, leg=((.4, .13), (.78, .11)), arm=a)
move("The Straddle", [straddle(1, (16, 6)), straddle(.45, (30, -10, .8, .9))])
move("Toe Touchers", [Side(**back_, leg=(90, 6, 0), arm=(90, 2)), Side(hip=(0, .11), torso=172, curl=36, leg=(92, 6, 0), arm=(98, 2))])
move("Standing Toe Touches", [up(arm=(168, 4)), Side(hip=(-.18, .88), torso=-38, curl=8, foot=(0, A), hand=(.26, .2))])
move("Standing Hamstring and Calf Stretch", [Side(hip=(-.06, .84), torso=74, foot=(.28, A), toes=0, foot2=(-.08, A), arm=(40, 4)), Side(hip=(-.12, .78), torso=36, foot=(.28, A + .02), toes=34, foot2=(-.08, A), hand=(.42, .6))], [strap()])
move("Front Leg Raises", [Side(hip=(0, .925), foot2=(0, A), leg=(-16, 6), hand2=(-.4, 1.05), arm=(20, 20)), Side(hip=(0, .925), foot2=(0, A), leg=(82, 4, 0), hand2=(-.4, 1.05), arm=(20, 20))], [], [post(-.42, 1.2)])
walk_out = [up(), Side(hip=(-.18, .88), torso=-42, curl=6, foot=(0, A), hand=(.34, .1)), Side(hip=(.48, .76), torso=-32, foot=(0, .13), toes=-30, hand=(1.04, .045)), plank(18.2, (1.28, .045))]
move("Inchworm", walk_out)
lunge_low = lambda **k: Side(**{"hip": (-.02, .42), "torso": 30, "foot": (.4, A), "foot2": (-.72, .15), "toes2": -60, **k})
move("Runner's Stretch", [lunge_low(hand=(.42, .05)), Side(hip=(-.06, .72), torso=-2, curl=14, foot=(.32, A), foot2=(-.62, .14), toes2=-55, hand=(.42, .05))])
move("World's Greatest Stretch", [Side(hip=(0, .5), torso=86, foot=(.42, A), foot2=(-.42, A + .1), toes2=-50, arm=(10, 60)), lunge_low(torso=26, hand=(.46, .05)), lunge_low(torso=26, hand=(.46, .05), arm2=(-150, 0)), Side(hip=(-.12, .72), torso=-4, foot=(.36, A + .03), toes=30, foot2=(-.62, .14), toes2=-55, hand=(.42, .12))])
seat_front = [line((-.22, .42), (.22, .42), width=.09), post(0, .4, .06)]
chair_ = many(line((-.17, .5), (-.2, 1.0), width=.07), stool)
move("Chair Leg Extended Stretch", [sit(hand=(-.02, .47), foot2=(.42, A), foot=None, leg=(88, 88)), sit(torso=94, hand=(-.02, .47), foot2=(.42, A), foot=None, leg=(92, 4, -8))], [], [chair_])

# Groin and hips
butterfly = lambda size, a, k=.16: Front(hip=(0, .12), size=size, leg=((.36, k), (.05, .08)), arm=a)
move("Adductor/Groin", [butterfly(1, (24, -34), .3), butterfly(.94, (24, -34), .12)])
move("Groin and Back Stretch", [butterfly(1, (108, 236, .9, .8)), butterfly(.5, (60, 200, .7, .5))])
move("Lying Bent Leg Groin", [Side(**back_, leg=(58, 116), arm=(6, 4)), Side(**back_, leg=(30, 62, 40), arm=(6, 4))])
move("Intermediate Groin Stretch", [Front(hip=(0, 0), leg=(8, 6), leg2=(4, 3), arm=(20, 10)), Front(hip=(0, 0), leg=(64, 62), leg2=(4, 3), arm=(36, 30))], [shape("front", "line", .03, lambda f: [f.arms[0][2], f.legs[0][2]])], floor=False)
move("Lying Crossover | Knee Across The Body", [Front(hip=(0, 0), leg=(6, 4), leg2=(4, 3), arm=(86, 88), arm2=(86, 88)), Front(hip=(0, 0), leg=((-.3, -.16), (-.36, -.5)), leg2=(4, 3), arm=(86, 88), arm2=((.36, .2), (.32, -.1)))], floor=False)
move("Windmills", [Front(hip=(0, 0), leg=(5, 3), arm=(88, 90)), Front(hip=(0, 0), leg=(-72, -74), leg2=(5, 3), arm=(88, 90)), Front(hip=(0, 0), leg=(5, 3), arm=(88, 90)), Front(hip=(0, 0), leg=(5, 3), leg2=(-72, -74), arm=(88, 90))], loop=True, floor=False)
move("Iron Crosses (stretch)", [Front(hip=(0, 0), leg=(5, 3), arm=(88, 90)), Front(hip=(0, 0), leg=((-.32, -.14), (-.62, .12)), leg2=(5, 3), arm=(88, 90)), Front(hip=(0, 0), leg=(5, 3), arm=(88, 90)), Front(hip=(0, 0), leg=(5, 3), leg2=((-.32, -.14), (-.62, .12)), arm=(88, 90))], loop=True, floor=False)
move("Groiners", [plank(18.2, (1.28, .045)), Side(hip=(.8, .5), torso=10, foot=(1.12, A), hand=(1.28, .045))])
all4 = dict(hip=(-.02, .49), torso=6, hand=(.46, .045), foot2=(-.45, .06), toes2=186)
move("Rear Leg Raises", [Side(**all4, foot=(-.45, .06), toes=186), Side(**all4, leg=(-8, 4, 30))])
move("Hip Circles (prone)", [Side(**all4, leg=(70, 84)), Side(**all4, leg=(112, 118)), Side(**all4, leg=(50, 84)), Side(**all4, leg=(18, 80))], loop=True)
circle = lambda x, y: Front(hip=(0, .925), leg=((.085 + x, .52 + y), (.09 + x * 1.1, .16 + y)), leg2=(2, 1), arm=(34, -40, .9, .9))
move("Standing Hip Circles", [circle(.05, .12), circle(.3, .2), circle(.36, .06), circle(.1, .0)], loop=True)


def lying_side(leg, low_leg=(-4, -4), arm=(6, 10)):
    """On the side, head to the left, seen from the front."""
    return Front(hip=(0, .17), turn=90, arm=arm, arm2=(168, 174), leg=leg, leg2=low_leg)


move("Side Leg Raises", [lying_side((0, 0)), lying_side((48, 48))])
move("Side Lying Groin Stretch", [lying_side((40, -40)), lying_side((96, 150), arm=(24, 40))])
move("Adductor", [Side(hip=(-.1, .27), torso=2, arm=(82, 84), leg=(4, 4, 60), leg2=(24, 40)), Side(hip=(.06, .27), torso=2, arm=(98, 84), leg=(4, 4, 60), leg2=(24, 40))], [ring(-.36, .1, .085, "front", GEAR), dot(-.36, .1, .03, "front", GEAR)])
move("Seated Glute", [Side(hip=(0, .11), torso=112, foot=(.4, A), leg2=(140, 60), hand=(-.38, .05)), Side(hip=(0, .11), torso=94, foot=(.36, A), leg2=(146, 60), hand=(-.3, .08))])
move("Standing Pelvic Tilt", [Side(hip=(-.06, .88), torso=82, curl=-10, foot=(0, A), hand=(.02, .92)), Side(hip=(.05, .88), torso=98, curl=8, foot=(0, A), hand=(.09, .92))])
move("Stomach Vacuum", [Side(hip=(0, .925), foot=(0, A), hand=(.02, .95)), Side(hip=(0, .925), torso=92, curl=8, foot=(0, A), hand=(.02, .95))])
move("Scissor Kick", [Side(**back_, leg=(12, 4, 40), leg2=(42, 4, 40), arm=(4, 2)), Side(**back_, leg=(42, 4, 40), leg2=(12, 4, 40), arm=(4, 2))])

# Front of the thigh and hip
move("Quad Stretch", [Side(hip=(0, .925), foot2=(0, A), leg=(4, 60, 20), arm2=(20, 20)), Side(hip=(0, .925), foot2=(0, A), leg=(-8, 140, 20), hand=(-.18, .88), arm2=(50, 10))])
move("Standing Elevated Quad Stretch", [Side(hip=(-.02, .88), torso=86, foot2=(.06, A), foot=(-.42, .56), toes=195, hand=(.05, .93)), Side(hip=(-.0, .72), torso=90, foot2=(.12, A), foot=(-.42, .56), toes=195, hand=(.07, .78))], [], [pad((-.82, .48), (-.36, .48))])
kneeling = lambda x, h, **k: Side(**{"hip": (x, h), "torso": 90, "foot": (.42, A), "foot2": (-.42, .06), "toes2": 186, **k})
move("Kneeling Hip Flexor", [kneeling(0, .5, hand=(.1, .56)), kneeling(.16, .42, torso=96, hand=(.24, .5))])
move("Standing Hip Flexors", [Side(hip=(0, .87), foot=(.18, A), foot2=(-.24, A + .05), toes2=-30, hand=(.04, .92)), Side(hip=(.05, .78), torso=96, foot=(.18, A), foot2=(-.3, A + .1), toes2=-45, hand=(.08, .83))])
move("All Fours Quad Stretch", [Side(**all4, foot=(-.45, .06), toes=186), Side(hip=(-.02, .49), torso=10, hand=(.46, .045), foot2=(-.45, .06), toes2=186, leg=(-14, 116, 20))])
prone_ = lambda leg, **k: Side(hip=(0, .11), torso=2, leg=leg, leg2=(0, 0, 60), **k)
move("Lying Prone Quadriceps", [prone_((0, 60, 20)), prone_((-6, 132, 20))])
move("Intermediate Hip Flexor and Quad Stretch", [prone_((0, 80, 20), arm=(-20, 10)), Side(hip=(0, .12), torso=4, leg=(-16, 112, 20), leg2=(0, 0, 60), arm=(-40, 10))], [strap()])
move("One Half Locust", [prone_((0, 80, 20), arm=(-20, 10)), Side(hip=(0, .12), torso=8, curl=-20, leg=(-14, 104, 30), leg2=(0, 0, 60), arm=(-36, 4))])
move("On Your Side Quad Stretch", [lying_side((0, 0)), lying_side((-6, 148), arm=(16, 30))])
move("On-Your-Back Quad Stretch", [Side(hip=(0, .56), torso=180, foot2=(.44, A), leg=(-20, 60, 20), arm=(-20, 10)), Side(hip=(0, .56), torso=180, foot2=(.44, A), leg=(-40, 118, 20), arm=(-24, 2))], [], [pad((-.68, .42), (.06, .42))])
move("Looking At Ceiling", [Side(hip=(-.3, .2), torso=100, foot=(-.42, .06), toes=186, hand=(-.42, .2)), Side(hip=(.04, .47), torso=128, curl=-24, head=-14, foot=(-.42, .06), toes=186, hand=(-.4, .19))])

# Lower legs
against = [wall(.72)]
move("Calf Stretch Hands Against Wall", [Side(hip=(-.02, .86), torso=80, foot2=(.2, A), foot=(-.4, A), hand=(.66, 1.32)), Side(hip=(.06, .82), torso=74, foot2=(.24, A), foot=(-.4, A), hand=(.66, 1.34))], [], against)
move("Calf Stretch Elbows Against Wall", [Side(hip=(.02, .84), torso=80, foot2=(.24, A), foot=(-.36, A), arm=(104, 50)), Side(hip=(.12, .8), torso=70, foot2=(.28, A), foot=(-.36, A), arm=(98, 62))], [], against)
step = [box(.02, .44, .16)]
move("Standing Gastrocnemius Calf Stretch", [Side(hip=(-.12, .92), torso=84, foot=(.1, .16 + A), toes=0, foot2=(-.3, A), arm=(10, 10)), Side(hip=(-.08, .92), torso=72, foot=(.0, .13), toes=40, foot2=(-.3, A), arm=(16, 10))], [], step)
move("Standing Soleus And Achilles Stretch", [Side(hip=(0, .86), torso=88, foot2=(.22, A), foot=(-.2, A), hand=(.02, .92)), Side(hip=(.02, .7), torso=88, foot2=(.22, A), foot=(-.2, A), hand=(.04, .76))])


def ankle_turns(d, now):
    if now == "front":
        n = len(d.frames)
        d.add(GEAR, "line", .025, "", lambda f, i: [plus(f.legs[0]["joints"][2], (.17 + .09 * math.cos(math.radians(a - i / n * 360)), .09 * math.sin(math.radians(a - i / n * 360)) - .02)) for a in range(0, 271, 30)])


roll = lambda t: Side(hip=(0, .925), foot2=(0, A), leg=(34, 40, t), hand=(.34, 1.1))
move("Ankle Circles", [roll(-14), roll(14), roll(40), roll(14)], [ankle_turns], [post(.4, 1.3)], loop=True)
knees_at = lambda x, y: Front(hip=(x * .5, .74), size=.7, leg=((.09 + x, .45 + y), (.08 - x * .5, A)), leg2=((.09 - x, .45 + y), (.08 + x * .5, A)), arm=((.22 + x * .4, .8), (.09 + x * .5, .54 + y)), arm2=((.22 - x * .4, .8), (.09 - x * .5, .54 + y)))
move("Knee Circles", [knees_at(0, .02), knees_at(.12, 0), knees_at(0, -.03), knees_at(-.12, 0)], loop=True)

# Back
c4 = dict(foot=(-.45, .06), toes=186, hand=(.46, .045))
move("Cat Stretch", [Side(hip=(-.02, .49), torso=2, curl=-10, head=-10, **c4), Side(hip=(-.02, .5), torso=26, curl=44, head=20, **c4)])
move("Child's Pose", [Side(hip=(-.02, .49), torso=6, **c4), Side(hip=(-.34, .24), torso=-4, curl=2, foot=(-.45, .06), toes=186, arm=(172, 4))])
move("Pyramid", [Side(hip=(-.02, .72), torso=-28, foot=(-.44, .12), toes=-30, hand=(.62, .05)), Side(hip=(-.02, .8), torso=-52, curl=14, foot=(-.44, .12), toes=-30, hand=(.5, .05))], [], [dot(.06, .34, .32)])
move("Hug A Ball", [Side(hip=(-.24, .4), torso=66, curl=10, foot=(.12, A), hand=(.36, .62)), Side(hip=(-.24, .26), torso=58, curl=26, foot=(.12, A), hand=(.38, .5))], [], [dot(.18, .3, .28)])
move("Seated Spinal Twist", [Side(hip=(0, .11), torso=96, foot2=(.84, .08), toes2=80, foot=(.3, A), arm=(40, 60), hand2=(-.2, .06)), Side(hip=(0, .11), torso=100, foot2=(.84, .08), toes2=80, foot=(.3, A), arm=(64, 100), hand2=(-.3, .06))])
sit_turn = lambda s: Front(hip=(0, .53), leg=((.17, .5), (.18, A)), lean=90 - s * 12, arm=(104 - s * 12, 232 - s * 12, .9 - abs(s) * .1, .8), arm2=(104 + s * 12, 232 + s * 12, .9 - abs(s) * .1, .8))
move("Spinal Stretch", [sit_turn(0), sit_turn(1.6), sit_turn(0), sit_turn(-1.6)], [], seat_front, loop=True)
hips = lambda s: Front(hip=(0, .925), lean=90 - s * 3, arm=(38, -44, .9 - s * .35, .9), arm2=(38, -44, .9 + s * .08, .9))
move("Middle Back Stretch", [hips(-1), hips(1)])
bend_side = lambda s, y=.925, **k: Front(hip=(0, y), lean=90 - s, tilt=s * .3, **k)
move("Standing Lateral Stretch", [bend_side(0, arm=(30, -34, .9, .9), arm2=(170, 176)), bend_side(26, arm=(30, -34, .9, .9), arm2=(196, 214))])
move("Chair Lower Back Stretch", [bend_side(0, .53, leg=((.17, .5), (.18, A)), arm=(16, 4), arm2=(170, 176)), bend_side(26, .53, leg=((.17, .5), (.18, A)), arm=((.4, .7), (.24, .47)), arm2=(196, 218))], [], seat_front)
move("Overhead Stretch", [front(arm=(150, 190)), front(arm=(170, 186), shrug=.04)])
move("Seated Overhead Stretch", [front_sit(arm=(150, 190)), front_sit(arm=(170, 186), shrug=.04)], [], seat_front)
move("Upward Stretch", [up(arm=(160, 6)), up(torso=92, arm=(186, 4), shrug=.03)])
move("Reverse Lunge with Torso Rotation", [up(arm=(60, 50)), Side(hip=(-.3, .5), torso=82, foot=(.06, A), foot2=(-.78, A + .1), toes2=-52, arm=(84, 10), arm2=(-60, 10))])
hold_ball = shape("front", "dot", .2, lambda f: [mix(f.arms[0][2], f.arms[1][2], .5)])
sq = dict(hip=(0, .9), leg=((.19, .48), (.2, A)))
move("Torso Rotation", [swung(1, 1.24, .5, **sq), Front(arm=((.26, 1.2), (.16, 1.2)), **sq), swung(-1, 1.24, .5, **sq)], [hold_ball])
hung = lambda h, **k: Front(hip=(0, h), arm=holds(h, (.1, HIGH)), arm2=(8, 4), leg=(4, -8, 1, .75), **k)
move("One Handed Hang", [hung(1.09), hung(1.075, tilt=6)], [], [high_bar()])
move("Dynamic Back Stretch", [up(arm=(-10, 4)), up(arm=(172, 4))])
move("One Arm Against Wall", [Side(hip=(0, .9), torso=84, foot=(0, A), arm=(140, 40), arm2=(6, 10)), Side(hip=(.02, .88), torso=66, foot=(-.06, A), arm=(158, 30), arm2=(10, 10))], [], [wall(.62)])
move("Side-Lying Floor Stretch", [Front(hip=(0, .17), turn=90, arm=(120, 150), arm2=(168, 174), leg=(0, 0), leg2=(-30, 40)), Front(hip=(0, .17), turn=90, arm=(172, 180), arm2=(168, 174), leg=(-4, -4), leg2=(-30, 40))])

# Chest, shoulders and arms
move("Dynamic Chest Stretch", [Front(hip=(0, .925), arm=((.12, 1.32), (.03, 1.3))), front(arm=(94, 98))])
move("Elbows Back", [Side(leg=(3, 6), hand=(-.06, 1.02), flare=.9), Side(leg=(3, 6), torso=94, hand=(-.12, 1.02))])
move("Behind Head Chest Stretch", [Front(hip=(0, .12), leg=((.3, .13), (.06, .08)), arm=(112, 232, .55, .8)), Front(hip=(0, .12), leg=((.3, .13), (.06, .08)), arm=(108, 236, .95, .8))])
stick = shape("front", "dot", .04, lambda f: [hand()(f)])
wide_stick = long_bar(.6, 0)
move("Chest And Front Of Shoulder Stretch", [front(arm=(26, 24)), front(arm=(96, 100)), front(arm=(152, 154))], [wide_stick])
move("Round The World Shoulder Stretch", [up(arm=(-14, 4)), up(arm=(-74, 4))], [stick])
move("Standing Biceps Stretch", [up(arm=(-14, 4)), up(torso=86, arm=(-62, 4))])
move("Seated Biceps", [Side(hip=(0, .11), torso=94, foot=(.42, A), arm=(-34, 4)), Side(hip=(0, .11), torso=90, foot=(.42, A), arm=(-74, 4))])
move("Seated Front Deltoid", [Front(hip=(0, .12), leg=((.2, .4), (.16, .08)), arm=(84, 88)), Front(hip=(0, .12), leg=((.2, .4), (.16, .08)), arm=(90, 94, .8, .8))])
move("Chest Stretch on Stability Ball", [Side(hip=(-.02, .49), torso=10, foot=(-.45, .06), toes=186, arm=(150, 40), hand2=(.46, .045)), Side(hip=(-.06, .47), torso=-12, foot=(-.45, .06), toes=186, arm=(176, 30), hand2=(.46, .045))], [], [dot(.72, .26, .26)])
move("Chair Upper Body Stretch", [sit(torso=92, hand=(-.2, .92)), sit(torso=74, hip=(.06, .53), hand=(-.2, .92))], [], [chair_])
move("Shoulder Stretch", [Front(hip=(0, .925), arm=((.2, 1.28), (-.02, 1.34)), arm2=((.3, 1.2), (.1, 1.3))), Front(hip=(0, .925), arm=((.06, 1.33), (-.22, 1.35)), arm2=((.3, 1.18), (-.06, 1.3)))])
move("Tricep Side Stretch", [Front(hip=(0, .925), arm=((.2, 1.28), (-.02, 1.4)), arm2=((.32, 1.14), (.16, 1.3))), Front(hip=(0, .925), arm=((.05, 1.36), (-.22, 1.44)), arm2=((.3, 1.2), (-.05, 1.34)))])
move("Side Wrist Pull", [Front(hip=(0, .925), arm=((.2, 1.12), (-.04, .98)), arm2=((.24, 1.12), (.04, .97))), Front(hip=(0, .925), arm=((-.02, 1.24), (-.28, 1.18)), arm2=((.36, 1.24), (.28, 1.16)))])
behind_head = lambda x, y, **k: Front(arm=((x, y), (.04, 1.42)), arm2=((.3, 1.6), (x * -1 + .02, y + .02)), **{"hip": (0, .925), **k})
move("Overhead Triceps | Triceps Stretch", [behind_head(.26, 1.66), behind_head(.14, 1.69)])
move("Overhead Lat", [Front(hip=(0, .12), leg=((.3, .13), (.06, .08)), arm=((.24, .85), (.05, .62)), arm2=(14, 6)), Front(hip=(0, .12), leg=((.3, .13), (.06, .08)), arm=((.13, .88), (.02, .62)), arm2=(14, 6))])
move("Upper Back Stretch", [up(arm=(80, 6)), Side(leg=(3, 6), torso=94, curl=22, arm=(104, 4), shrug=.02)])
move("Arm Circles", [up(arm=(6, 4)), up(arm=(96, 4)), up(arm=(180, 4)), up(arm=(-80, 4))], loop=True)
el = lambda x, y: Front(hip=(0, .925), arm=((.165 + x, 1.39 + y), (.2, 1.44)))
move("Elbow Circles", [el(.27, -.06), el(.2, .2), el(.29, .06), el(.18, -.2)], loop=True)
sh = lambda x, s: Side(leg=(3, 6), curl=x, shrug=s, arm=(4, 6))
move("Shoulder Circles", [sh(0, 0), sh(9, .025), sh(0, .055), sh(-9, .02)], loop=True)
move("Shoulder Raise", [front(arm=(5, 3), shrug=-.02), front(arm=(5, 3), shrug=.06)])
move("Kneeling Forearm Stretch", [Side(hip=(-.02, .49), torso=6, **c4), Side(hip=(-.2, .42), torso=12, foot=(-.45, .06), toes=186, hand=(.44, .045))])


def turned_hand(d, now):
    """A hand that goes round at the end of the lower arm."""
    if now != "front":
        return
    n = len(d.frames)
    tip = lambda f, i: plus(hand()(f), plus((.07, 0), way(i / n * 360, .055)))
    d.add("body", "line", .065, "hand", lambda f, i: [hand()(f), tip(f, i)])
    d.add(GEAR, "line", .022, "", lambda f, i: [plus(hand()(f), plus((.07, 0), way(i / n * 360 + a, .13))) for a in range(40, 281, 30)])


bent_arm = up(arm=(10, 78))
move("Wrist Circles", [bent_arm, bent_arm, bent_arm], [turned_hand], loop=True)

# Neck
move("Chin To Chest Stretch", [Side(leg=(3, 6), grip=(-.04, .24), flare=.8), Side(leg=(3, 6), curl=6, head=46, hand=(.06, 1.64), flare=.8)])
neck = lambda t: Front(hip=(0, .925), tilt=t, arm=((.36, 1.56), (.02 + math.sin(math.radians(t)) * .2, 1.76 - t * .002)), arm2=(8, 4))
move("Side Neck Stretch", [neck(0), neck(30)])


# Rolling over foam. The roll stays, the body goes over it
def foam(x, y=.09, r=.085):
    return many(dot(x, y, r, "front", GEAR), dot(x, y, .028, "front", "gap"))


def rolls(names, a, b, x, **k):
    move(names, [a, b], [], [foam(x, **k)])


sup = lambda x, h=.26, t=128, **k: Side(**{"hip": (x, h), "torso": t, "hand": (x - .44, .05), "leg": (30, 2, 0), **k})
rolls("Hamstring-SMR", sup(-.22, .27, 136, leg=(24, 2, 0), hand=(-.7, .05)), sup(-.06, .27, 146, leg=(24, 2, 0), hand=(-.7, .05)), .1)
rolls("Calves-SMR", sup(-.52, .2, 130, leg=(22, 2, 0), hand=(-.98, .05)), sup(-.36, .2, 140, leg=(22, 2, 0), hand=(-.98, .05)), .16)
rolls("Piriformis-SMR", Side(hip=(-.06, .3), torso=134, foot=(.42, A), leg2=(96, 100), hand=(-.58, .08)), Side(hip=(.06, .3), torso=140, foot=(.42, A), leg2=(96, 100), hand=(-.56, .05)), .0)
rolls("Lower Back-SMR", Side(hip=(.12, .22), torso=172, foot=(.6, A), arm=(28, 110), flare=.8), Side(hip=(.28, .22), torso=172, foot=(.6, A), arm=(28, 110), flare=.8), .0)
rolls("Rhomboids-SMR", Side(hip=(.34, .3), torso=184, foot=(.76, A), arm=(40, 118), flare=.8), Side(hip=(.5, .3), torso=184, foot=(.76, A), arm=(40, 118), flare=.8), .0)
rolls("Neck-SMR", Side(hip=(.5, .11), torso=178, head=4, foot=(.92, A), arm=(6, 4)), Side(hip=(.5, .11), torso=178, head=-8, foot=(.92, A), arm=(6, 4)), -.13, y=.05, r=.06)
prone_roll = lambda x, leg=(4, 4, 60): Side(hip=(x, .25), torso=3, arm=(84 - x * 60, 92), leg=leg)
rolls("Quadriceps-SMR", prone_roll(-.02), prone_roll(.16), -.16)
hip_side = lambda x: Front(hip=(x, .27), lean=158, arm=(30, 44, .8, .7), arm2=((.52, .08), (.34, .05)), leg=((.3, .3), (.34, .05)), leg2=(-80, -80))
rolls("Iliotibial Tract-SMR", hip_side(-.1), hip_side(.08), .22)
low_side = lambda x: Front(hip=(x, .26), lean=150, arm=(30, 44, .8, .7), arm2=((.5, .1), (.36, .05)), leg=(80, 82), leg2=(-80, -82))
rolls("Peroneals-SMR", low_side(-.12), low_side(.04), .56)
lat = lambda x: Front(hip=(x, .15), lean=172, arm=(20, 60, .8, .6), arm2=((.72, .26), (.98, .3)), leg=((.28, .34), (.36, .06)), leg2=(-84, -84))
rolls("Latissimus Dorsi-SMR", lat(.0), lat(.12), -.32)
upper = lambda x: Front(hip=(x, .24), lean=176, arm=(20, 60, .8, .6), arm2=((.56, .2), (.42, .06)), leg=((.3, .32), (.4, .06)), leg2=(-78, -78))
rolls("Brachialis-SMR", upper(.0), upper(.1), -.46)
shin_roll = many(shape("front", "line", .05, lambda f: [plus(hand()(f), (-.12, .1)), plus(hand()(f), (.12, -.1))]), shape("front", "dot", .05, lambda f: [hand()(f)]))
move("Anterior Tibialis-SMR", [Side(hip=(0, .11), torso=78, curl=10, foot=(.42, A), hand=(.36, .4)), Side(hip=(0, .11), torso=66, curl=16, foot=(.42, A), hand=(.45, .2))], [shin_roll])
seat_foot = lambda x: sit(torso=86, foot=(x, .13), foot2=(.46, A), hand=(.3, .62))
move("Foot-SMR", [seat_foot(.36), seat_foot(.46)], [], [stool, dot(.5, .045, .045, "front", GEAR)])


# A stretch goes slowly and is held
for name in ALL.keys() - before:
    tempo(name, .7 if ALL[name].loop else 1.3, rest=0 if ALL[name].loop else 1.2)
tempo("Landmine Linear Jammer | Single-Arm Linear Jammer | Lower Back Curl | Superman | Chair Leg Extended Stretch | Rear Leg Raises | Side Leg Raises | Front Leg Raises", .85, rest=.3)
tempo("Flutter Kicks | Scissor Kick | Groiners | Dynamic Chest Stretch | Dynamic Back Stretch", .4, rest=.05)
tempo("Toe Touchers | Shoulder Raise | Torso Rotation", .7, rest=.2)
tempo("Arm Circles | Elbow Circles | Shoulder Circles | Wrist Circles | Ankle Circles | Knee Circles | Standing Hip Circles | Hip Circles (prone)", .45)
tempo("Inchworm | World's Greatest Stretch", .9, rest=.5)
tempo("Reverse Lunge with Torso Rotation", .9, rest=.4)
