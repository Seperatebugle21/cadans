"""The trunk: crunches, sit-ups, raises, twists, side bends and holding still."""
from figure import ANKLE as A, Front, Side, mix, plus, way
from gear import *
from register import move, tempo
from stances import *

BEHIND_HEAD = dict(grip=(-.03, .2), flare=.75)
AT_SIDES = dict(arm=(4, 4))
CROSSED = dict(arm=(26, 112), flare=.8)
OVERHEAD = dict(arm=(176, 4))


def crunch(arms, bend=34, **k):
    """On the back, and only the shoulders come up."""
    return [Side(**{"hip": (0, .11), "torso": 180, "foot": (.42, A), **arms, **k}), Side(**{"hip": (0, .11), "torso": 176, "curl": bend, "head": 12, "foot": (.42, A), **arms, **k})]


def rises(arms, to=108, start=180, hip=(0, .11), **k):
    """All the way up."""
    k = {"foot": (.42, A), **k}
    return [Side(hip=hip, torso=start, **arms, **k), Side(hip=hip, torso=to, curl=14, **arms, **k)]


move("Crunches", crunch(BEHIND_HEAD))
move("Crunch - Hands Overhead", crunch(OVERHEAD))
move("Tuck Crunch", crunch(CROSSED, foot=None, leg=(88, 70)))
move("Weighted Crunches", crunch(dict(grip=(.14, -.08))), [disc(.14)])
move("Crunch - Legs On Exercise Ball", crunch(BEHIND_HEAD, foot=(.62, .56), toes=30), [], [dot(.6, .25, .25)])
move("Cross-Body Crunch", [Side(hip=(0, .11), torso=180, foot=(.42, A), **BEHIND_HEAD), Side(hip=(0, .11), torso=172, curl=40, head=8, leg=(104, 100), foot2=(.42, A), **BEHIND_HEAD)])
move("Elbow to Knee", [Side(hip=(0, .11), torso=180, foot2=(.42, A), leg=(62, 118), **BEHIND_HEAD), Side(hip=(0, .11), torso=172, curl=42, head=8, foot2=(.42, A), leg=(84, 118), **BEHIND_HEAD)])
def side_crunch(lift, legs=0):
    f = Front(hip=(0, .13), lean=180 - lift, arm=(90, 90), leg=(90, 90))
    s, skull = f.arms[0][0], f.skull
    low_ = f.arms[1][0]
    return Front(hip=(0, .13), lean=180 - lift, tilt=-lift * .4, arm=((s[0] + .02, s[1] + .27), (skull[0] + .06, skull[1] + .06)), arm2=((-low_[0] - .24, .06), (-low_[0] + .02, .05)),
                 leg=((.42, .21 + legs * .55), (.84, .19 + legs)), leg2=((-.42, .07 + legs * .5), (-.84, .06 + legs * .95)))


move("Oblique Crunches | Oblique Crunches - On The Floor", [side_crunch(2), side_crunch(26)])
move("Side Jackknife", [side_crunch(2), side_crunch(28, .34)])
move("Alternate Heel Touchers", [Front(hip=(0, 0), size=1, lean=90 + s * 16, leg=((.15, -.24), (.13, -.37)), arm=((.34, .2 - s * .06), (.3 - s * .06, -.02 - s * .1)), arm2=((.34, .2 + s * .06), (.3 + s * .06, -.02 + s * .1))) for s in (1, -1)], floor=False)
ball_ = dot(-.1, .28, .28)
move("Exercise Ball Crunch", [Side(hip=(.12, .54), torso=172, curl=-14, foot=(.6, A), **BEHIND_HEAD), Side(hip=(.12, .54), torso=168, curl=34, foot=(.6, A), **BEHIND_HEAD)], [], [ball_])

# With a slope under the back
hill = many(line((.1, .5), (-.7, .24), width=.08), post(-.45, .3, .04), post(.05, .48, .04), line((.06, .3), (.5, .3), width=.04), dot(.5, .33, .05))
sloped = lambda arms, torso=199, curl=0, **k: Side(hip=(0, .62), torso=torso, curl=curl, foot=(.44, .42), toes=20, **arms, **k)
move("Decline Crunch", [sloped(BEHIND_HEAD), sloped(BEHIND_HEAD, 197, 36, head=10)], [], [hill])
move("Decline Oblique Crunch", [sloped(dict(grip=(-.03, .2), flare=.75, arm2=(30, 40))), sloped(dict(grip=(-.03, .2), flare=.75, arm2=(30, 40)), 172, 26)], [], [hill])
move("Weighted Sit-Ups - With Bands", [sloped(dict(arm=(24, 132))), sloped(dict(arm=(24, 132)), 108, 10)], [between_places(lambda f: (-.6, .2), hand())], [hill])
move("Press Sit-Up", [sloped(dict(arm=(-10, 126))), sloped(dict(arm=(168, 4)), 104, 6)], [barbell(.15)], [hill])
up_slope = lambda h, t, leg, curl=0: Side(hip=h, torso=t, curl=curl, leg=leg, hand=(-.86, .78))
slope_up = many(line((.14, .2), (-.62, .6), width=.08), post(-.5, .52, .04), post(.08, .22, .04))
move("Decline Reverse Crunch", [up_slope((.04, .36), 152, (60, 90)), up_slope((-.02, .52), 168, (118, 100), 16)], [], [slope_up])

# Sit-ups
move("Sit-Up", rises(BEHIND_HEAD, 104))
move("3/4 Sit-Up", rises(BEHIND_HEAD, 128))
move("Janda Sit-Up", rises(CROSSED, 104))
move("Frog Sit-Ups", [Side(hip=(0, .11), torso=180, leg=(20, 58, 40), **CROSSED), Side(hip=(0, .11), torso=172, curl=36, leg=(20, 58, 40), **CROSSED)])
move("Otis-Up", [Side(hip=(0, .11), torso=180, foot=(.42, A), arm=(-6, 116)), Side(hip=(0, .11), torso=104, curl=8, foot=(.42, A), arm=(164, 4))], [disc(.13)])
legs_out = dict(hip=(0, .12))
move("Jackknife Sit-Up", [Side(torso=180, leg=(2, 2, 60), **OVERHEAD, **legs_out), Side(torso=132, curl=12, leg=(84, 6, 50), arm=(82, 4), **legs_out)])
move("Cocoons", [Side(torso=180, leg=(2, 2, 60), **OVERHEAD, **legs_out), Side(torso=164, curl=36, leg=(112, 116), arm=(70, 8), **legs_out)])
bike = lambda a, b: Side(hip=(0, .11), torso=170, curl=32, leg=a, leg2=b, **BEHIND_HEAD)
move("Air Bike", [bike((96, 108), (26, 8, 50)), bike((26, 8, 50), (96, 108))])
back_flat = dict(hip=(0, .11), torso=180)
move("Dead Bug", [Side(**back_flat, arm=(90, 0), leg=(90, 90)), Side(**back_flat, arm=(168, 4), arm2=(90, 0), leg=(90, 90), leg2=(12, 6)), Side(**back_flat, arm=(90, 0), leg=(90, 90)), Side(**back_flat, arm=(90, 0), arm2=(168, 4), leg=(12, 6), leg2=(90, 90))], loop=True)
move("Hollow Hold", [Side(hip=(0, .12), torso=176, curl=20, arm=(162, 4), leg=(12, 2, 60)), Side(hip=(0, .12), torso=176, curl=24, arm=(160, 4), leg=(16, 2, 60))])

# Legs up
move("Reverse Crunch", [Side(hip=(0, .11), torso=180, leg=(88, 90), **AT_SIDES), Side(hip=(-.02, .24), torso=196, curl=16, leg=(128, 96), arm=(-14, 4))])
move("Bent-Knee Hip Raise", [Side(**back_flat, leg=(52, 96), **AT_SIDES), Side(hip=(-.02, .24), torso=196, curl=16, leg=(118, 96), arm=(-14, 4))])
move("Bottoms Up", [Side(**back_flat, leg=(2, 2, 40), **AT_SIDES), Side(**back_flat, leg=(100, 110), **AT_SIDES), Side(hip=(-.04, .36), torso=210, curl=30, leg=(64, 6, 40), arm=(-28, 4))])
move("Leg Pull-In", [Side(**back_flat, leg=(6, 2, 40), **AT_SIDES), Side(**back_flat, leg=(106, 106), **AT_SIDES)])
move("Cable Reverse Crunch", [Side(**back_flat, leg=(78, 78), **BEHIND_HEAD), Side(hip=(-.02, .24), torso=196, curl=16, leg=(126, 96), **BEHIND_HEAD)], [rope(1.15, .2, foot=True, grip=False)])
flat_bench = [pad((-.66, .42), (.08, .42))]
on_top = lambda **k: Side(**{"hip": (0, .56), "torso": 180, "hand": (-.62, .43), **k})
move("Flat Bench Lying Leg Raise", [on_top(leg=(-4, 4, 40)), on_top(leg=(90, 4, 30))], [], flat_bench)
move("Flat Bench Leg Pull-In", [on_top(leg=(0, 4, 40)), on_top(leg=(108, 108))], [], flat_bench)
edge = lambda t, leg: Side(hip=(0, .54), torso=t, hand=(-.16, .46), leg=leg)
short = [pad((-.42, .41), (.14, .41))]
move("Seated Flat Bench Leg Pull-In", [edge(122, (32, 8, 40)), edge(112, (92, 106, 30))], [], short)
move("Seated Leg Tucks", [edge(132, (38, 10, 40)), edge(108, (96, 106, 30))], [], short)
move("Smith Machine Hip Raise", [Side(hip=(0, .56), torso=180, foot=(.05, 1.38), toes=170, hand=(-.62, .43)), Side(hip=(-.02, .72), torso=194, curl=14, foot=(.05, 1.54), toes=170, hand=(-.62, .43))], [shape("front", "ring", .17, lambda f: [plus(f.legs[0]["joints"][2], (-.05, .07))])], [*flat_bench, post(.0, 2.0, .035)])

# Hanging
HB = [side_bar(.06)]
hanging = lambda leg, torso=90, hip=(.02, 1.04), curl=0: Side(hip=hip, torso=torso, curl=curl, hand=(.06, HIGH), leg=leg)
move("Hanging Leg Raise", [hanging((2, 6, 40)), hanging((92, 4, 30), 98)], [], HB)
move("Hanging Pike", [hanging((90, 90)), hanging((158, 6, 30), 118, (.18, 1.16), 14)], [], HB)
move("Alternating Hanging Knee Raises", [Side(hip=(.02, 1.04), hand=(.06, HIGH), leg=(96, 100), leg2=(4, 6, 40)), Side(hip=(.02, 1.04), hand=(.06, HIGH), leg=(4, 6, 40), leg2=(96, 100))], [], HB)
move("Gorilla Chin/Crunch", [hanging((6, 90)), Side(hip=(-.02, 1.4), torso=100, hand=(.06, HIGH), leg=(112, 118))], [], HB)
on_bars = [post(-.3, 1.95, .07), line((-.26, 1.12), (.28, 1.12), width=.07), line((-.24, 1.35), (-.24, 1.75), width=.09)]
resting = lambda leg: Side(hip=(-.02, .95), torso=90, arm=(4, 88), leg=leg)
move("Knee/Hip Raise On Parallel Bars", [resting((4, 6, 40)), resting((98, 100))], [], on_bars)
par = [line((-.34, .35), (.36, .35), width=.05), post(-.28, .34), post(.3, .34)]
move("L-Sit", [Side(hip=(-.02, .42), torso=92, hand=(.02, .37), leg=(88, 2, 40)), Side(hip=(-.02, .43), torso=93, hand=(.02, .37), leg=(91, 2, 40))], [], par)

# On hands or lower arms
elbows = Side(hip=plus((0, .175), way(9.5, .846)), torso=9.5, foot=(0, .175), toes=-70, arm=(80, 90))
move("Plank", [elbows, Side(hip=plus((0, .175), way(10.2, .846)), torso=8.6, foot=(0, .175), toes=-70, hand=elbows.arms[0]["joints"][2])])
move("Butt-Ups", [elbows, Side(hip=(.72, .62), torso=-24, foot=(0, .175), toes=-60, hand=elbows.arms[0]["joints"][2])])
H = (1.28, .045)
move("Mountain Climbers", [plank(18.2, H, foot2=None, leg2=(118, 132)), plank(18.2, H, foot=None, leg=(118, 132), foot2=(0, .175), toes2=-70)], loop=True)
move("Spider Crawl", [plank(10, H), plank(10, H, foot2=(0, .175), toes2=-70, foot=None, leg=(146, 150))])
slings = many(shape("front", "line", .03, lambda f: [(-.1, 1.7), f.legs[0]["joints"][2]]), shape("front", "dot", .04, lambda f: [f.legs[0]["joints"][2]]))
move("Suspended Reverse Crunch", [Side(hip=(.845, .5), torso=7, foot=(0, .42), toes=-95, hand=(1.36, .045)), Side(hip=(.86, .66), torso=-6, foot=(.52, .42), toes=-95, hand=(1.36, .045))], [slings], [line((-.4, 1.7), (.2, 1.7))])
move("Exercise Ball Pull-In", [Side(hip=(.845, .56), torso=4, foot=(0, .56), toes=-95, hand=(1.36, .045)), Side(hip=(.86, .72), torso=-10, foot=(.5, .58), toes=-95, hand=(1.36, .045))], [shape("behind", "dot", .26, lambda f: [(mix(f.legs[0]["joints"][1], f.legs[0]["joints"][2], .8)[0], .26)], layer=PROP)])
move("Downward Facing Balance", [Side(hip=(0, .66), torso=-12, leg=(20, 10, 40), hand=(.62, .05)), Side(hip=(0, .66), torso=-20, leg=(-8, 2, 50), hand=(.62, .05))], [], [dot(.04, .28, .28)])
wheel = many(shape("front", "ring", .11, lambda f: [(hand()(f)[0], .11)]), shape("front", "dot", .03, lambda f: [(hand()(f)[0], .11)]))
rolled = [Side(hip=(-.02, .49), torso=12, curl=8, foot=(-.42, .06), toes=186, hand=(.52, .12)), Side(hip=(.28, .37), torso=-2, foot=(-.42, .06), toes=186, hand=(1.3, .12))]
move("Ab Roller", rolled, [wheel])
bar_wheel = many(shape("front", "ring", .17, lambda f: [(hand()(f)[0], .17)]), shape("front", "dot", .03, lambda f: [(hand()(f)[0], .17)]))
rolled_ = [Side(hip=(-.02, .49), torso=14, curl=6, foot=(-.42, .06), toes=186, hand=(.52, .18)), Side(hip=(.28, .39), torso=0, foot=(-.42, .06), toes=186, hand=(1.3, .18))]
move("Barbell Ab Rollout - On Knees", rolled_, [bar_wheel])
move("Barbell Ab Rollout", [Side(hip=(.42, .8), torso=-46, foot=(0, .12), toes=-20, hand=(.84, .18)), Side(hip=plus((0, .175), way(12, .846)), torso=10, foot=(0, .175), toes=-60, hand=(1.8, .18))], [bar_wheel])
move("Barbell Rollout from Bench", [Side(hip=(-.02, .92), torso=-14, curl=8, foot=(-.42, .5), toes=186, hand=(.55, .18)), Side(hip=(.2, .8), torso=-22, foot=(-.42, .5), toes=186, hand=(1.06, .2))], [bar_wheel], [pad((-.62, .41), (.1, .41))])
move("Suspended Fallout", [plank(38, (1.3, .47)), plank(22, (1.78, .86))], [shape("front", "line", .03, lambda f: [(1.3, 2.0), hand()(f)]), shape("front", "dot", .04, lambda f: [hand()(f)])], [line((1.0, 2.0), (1.6, 2.0))])
all_four = dict(hip=(-.02, .49), torso=6, hand=(.46, .045), foot=(-.45, .06), toes=186)
move("Bird Dog", [Side(**all_four), Side(hip=(-.02, .49), torso=6, foot=(-.45, .06), toes=186, foot2=None, leg2=(-4, 4, 30), hand=(.46, .045), arm2=(174, 2))])


# Side bridge, seen from the front
move("Side Bridge", [Front(hip=(0, .12), lean=152, arm=(28, 40, .9, .6), arm2=((.52, .06), (.32, .05)), leg=(86, 90), leg2=(-88, -90)), Front(hip=(0, .3), lean=164, arm=(28, 40, .9, .6), arm2=((.52, .07), (.32, .05)), leg=(76, 76), leg2=(-76, -76))])


# Twists, seen from the front
def twisted(s, y=.2, hip=.12, lean=0):
    """Both arms to one side."""
    near_, far_ = ((.34, y + .22), (.44, y)), ((-.04, y + .16), (-.36, y + .02))
    arms = (near_, far_) if s > 0 else (far_, near_)
    return Front(hip=(0, hip), size=.86, lean=90 - s * lean, arm=arms[0], arm2=arms[1], leg=((.29, hip + .27), (.22, hip - .02)))


centre = shape("front", "ring", .13, lambda f: [mix(f.arms[0][2], f.arms[1][2], .5)])
move("Russian Twist", [twisted(1, .24, lean=6), twisted(-1, .24, lean=6)])
move("Plate Twist", [twisted(1, .24, lean=6), twisted(-1, .24, lean=6)], [centre, shape("front", "dot", .03, lambda f: [mix(f.arms[0][2], f.arms[1][2], .5)])])
turned = lambda s: Front(hip=(0, .53), leg=((.24, .5), (.26, A)), lean=90, arm=(40, 158, .75 - s * .2, .85), arm2=(40, 158, .75 + s * .2, .85))
fseat = [line((-.22, .42), (.22, .42), width=.09), post(0, .4, .06)]
move("Seated Barbell Twist", [turned(.9), turned(-.9)], [long_bar(.62, 0)], fseat)
wide_legs = dict(leg=((.3, .47), (.42, A)), hip=(0, .84))


def swung(s, y, x=.5, **k):
    near_, far_ = ((.36, (y + 1.28) / 2 + .02), (x, y)), ((-.1, (y + 1.24) / 2), (-x + .08, y + .01))
    arms = (near_, far_) if s > 0 else (far_, near_)
    return Front(arm=arms[0], arm2=arms[1], lean=90 - s * 5, **{**wide_legs, **k})


middle = lambda f: mix(f.arms[0][2], f.arms[1][2], .5)
overhead = lambda y=1.5: Front(arm=((.2, 1.36), (.05, y)), **wide_legs)
pole = many(shape("front", "line", .04, lambda f: [(0, .06), middle(f), plus(middle(f), tuple(c * .12 for c in (0, 1)))]), shape("front", "ring", .15, lambda f: [middle(f)]))
move("Landmine 180's", [swung(1, .86), overhead(1.52), swung(-1, .86)], [pole])
KB = many(shape("front", "line", .035, lambda f: [middle(f), plus(middle(f), (0, -.1))]), shape("front", "dot", .095, lambda f: [plus(middle(f), (0, -.17))]))
move("Kettlebell Pirate Ships", [swung(1, 1.5, .56), Front(arm=((.17, 1.05), (.05, .8)), **wide_legs), swung(-1, 1.5, .56)], [KB])
move("Spell Caster", [swung(1, .86, .42), Front(arm=((.17, 1.05), (.12, .78)), **wide_legs), swung(-1, .86, .42)], [bell(0), bell(1)])
cable_x = lambda x, y: [shape("front", "line", .018, lambda f: [(x, y), middle(f)]), shape("front", "dot", .045, lambda f: [middle(f)])]
move("Standing Cable Wood Chop", [swung(1, 1.52, .5), swung(-1, .72, .44)], cable_x(1.1, 1.9), [column(1.1, 1.9)])
move("Standing Cable Lift", [swung(1, .72, .44), swung(-1, 1.52, .5)], cable_x(1.1, .12), [column(1.1, .12)])
move("Cable Judo Flip", [swung(1, .8, .46), overhead(1.42), swung(-1, .72, .44)], cable_x(1.1, .2), [column(1.1, .2)])
side_step = lambda **k: Side(hip=(0, .84), torso=88, foot=(.2, A), foot2=(-.22, A), **k)
move("Pallof Press", [side_step(arm=(4, 118)), side_step(arm=(82, 4))], [shape("behind", "line", .018, lambda f: [(-.55, 1.28), hand()(f)]), shape("front", "dot", .045, lambda f: [hand()(f)])], [line((-.6, .02), (-.6, 1.95), width=.07), dot(-.55, 1.28, .05)])
move("Pallof Press With Rotation", [swung(1, 1.16, .5), Front(arm=((.17, 1.12), (.03, 1.2)), **wide_legs), swung(-1, 1.16, .5)], cable_x(1.15, 1.2), [column(1.15, 1.2)])
flat_ball = lambda s: Front(hip=(0, .52), size=.34, leg=((.17, .5), (.2, A)), arm=((.2 + s * .16, .98), (.04 + s * .52, 1.16 - abs(s) * .32)), arm2=((.2 - s * .16, .98), (.04 - s * .52, 1.16 - abs(s) * .32)))
move("Cable Russian Twists", [flat_ball(0), flat_ball(-1)], cable_x(1.15, 1.16), [column(1.15, 1.16), dot(0, .27, .27)])

# Cables over the head
kneel_ = lambda torso, curl, **k: Side(hip=(-.05, .48), torso=torso, curl=curl, foot=(-.47, .06), toes=186, grip=(.1, .24), flare=.8, **k)
above = rope(.62, 1.98)
move("Cable Crunch | Rope Crunch", [kneel_(78, 0), kneel_(34, 34)], [above])
move("Kneeling Cable Crunch With Alternating Oblique Twists", [kneel_(78, 0), Side(hip=(-.05, .48), torso=34, curl=34, foot=(-.47, .06), toes=186, grip=(.1, .24), grip2=(.02, .3), flare=.55)], [above])
move("Standing Rope Crunch", [up(grip=(.1, .22), flare=.8), up(torso=62, curl=42, grip=(.1, .22), flare=.8)], [rope(-.5, 1.98)])
move("Cable Seated Crunch", [sit(torso=96, grip=(.08, .16), flare=.8), sit(torso=62, curl=42, grip=(.08, .16), flare=.8)], [rope(-.62, 1.8)], [stool])
crunchseat = many(line((-.22, .42), (.18, .42), width=.09), post(0, .4, .07), line((-.2, .5), (-.24, 1.0), width=.08), line((-.24, 1.0), (-.3, 1.55), width=.05))
move("Ab Crunch Machine", [sit(torso=94, arm=(150, 100), flare=.85), sit(torso=74, curl=40, arm=(140, 100), flare=.85)], [many(lever((-.3, 1.55), hand(), .045, "front"), roller(hand(), .04, layer=GEAR))], [crunchseat])
bosu = still("area", .06, (-.16, .05), (.24, .05), (.18, .2), (.04, .27), (-.1, .2))
move("Bosu Ball Cable Crunch With Side Bends", [Side(hip=(.12, .3), torso=170, curl=-10, foot=(.56, A), arm=(40, 4)), Side(hip=(.12, .3), torso=158, curl=34, foot=(.56, A), arm=(46, 4))], [rope(-1.2, .12, stage="middle")], [bosu])

# Bending to the side
to_head = lambda s: Front(lean=90 - s, hip=(0, .925), arm=(6 - 0, 4), arm2=((.34 - s * .008, 1.55 + s * .003), (.09 - s * .012, 1.64)))
move("Dumbbell Side Bend", [to_head(-6), to_head(26)], [bell(0, flat=False)])
move("Barbell Side Bend", [Front(lean=90 - s, hip=(0, .925), arm=(40 - s, 158 - s, .75, .85), arm2=(40 + s, 158 + s, .75, .85)) for s in (22, -22)], [long_bar(.75, .3)])
move("One-Arm High-Pulley Cable Side Bends", [Front(lean=90 + 4, hip=(0, .925), arm=((.36, 1.42), (.34, 1.7)), arm2=(24, -20, .9, .9)), Front(lean=90 - 24, hip=(0, .925), arm=((.52, 1.24), (.56, 1.5)), arm2=(24, -20, .9, .9))], [shape("front", "line", .018, lambda f: [(.85, 1.95), f.arms[0][2]]), shape("front", "dot", .045, lambda f: [f.arms[0][2]])], [column(.85, 1.95)])


def on_ball(t):
    f = Front(hip=(.12, .56), lean=180 - t, arm=(90, 90), leg=(90, 90))
    s, skull = f.arms[0][0], f.skull
    return Front(hip=(.12, .56), lean=180 - t, arm=((s[0] - .12 + .06, s[1] + .26), (skull[0] - .12 + .02, skull[1] + .14)), arm2=(150, 220, .6, .6), leg=((.38, .38), (.72, .1)), leg2=((-.4, .34), (-.68, .08)))


move("Weighted Ball Side Bend", [on_ball(-14), on_ball(24)], [shape("front", "ring", .12, lambda f: [f.arms[0][2]]), shape("front", "dot", .03, lambda f: [f.arms[0][2]])], [dot(-.02, .27, .27)])


# Windmills
def mill(lean, free=None):
    """One arm stays straight up while the trunk goes down to the other side."""
    f = Front(hip=(0, .84), lean=lean, leg=((.3, .47), (.4, A)))
    s = f.arms[0][0]
    low_ = f.arms[1][0]
    free = free or ((-low_[0], low_[1] - .29), (-low_[0] + .01, max(low_[1] - .58, .14)))
    return Front(hip=(0, .84), lean=lean, leg=((.3, .47), (.4, A)), arm=((s[0], s[1] + .3), (s[0], s[1] + .59)), arm2=free)


ball_up = many(shape("front", "line", .035, lambda f: [f.arms[0][2], plus(f.arms[0][2], (.08, -.07))]), shape("front", "dot", .09, lambda f: [plus(f.arms[0][2], (.11, -.1))]))
ball_low = many(shape("front", "line", .035, lambda f: [f.arms[1][2], plus(f.arms[1][2], (0, -.1))]), shape("front", "dot", .09, lambda f: [plus(f.arms[1][2], (0, -.15))]))
stand, deep = mill(90), mill(172)
move("Kettlebell Windmill", [stand, deep], [ball_up])
move("Advanced Kettlebell Windmill", [mill(90, ((.3, 1.05), (.08, .95))), mill(166, ((.36, .98), (.2, .94)))], [ball_up])
move("Double Kettlebell Windmill", [mill(90), mill(160)], [ball_up, ball_low])


def bent_press(lean, up_):
    f = Front(hip=(0, .84), lean=lean, leg=((.3, .47), (.4, A)))
    s, low_ = f.arms[0][0], f.arms[1][0]
    arm = ((s[0], s[1] + .3), (s[0], s[1] + .59)) if up_ else ((s[0] + .14, s[1] - .25), (s[0] + .18, s[1] + .04))
    return Front(hip=(0, .84), lean=lean, leg=((.3, .47), (.4, A)), arm=arm, arm2=((-low_[0], low_[1] - .29), (-low_[0] + .01, max(low_[1] - .58, .14))))


move("Bent Press", [bent_press(90, False), bent_press(160, True), bent_press(90, True)], [ball_up])
squat_wide = dict(hip=(0, .66), size=.72, leg=((.34, .42), (.36, A)))
figure8 = lambda s: Front(**squat_wide, arm=((.2, .72), (.0 + .24 * (s > 0) + .02, .34)), arm2=((.2, .72), (.0 + .24 * (s < 0) + .02, .34)))


def passes(d, now):
    """The kettlebell goes from one hand to the other."""
    if now == "front":
        n = len(d.frames) - 1
        at = lambda f, i: plus(mix(f.arms[0][2], f.arms[1][2], i / n), (0, -.06))
        d.add(GEAR, "line", .035, "", lambda f, i: [plus(at(f, i), (0, .06)), plus(at(f, i), (0, -.06))])
        d.add(GEAR, "dot", .095, "", lambda f, i: [plus(at(f, i), (0, -.09))])


move("Kettlebell Figure 8 | Kettlebell Pass Between The Legs", [figure8(1), figure8(-1)], [passes])
halo = lambda x, y, e: Front(hip=(0, .925), arm=((.27 + x * .3, e), (.05 + x, y)), arm2=((.27 - x * .3, e), (.05 - x, y)))
KBH = many(shape("front", "dot", .085, lambda f: [plus(middle(f), (0, .06))]))
round_ = [halo(0, 1.36, 1.24), halo(.2, 1.6, 1.42), halo(0, 1.86, 1.52), halo(-.2, 1.6, 1.42)]
move("Kettlebell Halo", round_, [KBH], loop=True)
move("Kettlebell Halo with Overhead Extension", [*round_[:3], Front(hip=(0, .925), arm=((.19, 1.66), (.05, 1.94))), round_[2], round_[3]], [KBH], loop=True)

# Throwing down
slam_up, slam_down = Side(hip=(0, .86), torso=92, foot=(.2, A), foot2=(-.26, A + .05), toes2=-25, arm=(168, 14), arm2=(20, 40)), Side(hip=(-.16, .72), torso=42, curl=16, foot=(.2, A), foot2=(-.26, A + .05), toes2=-25, arm=(54, 6), arm2=(20, 40))


def thrown(*path, r=.12, hold=.55):
    """A ball that is held first and flies along [path] afterwards."""
    def draw(d, now):
        if now != "middle":
            return
        n = len(d.frames) - 1
        cut = round(n * hold)
        def at(f, i):
            x, y = fore(f)
            here = plus(hand()(f), (x * .07, y * .07)) if d.side else middle(f)
            if i <= cut:
                return here
            f0 = d.frames[cut]
            x, y = fore(f0)
            first = plus(hand()(f0), (x * .07, y * .07)) if d.side else middle(f0)
            points = [first, *path]
            t = (i - cut) / max(n - cut, 1) * (len(points) - 1)
            k = min(int(t), len(points) - 2)
            return mix(points[k], points[k + 1], t - k)
        d.add(GEAR, "dot", r, "", lambda f, i: [at(f, i)])
    return draw


move("One-Arm Medicine Ball Slam", [slam_up, slam_down], [thrown((.55, .13), hold=.7)])

tempo("Mountain Climbers", .3)
tempo("Air Bike", .5, rest=.1)
