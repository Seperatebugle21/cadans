"""Running and machines for it, jumps, throws, and what strong people carry, push and lift."""
import math

from figure import ANKLE as A, Front, Side, mix, plus, way
from gear import *
from moves_core import swung, thrown
from register import move, tempo
from stances import *


# Running
def stride(torso, hip, front_leg, back_leg, arms=(38, -34), elbows=88):
    """Half a step further it is the other leg."""
    f = lambda a, b, x, y: Side(hip=(0, hip), torso=torso, leg=a, leg2=b, arm=(x, elbows), arm2=(y, elbows))
    return [f(front_leg[0], back_leg[0], arms[1], arms[0]), f(front_leg[1], back_leg[1], 0, 0),
            f(back_leg[0], front_leg[0], arms[0], arms[1]), f(back_leg[1], front_leg[1], 0, 0)]


def run(torso=82, hip=.93, lift=48, kick=62, **k):
    return stride(torso, hip, ((lift, 34, 0), (4, 12, 0)), ((-26, 34, 20), (30, kick + 32, 10)), **k)


walk = lambda torso=88, **k: stride(torso, .9, ((24, 6, -4), (4, 8, 0)), ((-18, 12, 6), (14, 44, 6)), **{"arms": (20, -18), "elbows": 14, **k})
move("Running, Outdoor", run(), loop=True)
move("Walking, Outdoor", walk(), loop=True)
move("Sprints", run(72, .95, 82, 84, arms=(62, -52)), loop=True)
move("Shuttle Runs", run(74, .93, 62, 74, arms=(52, -44)), [], [still("line", .07, (.62, .04), (.62, .22), layer=PROP), still("line", .07, (-.62, .04), (-.62, .22), layer=PROP)], loop=True)
uphill = many(line((-.8, -.16), (.8, .2), width=.05))
move("Trail Running/Walking", run(78, .97, 60, 66), [], [line((-.8, -.04), (-.35, .02), (.1, -.03), (.5, .06), (.8, .03), width=.05)], loop=True)
move("Hill Sprints", run(66, 1.0, 84, 82, arms=(62, -52)), [], [uphill], loop=True)
move("Butt Kicks", stride(86, .93, ((10, 126, 20), (6, 60, 10)), ((2, 6, 0), (4, 20, 0))), loop=True)
move("High Knees", stride(88, .93, ((94, 98, 0), (40, 60, 0)), ((0, 4, 10), (6, 14, 0)), arms=(54, -30)), loop=True)
move("Moving Claw Series", run(80, .95, 74, 96, arms=(58, -44)), loop=True)
pack = shape("behind", "line", .24, lambda f: [f.at(-.2, -.05), f.at(-.2, -.26)])
move("Rucking", walk(82), [pack], loop=True)
poles = many(*[shape("middle" if n == 0 else "far", "line", .025, lambda f, n=n: [hand(n)(f), (hand(n)(f)[0] - .12, .03)]) for n in (0, 1)])
move("Hiking", walk(82, arms=(34, 4), elbows=60), [poles, shape("behind", "line", .17, lambda f: [f.at(-.17, -.06), f.at(-.17, -.24)])], loop=True)
belt = many(line((-.75, .06), (.72, .06), width=.09), line((.68, .08), (.78, 1.12), width=.05), line((.6, 1.06), (.82, 1.16), width=.05))
raise_by = lambda poses, d: [Side(hip=plus(p.hip, (0, d)), torso=p.torso, leg=p.legs[0]["bend"], leg2=p.legs[1]["bend"], arm=p.arms[0]["bend"], arm2=p.arms[1]["bend"]) for p in poses]
move("Running, Treadmill | Jogging, Treadmill", raise_by(run(), .1), [], [belt], loop=True)
move("Walking, Treadmill", raise_by(walk(), .1), [], [belt], loop=True)
curved = many(line((-.75, .2), (-.35, .07), (.3, .07), (.75, .24), width=.07), line((.7, .22), (.78, 1.16), width=.05), line((.6, 1.1), (.8, 1.16), width=.05))
move("Assault Runner", raise_by(run(76, .93, 66, 74), .1), [], [curved], loop=True)
move("Skating", stride(58, .8, ((66, 62, 0), (58, 66, 0)), ((-24, 10, 0), (30, 70, 0)), arms=(60, -50), elbows=24), [many(*[shape("front" if n == 0 else "far", "line", .03, lambda f, n=n: [plus(f.legs[n]["joints"][2], (-.05, -.08)), plus(f.legs[n]["joints"][3], (.03, -.05))]) for n in (0, 1)])], loop=True)


def pedals(hip, torso, centre, r=.16, hands=None, steps=4, start=90, swing_=None, **k):
    """Legs that turn a pair of pedals."""
    poses = []
    for i in range(steps):
        a = start - 360 * i / steps
        feet = plus(centre, way(a, r)), plus(centre, way(a + 180, r))
        both = {}
        if swing_:
            s = swing_ * (1, 0, -1, 0)[i]
            both = dict(hand=plus(hands, (s, 0)), hand2=plus(hands, (-s, 0)))
        else:
            both = dict(hand=hands)
        poses.append(Side(hip=hip, torso=torso, foot=feet[0], foot2=feet[1], toes=8, toes2=8, **both, **k))
    return poses


frame = many(ring(-.52, .3, .28), ring(.78, .3, .28), line((-.52, .3), (.1, .34), (.56, .82), (.78, .3), width=.045), line((-.08, .86), (.1, .34), width=.045), line((-.02, .72), (.52, .74), width=.045), line((-.2, .9), (.04, .9), width=.07), line((.56, .82), (.54, 1.0), (.66, 1.0), width=.045))
move("Bicycling", pedals((-.08, 1.0), 50, (.1, .36), hands=(.6, 1.03)), [], [frame], loop=True)
fixed = many(line((-.35, .05), (.7, .05), width=.07), ring(.5, .36, .24), line((-.08, .88), (.06, .06), width=.06), line((.5, .36), (.56, 1.08), (.7, 1.1), width=.05), line((-.2, .9), (.04, .9), width=.07))
move("Bicycling, Stationary", pedals((-.08, 1.0), 58, (.12, .38), hands=(.62, 1.12)), [], [fixed], loop=True)
fan = many(line((-.35, .05), (.8, .05), width=.07), ring(.6, .42, .32), dot(.6, .42, .06), line((-.08, .88), (.06, .06), width=.06), line((-.2, .9), (.04, .9), width=.07))
levers = many(*[lever((.42, .3), hand(n), .045, "far" if n else "behind") for n in (0, 1)])
move("Fan Bike", pedals((-.08, 1.0), 70, (.12, .38), hands=(.42, 1.18), swing_=.12), [levers], [fan], loop=True)
rec = many(line((-.5, .05), (.95, .05), width=.07), line((-.24, .42), (.08, .42), width=.09), line((-.22, .5), (-.36, 1.05), width=.08), post(-.1, .4, .06), ring(.78, .4, .2), line((.78, .4), (.62, .98), width=.05))
move("Recumbent Bike", pedals((-.06, .53), 106, (.66, .42), .13, hands=(.36, .86)), [], [rec], loop=True)
ell = many(line((-.7, .05), (.85, .05), width=.07), ring(.66, .4, .26), line((.66, .3), (.62, 1.3), width=.05))
move("Elliptical Trainer", pedals((0, .97), 86, (.02, .3), .17, hands=(.4, 1.28), swing_=.13), [many(*[lever((.6, .5), hand(n), .045, "far" if n else "behind") for n in (0, 1)]), many(*[shape("behind", "line", .05, lambda f, n=n: [plus(f.legs[n]["joints"][2], (-.1, -.09)), plus(f.legs[n]["joints"][2], (.62, -.02))], layer=PROP) for n in (0, 1)])], [ell], loop=True)
stairs = many(*[still("area", .02, (-.5 + .26 * i, .04), (-.5 + .26 * i, .1 + .16 * i), (-.24 + .26 * i, .1 + .16 * i), (-.24 + .26 * i, .04)) for i in range(5)])
climber = [Side(hip=(0, 1.13), torso=80, hand=(.5, 1.36), **{("foot" if s else "foot2"): (.16, .59), ("foot2" if s else "foot"): (-.1, .34)}) for s in (1, 0)]
move("Stairmaster | Step Mill", climber, [], [stairs, line((.72, .7), (.55, 1.38), width=.05), line((.42, 1.33), (.62, 1.38), width=.05)])
erg = many(line((-.75, .2), (.95, .3), width=.05), post(-.7, .2), post(.85, .3), ring(1.02, .46, .26), line((.62, .26), (.72, .5), width=.06))
rower = lambda hip, torso, **k: Side(hip=hip, torso=torso, foot=(.6, .37), toes=48, **k)
pulls = [rower((.24, .42), 66, arm=(74, 0)), rower((-.18, .4), 74, arm=(74, 0)), rower((-.2, .4), 112, arm=(-24, 112))]
seat_ = shape("behind", "line", .07, lambda f: [plus(f.hip, (-.1, -.11)), plus(f.hip, (.1, -.11))], layer=PROP)
move("Rowing, Stationary", pulls, [shape("front", "line", .02, lambda f: [(1.0, .56), hand()(f)]), shape("front", "dot", .045, lambda f: [hand()(f)]), seat_], [erg])
water = lambda y=0: many(line((-1.3, y), (-.9, y + .03), (-.5, y), (-.1, y + .03), (.3, y), (.7, y + .03), (1.1, y), (1.4, y + .03), width=.03))
boat = many(still("line", .12, (-1.0, .2), (1.15, .2)), water(.06))
oar = shape("front", "line", .035, lambda f: [plus(hand()(f), (-.1, .06)), (hand()(f)[0] * -.7 + .55, .02)])
move("Rowing, On Water", pulls, [oar, seat_], [boat, line((.62, .26), (.72, .46), width=.05)])

# In the water
SURF = [water(.62)]
swim = lambda hip=(0, .5), torso=0, **k: Side(hip=hip, torso=torso, **k)
flutter = ((8, 10, 60), (-8, 6, 60))
move("Swimming, Freestyle", [swim(arm=(172, 4), arm2=(20, 10), leg=flutter[0], leg2=flutter[1]), swim(arm=(95, 40), arm2=(-70, 60), leg=flutter[1], leg2=flutter[0]), swim(arm=(20, 10), arm2=(172, 4), leg=flutter[0], leg2=flutter[1]), swim(arm=(-70, 60), arm2=(95, 40), leg=flutter[1], leg2=flutter[0])], [], SURF, loop=True, floor=False)
back_ = lambda **k: Side(hip=(0, .5), torso=180, **k)
move("Swimming, Backstroke", [back_(arm=(4, 6), arm2=(172, 4), leg=flutter[0], leg2=flutter[1]), back_(arm=(90, 4), arm2=(-80, 30), leg=flutter[1], leg2=flutter[0]), back_(arm=(172, 4), arm2=(4, 6), leg=flutter[0], leg2=flutter[1]), back_(arm=(-80, 30), arm2=(90, 4), leg=flutter[1], leg2=flutter[0])], [], SURF, loop=True, floor=False)
from_top = lambda arm, leg: Front(hip=(0, 0), arm=arm, leg=leg)
move("Swimming, Breaststroke", [from_top((172, 176), (5, 2)), from_top((118, 104), (30, 4)), from_top((60, 200), (62, -30)), from_top((172, 176), (40, 34))], floor=False)
move("Swimming, Butterfly", [swim((0, .5), 6, arm=(170, 4), leg=(6, 14, 60)), swim((0, .54), -8, arm=(80, 20), leg=(-6, 24, 60)), swim((0, .48), 14, arm=(10, 6), leg=(10, 4, 60)), swim((0, .5), 10, arm=(-90, 4), leg=(0, 20, 60))], [], SURF, loop=True, floor=False)
board = still("line", .06, (.86, .56), (1.3, .6), stage="front", layer=GEAR)
move("Kickboard Swimming", [swim(torso=4, arm=(172, 2), leg=flutter[0], leg2=flutter[1]), swim(torso=4, arm=(172, 2), leg=flutter[1], leg2=flutter[0])], [board], SURF, floor=False)
move("Aqua Jogging", run(84, .93, 58, 66), [], [water(1.28)], loop=True, floor=False)

# On the spot
JACK = [front(), Front(hip=(0, .92), arm=(150, 160), leg=(24, 24))]
move("Jumping Jacks", JACK)


def skipped(d, now):
    n = len(d.frames)
    if now == "front":
        def arc(f, i):
            t = i / n * 360
            up_ = math.cos(math.radians(t))
            h = [f.arms[0][2], f.arms[1][2]]
            points = []
            for j in range(9):
                u = j / 8
                base = mix(h[1], h[0], u)
                bulge = math.sin(math.pi * u)
                points.append((base[0] * (1 + .12 * bulge), base[1] + bulge * (up_ * 1.12 if up_ > 0 else up_ * .82)))
            return points
        d.add(GEAR, "line", .025, "", arc)


hop = lambda y: Front(hip=(0, .93 + y), arm=(24, 52, .9, .9), leg=(3, 2))
move("Rope Jumping", [hop(0), hop(.02), hop(.13), hop(.02)], [skipped], loop=True)
guard = dict(hip=(0, .84), foot=(.26, A), foot2=(-.3, A + .05), toes2=-25)
G = (34, 134)
move("Shadow Boxing", [Side(torso=86, arm=G, arm2=G, **guard), Side(torso=82, arm=(88, 4), arm2=G, **guard), Side(torso=86, arm=G, arm2=G, **guard), Side(torso=82, arm=G, arm2=(88, 4), **guard)], loop=True)
H = (.66, .045)
move("Burpees", [up(), low(20, (-.22, .42), hand=(.3, .05)), plank(18.2, H, ankle=(-.62, .175)), plank(5, H, ankle=(-.62, .175)), plank(18.2, H, ankle=(-.62, .175)), low(20, (-.22, .42), hand=(.3, .05)), Side(hip=(0, 1.12), arm=(168, 4), leg=(4, 8, 50))], loop=True)

# Jumps. The body leaves the ground and comes down where the next pose says
crouch = lambda x=0, **k: Side(hip=(x - .22, .56), torso=48, foot=(x, A), **{"arm": (-46, 10), **k})
air = lambda x, y, **k: Side(hip=(x, y), **{"torso": 86, "arm": (150, 10), "leg": (4, 10, 50), **k})
stand = lambda x, h=0, **k: Side(foot=(x, A + h), leg=(6, 12), torso=86, **{"arm": (10, 20), **k})
land = lambda x, h=0, **k: Side(hip=(x - .18, .62 + h), torso=58, foot=(x, A + h), **{"arm": (50, 30), **k})
move("Rocket Jump", [crouch(), air(0, 1.22, arm=(174, 4))])
move("Knee Tuck Jump", [crouch(), air(0, 1.2, leg=(112, 118), arm=(62, 70), torso=80)])
move("Double Leg Butt Kick", [crouch(), air(0, 1.18, leg=(-4, 128), arm=(40, 60))])
one_down = dict(hip=(-.06, .76), torso=70, foot=(.06, A), leg2=(40, 70), arm=(-40, 60), arm2=(40, 60))
move("Single Leg Butt Kick", [Side(**one_down), air(0, 1.18, leg=(-4, 128), leg2=(50, 70), arm=(60, 80), arm2=(-30, 80))])
move("Star Jump", [Front(hip=(0, .62), size=.8, leg=((.2, .42), (.15, A)), arm=(10, -10, .9, .9)), Front(hip=(0, 1.08), arm=(128, 132), leg=(36, 36))])
move("Split Jump", [up(), Side(hip=(0, 1.08), torso=86, leg=(52, 8, 20), leg2=(-46, 12, 40), arm=(-40, 50), arm2=(70, 40)), Side(hip=(0, .56), torso=86, foot=(.42, A), foot2=(-.42, A + .1), toes2=-50, arm=(-20, 80), arm2=(40, 80))])
lunged = lambda n, **k: Side(hip=(0, .54), torso=86, **(dict(foot=(.42, A), foot2=(-.42, A + .1), toes2=-50) if n else dict(foot2=(.42, A), foot=(-.42, A + .1), toes=-50, toes2=0)), arm=(-24, 84) if n else (44, 84), arm2=(44, 84) if n else (-24, 84))
fly = Side(hip=(0, 1.06), torso=88, leg=(6, 14, 40), leg2=(-6, 14, 40), arm=(120, 30))
move("Scissors Jump | Alternating Split Squat Jumps", [lunged(1), fly, lunged(0), fly], loop=True)
move("Standing Long Jump", [crouch(-.6), air(.0, .98, torso=62, leg=(46, 40, 20)), land(.6)])
move("Frog Hops", [Side(hip=(-.72, .36), torso=62, foot=(-.55, A + .06), toes=-28, hand=(-.3, .27)), air(0, .86, torso=60, leg=(48, 70, 20)), Side(hip=(.48, .36), torso=62, foot=(.65, A + .06), toes=-28, hand=(.9, .27))])
bound = lambda x, y, near_: Side(hip=(x, y), torso=80, **(dict(leg=(82, 74, 0), leg2=(-30, 20, 40), arm=(-50, 80), arm2=(70, 80)) if near_ else dict(leg2=(82, 74, 0), leg=(-30, 20, 40), arm2=(-50, 80), arm=(70, 80))))
move("Alternate Leg Diagonal Bound", [bound(-.4, .98, True), Side(hip=(0, .86), torso=78, leg=(16, 26), leg2=(20, 60), arm=(10, 80), arm2=(10, 80)), bound(.4, .98, False)])
skip_ = lambda near_, y: Side(hip=(0, y), torso=86, **(dict(leg=(84, 92, 0), leg2=(-4, 8, 30), arm=(-34, 84), arm2=(60, 84)) if near_ else dict(leg2=(84, 92, 0), leg=(-4, 8, 30), arm2=(-34, 84), arm=(60, 84))))
settle = Side(hip=(0, .9), torso=86, leg=(14, 28), leg2=(14, 28), arm=(10, 84))
move("Fast Skipping", [skip_(True, 1.0), settle, skip_(False, 1.0), settle], loop=True)

# Over cones and onto boxes
cone = lambda x, h=.24: still("area", .03, (x - .09, .03), (x + .09, .03), (x + .015, h), (x - .015, h))
hurdle = lambda x, h=.42: many(line((x, .02), (x, h), width=.04), line((x - .02, h), (x + .05, h), width=.06))
move("Hurdle Hops", [crouch(-.55), air(0, 1.16, leg=(84, 92, 10), torso=76), land(.55)], [], [hurdle(0)])
move("Front Cone Hops (or hurdle hops)", [crouch(-.45), air(0, 1.06, leg=(66, 80, 10), torso=78), land(.45)], [], [cone(0)])
hop1 = lambda x: Side(hip=(x - .1, .74), torso=66, foot=(x, A), leg2=(60, 96), arm=(-40, 60), arm2=(40, 60))
move("Single-Leg Hop Progression", [hop1(-.4), Side(hip=(0, 1.04), torso=78, leg=(40, 60, 20), leg2=(80, 90), arm=(70, 80), arm2=(-20, 80)), hop1(.4)], [], [cone(0)])
jump_box = lambda x0, h, w=.44: box(x0, x0 + w, h)
move("Front Box Jump | Box Jump (Multiple Response)", [crouch(-.5), air(-.1, 1.26, leg=(74, 84, 10), torso=74), land(.34, .5)], [], [jump_box(.1, .5)])
move("Quick Leap", [crouch(-.5), land(.2, .36), air(.45, 1.5), land(.95)], [], [jump_box(-.04, .36, .42)])
move("Box Skip", [Side(hip=(-.3, .8), torso=74, foot=(-.1, .4 + A), foot2=(-.62, A + .08), toes2=-40, arm=(-30, 80), arm2=(50, 80)), Side(hip=(.05, 1.42), torso=84, foot=(-.05, .45 + A + .08), toes=-40, leg2=(92, 92), arm=(60, 84), arm2=(-34, 84)), Side(hip=(.6, .82), torso=76, foot=(.72, A), leg2=(20, 60), arm=(-20, 80), arm2=(30, 80))], [], [jump_box(-.26, .4, .42)])
two_boxes = [jump_box(-.9, .36, .4), jump_box(.42, .5, .44)]
down_up = [stand(-.66, .36), land(-.02), air(.2, 1.3, leg=(70, 84, 10), torso=76), land(.66, .5)]
move("Depth Jump Leap | Linear Depth Jump", down_up, [], two_boxes)
bench_j = [pad((-.08, .4), (.16, .4))]
move("Bench Jump", [crouch(-.6), air(.02, 1.3, leg=(94, 104, 10), torso=74), land(.65)], [], bench_j)
move("Single Leg Push-off | Single-Leg Stride Jump", [Side(hip=(-.02, .84), torso=74, foot=(.24, .3 + A), foot2=(-.14, A), arm=(-40, 60), arm2=(40, 60)), Side(hip=(.14, 1.36), torso=88, foot=(.22, .3 + A + .14), toes=-45, leg2=(78, 88), arm=(140, 20))], [], [jump_box(.06, .3, .44)])
move("Bench Sprint", [Side(hip=(-.02, .84), torso=74, foot=(.24, .3 + A), foot2=(-.14, A), arm=(-40, 60), arm2=(40, 60)), Side(hip=(.05, 1.3), torso=86, leg=(26, 40, 20), leg2=(26, 40, 20), arm=(100, 30)), Side(hip=(-.02, .84), torso=74, foot2=(.24, .3 + A), foot=(-.14, A), arm=(40, 60), arm2=(-40, 60)), Side(hip=(.05, 1.3), torso=86, leg=(26, 40, 20), leg2=(26, 40, 20), arm=(100, 30))], [], [jump_box(.06, .3, .44)], loop=True)
sitb = lambda **k: Side(hip=(-.52, .5), torso=74, foot=(-.12, A), arm=(6, 10), **k)
move("Dumbbell Seated Box Jump", [sitb(), air(.2, 1.24, leg=(76, 86, 10), torso=74, arm=(8, 6)), land(.66, .42, arm=(20, 10))], [two(hammer)], [pad((-.76, .39), (-.36, .39)), jump_box(.42, .42)])

# Jumps to the side, from the front
ready = lambda x, y=.72, **k: Front(hip=(x, y), size=.9, **{"leg": ((.17, y - .3), (.15, A)), "arm": (26, -30, .8, .8), **k})
leap = lambda x, y=1.12, **k: Front(hip=(x, y), arm=(62, 80, .9, .9), leg=(12, 4, .8, .9), **k)
move("Lateral Cone Hops", [ready(-.4), leap(0), ready(.4)], [], [cone(0)])
move("Side Standing Long Jump", [ready(-.6), leap(0, 1.04), ready(.6)])
move("Lateral Box Jump", [ready(-.55), leap(-.1, 1.36), Front(hip=(.36, 1.22), size=.9, leg=((.17, .94), (.13, .45 + A)), arm=(26, -30, .8, .8))], [], [box(.1, .62, .45)])
move("Side Hop-Sprint", [ready(-.4), leap(0), ready(.4), leap(0)], [], [hurdle(0, .3)], loop=True)
one_leg = lambda x: Front(hip=(x, .84), size=.95, leg=((.12, .46), (.04, A)), leg2=((.2, .62), (.1, .3)), arm=(40, 10, .8, .8))
move("Single-Leg Lateral Hop", [one_leg(-.35), Front(hip=(0, 1.06), leg=(6, 0, .95, .9), leg2=((.2, .84), (.1, .5)), arm=(60, 40, .8, .8)), one_leg(.35)], [], [cone(0)])
bounding = lambda s: Front(hip=(s * .5, .78), lean=90 - s * -8, leg=((.1, .44), (.06, A)) if s > 0 else (-34, -52), leg2=((.1, .44), (.06, A)) if s < 0 else (-34, -52), arm=(40, 10, .8, .8))
move("Lateral Bound", [bounding(-1), Front(hip=(0, 1.0), leg=(34, 30), arm=(70, 80, .9, .9)), bounding(1)])
over_box = lambda s: Front(hip=(s * .28, .94), leg=((s * -.2 * 1.0, .72), (s * -.26, .3 + A)) if s < 0 else ((.12, .5), (.14, A)), leg2=((-s * -.2, .72), (-s * -.26, .3 + A)) if s > 0 else ((.12, .5), (.14, A)), arm=(30, -20, .85, .85))
move("Side to Side Box Shuffle | Stride Jump Crossover", [over_box(-1), Front(hip=(0, 1.34), leg=(16, 8, .8, .9), arm=(90, 100, .9, .9)), over_box(1)], [], [box(-.24, .24, .3)])
cross_ = lambda x, a, b: Front(hip=(x, .9), leg=a, leg2=b, arm=(70, 84, .9, .9))
move("Carioca Quick Step", [cross_(-.2, (14, 10), (14, 10)), cross_(0, ((-.2, .52), (-.22, A)), ((.1, .5), (-.02, A))), cross_(.2, (14, 10), (14, 10)), cross_(.4, ((-.1, .66), (-.2, .34)), ((.04, .48), (0, A)))])
chop = lambda s: Front(hip=(0, .9), leg=((.12, .82 if s else .47), (.12, .42 if s else A)), leg2=((.12, .47 if s else .82), (.12, A if s else .42)), arm=(16, -30, .9, .5) if s else (16, 160, .9, .5), arm2=(16, 160, .9, .5) if s else (16, -30, .9, .5))
move("Single-Cone Sprint Drill", [chop(1), chop(0)], [], [cone(.5)])

# Starts
line_ = [line((.32, .012), (.36, .012), width=.03)]
move("Linear 3-Part Start Technique", [Side(hip=(-.3, .62), torso=2, foot=(0, A), foot2=(-.5, A + .1), toes2=-55, hand=(.32, .05), arm2=(-60, 20)), Side(hip=(.0, .84), torso=46, foot=(-.42, A + .1), toes=-55, leg2=(84, 88), arm=(-50, 70), arm2=(70, 80)), Side(hip=(.36, .92), torso=62, leg=(80, 88), leg2=(-24, 20, 40), arm=(-40, 80), arm2=(60, 80))], [], line_)
at_wall = lambda n: Side(hip=(-.1, .84), torso=62, hand=(.55, 1.36), **(dict(foot=(-.52, A + .06), toes=-35, leg2=(88, 92)) if n else dict(foot2=(-.52, A + .06), toes2=-35, leg=(88, 92))))
move("Linear Acceleration Wall Drill", [at_wall(1), at_wall(0)], [], [wall(.62)])
half = dict(hip=(0, .5), torso=88, foot=(.42, A), foot2=(-.4, .06), toes2=186)
move("Kneeling Arm Drill", [Side(**half, arm=(-46, 88), arm2=(56, 88)), Side(**half, arm=(56, 88), arm2=(-46, 88))])

# Throws
def ball_with(*path, hold=.6, r=.12):
    return [thrown(*path, hold=hold, r=r)]


move("Medicine Ball Chest Pass", [Side(hip=(0, .84), torso=86, foot=(.26, A), foot2=(-.28, A + .04), arm=(-6, 116)), Side(hip=(.06, .84), torso=78, foot=(.26, A), foot2=(-.28, A + .04), arm=(86, 2)), Side(hip=(.06, .84), torso=78, foot=(.26, A), foot2=(-.28, A + .04), arm=(80, 6))], ball_with((1.4, 1.2), hold=.5))
move("Chest Push (single response) | Chest Push (multiple response)", [Side(hip=(-.05, .48), torso=92, foot=(-.47, .06), toes=186, arm=(-6, 116)), Side(hip=(.1, .46), torso=66, foot=(-.32, .06), toes=186, arm=(92, 2)), Side(hip=(.1, .46), torso=64, foot=(-.32, .06), toes=186, arm=(80, 10))], ball_with((1.3, .98), hold=.5))
move("Chest Push from 3 point stance", [Side(hip=(-.3, .66), torso=6, foot=(0, A), foot2=(-.42, A + .08), toes2=-45, hand=(.36, .18), arm2=(82, 4)), Side(hip=(.0, .82), torso=56, foot=(-.3, A + .08), toes=-45, foot2=(.36, A), arm=(6, 118)), Side(hip=(.14, .84), torso=62, foot=(.42, A), foot2=(-.3, A + .1), toes2=-50, arm=(100, 2)), Side(hip=(.16, .84), torso=62, foot=(.42, A), foot2=(-.3, A + .1), toes2=-50, arm=(90, 6))], ball_with((1.5, 1.2), hold=.67))
move("Chest Push with Run Release", [low(54, (-.24, .62), arm=(36, 10)), Side(hip=(.0, .84), torso=72, foot=(.3, A), foot2=(-.34, A + .08), toes2=-45, arm=(-2, 118)), Side(hip=(.1, .86), torso=70, foot=(-.3, A + .1), toes=-50, foot2=(.36, A), arm=(94, 2)), Side(hip=(.3, .92), torso=68, leg=(72, 80), leg2=(-24, 16, 40), arm=(60, 80), arm2=(-34, 80))], ball_with((1.7, 1.24), hold=.67))
bag = shape("behind", "line", .32, lambda f: [(max(hand()(f)[0], .42) + .2, 1.5), (max(hand()(f)[0], .42) + .2, .72)], layer=PROP)
rope_of = shape("behind", "line", .03, lambda f: [(.62, 2.1), (max(hand()(f)[0], .42) + .2, 1.6)], layer=PROP)
move("Heavy Bag Thrust", [Side(hip=(-.06, .82), torso=86, foot=(.22, A), foot2=(-.42, A + .04), arm=(4, 108), arm2=(-20, 60)), Side(hip=(.04, .82), torso=80, foot=(.22, A), foot2=(-.42, A + .08), toes2=-30, arm=(88, 2), arm2=(-30, 80))], [rope_of, bag], [line((.3, 2.1), (.9, 2.1))])
throw_up = [Side(hip=(0, .84), torso=100, foot=(.24, A), foot2=(-.28, A + .04), arm=(178, 60)), Side(hip=(.06, .84), torso=74, foot=(.24, A), foot2=(-.28, A + .1), toes2=-40, arm=(140, 4)), Side(hip=(.08, .82), torso=60, foot=(.24, A), foot2=(-.28, A + .1), toes2=-40, arm=(90, 8))]
move("Standing Two-Arm Overhead Throw | Catch and Overhead Throw", throw_up, ball_with((1.5, 1.5), hold=.5))
move("Overhead Slam", [Side(hip=(0, 1.0), torso=92, foot=(.03, A + .08), toes=-30, arm=(174, 10)), low(44, (-.24, .66), arm=(54, 6)), low(44, (-.24, .62), arm=(50, 10))], ball_with((.42, .13), hold=.5))
move("Backward Medicine Ball Throw", [low(48, (-.26, .6), arm=(38, 4)), up(torso=98, arm=(168, 4)), up(torso=104, arm=(172, 8))], ball_with((-1.2, 1.75), hold=.5))
move("Medicine Ball Scoop Throw", [low(48, (-.26, .56), arm=(40, 4)), air(0, 1.1, torso=98, arm=(164, 4)), air(0, 1.12, torso=100, arm=(172, 8))], ball_with((-1.2, 2.2), hold=.5))
on_back = dict(hip=(0, .11), torso=180, foot=(.42, A))
move("Supine Chest Throw", [Side(**on_back, arm=(-4, 110)), Side(**on_back, arm=(90, 2)), Side(**on_back, arm=(90, 6))], ball_with((-.5, 1.6), hold=.5))
sit_up = lambda **k: Side(hip=(0, .11), foot=(.42, A), **k)
move("Supine Two-Arm Overhead Throw", [sit_up(torso=180, arm=(176, 4)), sit_up(torso=128, curl=14, arm=(140, 4)), sit_up(torso=112, curl=16, arm=(88, 6))], ball_with((1.4, 1.1), hold=.5))
move("Supine One-Arm Overhead Throw", [sit_up(torso=180, arm=(176, 4), arm2=(20, 10)), sit_up(torso=128, curl=14, arm=(140, 4), arm2=(20, 10)), sit_up(torso=112, curl=16, arm=(88, 6), arm2=(20, 10))], ball_with((1.4, 1.1), hold=.5))
move("Return Push from Stance", [Side(hip=(-.16, .72), torso=58, foot=(.1, A), foot2=(-.4, A + .06), toes2=-35, arm=(74, 20)), Side(hip=(-.1, .76), torso=66, foot=(.1, A), foot2=(-.4, A + .06), toes2=-35, arm=(4, 118)), Side(hip=(-.02, .8), torso=68, foot=(.1, A), foot2=(-.4, A + .1), toes2=-45, arm=(96, 2)), Side(hip=(-.02, .8), torso=68, foot=(.1, A), foot2=(-.4, A + .1), toes2=-45, arm=(88, 8))], ball_with((1.4, 1.16), hold=.67))
turn_ball = shape("front", "dot", .13, lambda f: [mix(f.arms[0][2], f.arms[1][2], .5)])
square = dict(hip=(0, .9), leg=((.19, .48), (.2, A)))
move("Medicine Ball Full Twist", [swung(1, 1.14, .5, **square), Front(arm=((.24, 1.14), (.06, 1.1)), **square), swung(-1, 1.14, .5, **square)], [turn_ball])
squeeze = lambda e: Front(hip=(0, .925), arm=((.32, 1.24 + e), (.02, 1.2 + e)))
move("Isometric Chest Squeezes", [squeeze(0), squeeze(.012)])
move("Drop Push", [plank(24, (1.28, .2)), plank(10, (1.24, .045)), plank(18.2, (1.24, .045))], [], [box(1.12, 1.42, .16)])
move("Incline Push-Up Depth Jump", [plank(-9, (1.24, .045), (0, .38)), plank(3, (1.24, .045), (0, .38)), plank(9, (1.24, .17), (0, .38))], [], [box(-.26, .14, .24), box(1.12, 1.42, .13)])
move("Plyo Push-up", [plank(4, (1.28, .045)), Side(hip=(.8, .52), torso=20, foot=(0, .175), toes=-70, arm=(62, 4))])

# Sleds, ropes and heavy things
sledge = lambda x: many(line((x - .25, .06), (x + .25, .06), width=.07), line((x, .1), (x, .34), width=.13))
walk_ = lambda torso, hip, **k: [Side(hip=(0, hip), torso=torso, **k, **f) for f in (
    dict(foot=(.28, A), foot2=(-.42, A + .1), toes2=-50), dict(foot=(.0, A), leg2=(48, 70)),
    dict(foot2=(.28, A), foot=(-.42, A + .1), toes=-50, toes2=0), dict(foot2=(.0, A), leg=(48, 70)))]
prowler = many(line((.62, .06), (1.3, .06), width=.07), line((.78, .06), (.78, .95), width=.05), line((1.1, .1), (1.1, .36), width=.14))
pushing = walk_(34, .72, hand=(.76, .92))
move("Sled Push", pushing, [], [prowler], loop=True)
move("Prowler Sprint", walk_(24, .74, hand=(.76, .84)), [], [prowler], loop=True)
harness = shape("behind", "line", .03, lambda f: [(-1.1, .1), f.at(-.04, -.12)])
move("Sled Drag - Harness", walk_(64, .82, arm=(20, 80)), [harness], [sledge(-1.36)], loop=True)
crawl = lambda n: Side(hip=(-.18, .62), torso=-2, **(dict(foot=(-.1, A + .05), toes=-25, foot2=(-.62, A + .08), toes2=-50, hand=(.52, .045), hand2=(.3, .045)) if n else dict(foot2=(-.1, A + .05), toes2=-25, foot=(-.62, A + .08), toes=-50, hand2=(.52, .045), hand=(.3, .045))))
move("Bear Crawl Sled Drags", [crawl(1), crawl(0)], [shape("behind", "line", .03, lambda f: [(-1.1, .1), f.hip])], [sledge(-1.36)])
backwards = [Side(hip=(-.2, .7), torso=104, arm=(66, 2), **f) for f in (dict(foot=(.24, A), foot2=(-.22, A)), dict(foot2=(.24, A), foot=(-.22, A)))]
move("Backward Drag", backwards, [shape("front", "line", .03, lambda f: [(1.02, .1), hand()(f)])], [sledge(1.26)])
move("Sled Overhead Backward Walk", [Side(hip=(-.04, .86), torso=94, arm=(170, 2), **f) for f in (dict(foot=(.24, A), foot2=(-.24, A + .03)), dict(foot2=(.24, A), foot=(-.24, A + .03)))], [shape("front", "line", .03, lambda f: [(1.02, .1), hand()(f)])], [sledge(1.26)])
waves = [low(66, (-.2, .62), arm=(70, 20), arm2=(28, 20)), low(66, (-.2, .62), arm=(28, 20), arm2=(70, 20))]


def wave(d, now):
    n = max(len(d.frames) - 1, 1)
    for k, stage in ((1, "far"), (0, "front")):
        if now == stage:
            def points(f, i, k=k):
                h = hand(k)(f)
                turn = i / n * 180 + k * 180
                return [plus(mix(h, (1.7, .03), j / 8), (0, .16 * math.sin(math.radians(turn + j * 70)) * math.sin(math.pi * j / 8))) for j in range(9)]
            d.add(GEAR, "line", .045, "", points)


move("Battling Ropes", waves, [wave])
hammer_up = Side(hip=(-.04, .86), torso=94, foot=(.2, A), foot2=(-.26, A + .04), toes2=-15, arm=(150, 60))
hammer_down = Side(hip=(-.16, .72), torso=50, foot=(.2, A), foot2=(-.26, A + .04), toes2=-15, arm=(62, 4))
sledgehammer = many(shape("front", "line", .035, lambda f: [hand()(f), plus(hand()(f), tuple(c * .5 for c in fore(f)))]), shape("front", "line", .11, lambda f: [plus(hand()(f), (fore(f)[0] * .5 - fore(f)[1] * s, fore(f)[1] * .5 + fore(f)[0] * s)) for s in (-.07, .07)]))
tyre = many(still("line", .3, (.66, .17), (1.2, .17)), still("line", .06, (.62, .17), (1.24, .17), layer="gap"))
move("Sledgehammer Swings", [hammer_up, hammer_down], [sledgehammer], [tyre])
stone_low = Side(hip=(-.3, .56), torso=30, foot=(0, A), hand=(.16, .26))
stone_lap = Side(hip=(-.3, .5), torso=66, foot=(0, A), arm=(40, 40))
stone_high = Side(hip=(.02, .92), torso=96, foot=(0, A), leg2=None, arm=(56, 50))
stone = shape("middle", "dot", .2, lambda f: [plus(hand()(f), (.02 - .06 * fore(f)[1], .02))])
to_platform = Side(hip=(.04, .9), torso=78, foot=(0, A), arm=(80, 14))
shelf = [box(.52, .95, .95)]
move("Atlas Stones", [stone_low, stone_lap, stone_high, to_platform], [stone], shelf)
move("Atlas Stone Trainer", [stone_low, stone_lap, stone_high], [many(stone, shape("front", "dot", .04, lambda f: [plus(hand()(f), (.02 - .06 * fore(f)[1], .02))]))])
keg = shape("middle", "line", .3, lambda f: [plus(hand()(f), (.02, -.08)), plus(hand()(f), (.02, .16))])
move("Keg Load", [Side(hip=(-.3, .58), torso=34, foot=(0, A), hand=(.16, .3)), stone_high, to_platform], [keg], shelf)
sand = shape("middle", "line", .24, lambda f: [plus(hand()(f), (-.1, .04)), plus(hand()(f), (.14, .04))])
move("Sandbag Load", [Side(hip=(-.3, .56), torso=32, foot=(0, A), hand=(.16, .25)), stone_high, to_platform], [sand], [box(.52, .95, .8)])


def flipping(d, now):
    """A tyre that comes up from flat until it stands."""
    if now != "behind":
        return
    def ends(f, i):
        h = hand()(f)
        a = math.degrees(math.atan2(h[1] - .12, h[0] - 1.25))
        return [(1.25, .14), plus((1.25, .14), way(a, 1.02))]
    d.add(PROP, "line", .27, "", ends)
    d.add("gap", "line", .05, "", ends)


move("Tire Flip", [Side(hip=(-.32, .52), torso=24, foot=(-.1, A), hand=(.24, .16)), Side(hip=(0, .74), torso=52, foot=(-.12, A), foot2=(.2, A), hand=(.52, .84)), Side(hip=(.42, .84), torso=72, foot=(.1, A + .06), toes=-35, foot2=(.62, A), hand=(1.0, 1.2))], [flipping])
steps_ = many(box(.36, .8, .3), box(.8, 1.24, .6))
weight = shape("front", "line", .26, lambda f: [plus(hand()(f), (0, -.14)), plus(hand()(f), (0, -.26))])
move("Power Stairs", [Side(hip=(-.24, .6), torso=60, foot=(-.06, A), arm=(26, 4)), Side(hip=(.0, .92), torso=92, foot=(-.06, A), arm=(24, 4)), Side(hip=(.16, 1.02), torso=84, foot=(-.06, A + .1), toes=-35, foot2=(.5, .3 + A), arm=(36, 4))], [weight], [steps_])
carry = lambda gear, torso=88, props=(), **k: (walk_(torso, .84, **{"arm": (4, 2), **k}), gear, props)
heavy = many(*[many(shape("far" if n else "front", "line", .09, lambda f, n=n: [plus(hand(n)(f), (-.26, -.1)), plus(hand(n)(f), (.26, -.1))]), shape("far" if n else "front", "line", .035, lambda f, n=n: [plus(hand(n)(f), (-.09, 0)), plus(hand(n)(f), (.09, 0))])) for n in (1, 0)])
poses, gear_, props_ = carry([heavy])
move("Farmer's Walk", poses, gear_, props_, loop=True)
rickshaw = many(shape("front", "line", .05, lambda f: [plus(hand()(f), (-.62, 0)), plus(hand()(f), (.62, 0))]), *[shape("front", "ring", .17, lambda f, s=s: [plus(hand()(f), (s, 0))]) for s in (-.56, .56)])
poses, gear_, props_ = carry([rickshaw])
move("Rickshaw Carry", poses, gear_, props_, loop=True)
yoke = many(shape("front", "line", .05, lambda f: [f.at(-.07, .03), (f.at(-.07, .03)[0], .26)]), shape("front", "line", .05, lambda f: [(f.at(-.07, .03)[0] - .34, .26), (f.at(-.07, .03)[0] + .34, .26)]), shape("front", "ring", .15, lambda f: [(f.at(-.07, .03)[0], .42)]), shape("front", "dot", .06, lambda f: [f.at(-.07, .03)]))
poses, gear_, props_ = carry([yoke], 82, arm=(34, 128))
move("Yoke Walk", poses, gear_, props_, loop=True)
conan = many(shape("front", "line", .05, lambda f: [plus(f.arms[0]["joints"][1], (.04, .05)), plus(f.arms[0]["joints"][1], (1.0, .05))]), shape("front", "ring", .18, lambda f: [plus(f.arms[0]["joints"][1], (.86, .05))]), shape("behind", "line", .03, lambda f: [plus(f.arms[0]["joints"][1], (1.0, .05)), (f.arms[0]["joints"][1][0] + 1.0, .03)]))
poses, gear_, props_ = carry([conan], 92, arm=(24, 104))
move("Conan's Wheel", poses, gear_, props_, loop=True)
log = many(shape("front", "dot", .15, lambda f: [hand()(f)]), shape("front", "dot", .05, lambda f: [hand()(f)], layer="gap"))
move("Log Lift", [Side(hip=(-.32, .56), torso=34, foot=(0, A), hand=(.12, .28)), low(80, (-.16, .62), arm=(30, 122)), up(arm=(30, 136)), up(arm=(172, 4))], [log])
big = many(shape("front", "line", .05, lambda f: [f.arms[0][2], plus(f.arms[0][2], (0, 0.001))]), *[shape("front", "dot", .12, lambda f, s=s: [plus(f.arms[0][2], (s, 0))]) for s in (-.18, .18)], shape("front", "line", .06, lambda f: [plus(f.arms[0][2], (-.18, 0)), plus(f.arms[0][2], (.18, 0))]))
rest = (30, -28, .9, .9)
move("Circus Bell", [Front(hip=(0, .56), size=.7, leg=((.3, .42), (.24, A)), arm=((.16, .5), (.06, .26))), Front(hip=(0, .84), leg=((.18, .47), (.16, A)), arm=(32, 172, .9, .95), arm2=rest), front(arm=(170, 178), arm2=rest)], [big])
sticks = many(*[shape("front", "line", .035, lambda f, n=n: [f.arms[n][2], plus(f.arms[n][2], (0, -.3))]) for n in (0, 1)], *[shape("front", "line", .11, lambda f, n=n: [plus(f.arms[n][2], (-.06, -.32)), plus(f.arms[n][2], (.06, -.32))]) for n in (0, 1)])
move("Crucifix", [front(arm=(90, 90)), front(arm=(87, 88))], [sticks])


# How fast it goes
tempo("Running, Outdoor | Running, Treadmill | Jogging, Treadmill | Assault Runner | Trail Running/Walking | Shuttle Runs | Moving Claw Series", .17)
tempo("Sprints | Hill Sprints | Butt Kicks | High Knees | Prowler Sprint", .14)
tempo("Walking, Outdoor | Walking, Treadmill | Rucking | Hiking | Farmer's Walk | Rickshaw Carry | Yoke Walk | Conan's Wheel | Sled Drag - Harness", .27)
tempo("Skating | Aqua Jogging | Sled Push | Fast Skipping", .3)
tempo("Bicycling | Bicycling, Stationary | Fan Bike | Recumbent Bike | Elliptical Trainer", .2)
tempo("Stairmaster | Step Mill", .5, rest=.1)
tempo("Rowing, Stationary | Rowing, On Water", .5, rest=.2)
tempo("Swimming, Freestyle | Swimming, Backstroke | Swimming, Butterfly", .4)
tempo("Swimming, Breaststroke", .4, rest=.3, once=True)
tempo("Kickboard Swimming | Battling Ropes", .3, rest=0)
tempo("Jumping Jacks | Star Jump", .4, rest=.1)
tempo("Rope Jumping", .12)
tempo("Shadow Boxing | Single-Cone Sprint Drill | Linear Acceleration Wall Drill | Kneeling Arm Drill", .3, rest=.05)
tempo("Burpees", .42)
tempo("Rocket Jump | Knee Tuck Jump | Double Leg Butt Kick | Single Leg Butt Kick | Single Leg Push-off | Plyo Push-up | Drop Push", .42, rest=.12)
tempo("Scissors Jump | Alternating Split Squat Jumps | Bench Sprint | Side Hop-Sprint", .38)
tempo("Lateral Cone Hops | Side Standing Long Jump | Single-Leg Lateral Hop | Lateral Bound | Side to Side Box Shuffle | Medicine Ball Full Twist", .38, rest=.15)
tempo("Split Jump | Standing Long Jump | Frog Hops | Alternate Leg Diagonal Bound | Hurdle Hops | Front Cone Hops (or hurdle hops) | Single-Leg Hop Progression | Front Box Jump | Quick Leap | Box Skip | Depth Jump Leap | Bench Jump | Dumbbell Seated Box Jump | Lateral Box Jump | Carioca Quick Step | Linear 3-Part Start Technique | Incline Push-Up Depth Jump", .42, rest=.35, once=True)
tempo("Medicine Ball Chest Pass | Chest Push (single response) | Chest Push from 3 point stance | Chest Push with Run Release | Standing Two-Arm Overhead Throw | Overhead Slam | Backward Medicine Ball Throw | Medicine Ball Scoop Throw | Supine Chest Throw | Supine Two-Arm Overhead Throw | Supine One-Arm Overhead Throw | Return Push from Stance", .42, rest=.4, once=True)
tempo("Heavy Bag Thrust | Sledgehammer Swings", .4, rest=.2)
tempo("Atlas Stones | Atlas Stone Trainer | Keg Load | Sandbag Load | Tire Flip | Power Stairs", .75, rest=.5, once=True)
tempo("Bear Crawl Sled Drags | Backward Drag | Sled Overhead Backward Walk", .4, rest=.05)
