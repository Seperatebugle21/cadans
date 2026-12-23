"""Presses, push-ups, dips and presses over the head that we added ourselves."""
import math

from figure import ANKLE as A, Front, Side, mix, plus, way
from gear import *
from stances import *
from moves_push import *  # after the general ones, because some names mean something else there
from register import like, own, tempo

one_free, other = dict(arm2=(20, 8)), lambda who, a, b, **k: [who(arm=a["arm"], arm2=b["arm"], **k), who(arm=b["arm"], arm2=a["arm"], **k)]
TIGHT = dict(arm=(-2, 130))
SLIM = dict(arm=(-34, 112))

# On a bench with a barbell
own("bb ph i ch tr,sh", "Paused Barbell Bench Press", press(), B, rack)
tempo("Paused Barbell Bench Press", .85, rest=1.1)
own("bb ph a ch tr,sh", "Larsen Press", [flat(foot=None, leg=(0, 4), **LOWERED), flat(foot=None, leg=(0, 4), **PRESSED)], B, rack)
own("bb ph i ch tr,sh", "Feet-Up Bench Press", [flat(foot=None, leg=(88, 92), **LOWERED), flat(foot=None, leg=(88, 92), **PRESSED)], B, rack)
own("bb ph a ch tr,sh", "Spoto Press", press(dict(arm=(-26, 118))), B, rack)
own("bb ph i tr ch,sh", "Swiss Bar Bench Press", press(CLOSE), [barbell(.15)], rack)
own("bb ph i ch sh,tr", "Close-Grip Incline Barbell Bench Press | Reverse-Grip Incline Barbell Bench Press", [incline(**TIGHT), incline(**UPWARD)], B, hill)
like("bb ph i ch sh,tr", "Wide-Grip Incline Barbell Bench Press", "Barbell Incline Bench Press - Medium Grip")
own("bb ph i ch sh,tr", "Incline Bench Press with Chains", rise, [barbell(), chain(hand())], hill)
own("bb ph i ch sh,tr", "Incline Bench Press with Bands", rise, [barbell(), band(-.45, .03)], hill)
own("bb ph i tr ch,sh", "Close-Grip Decline Barbell Bench Press", [decline(**SLIM), decline(**RAISED)], B, [down_bench])
own("bb ph i ch sh,tr", "Incline Swiss Bar Press", [incline(**TIGHT), incline(**UPWARD)], [barbell(.14)], hill)
own("mc ph b tr ch,sh", "Smith Machine Close-Grip Incline Press", [incline(**TIGHT), incline(arm=(110.6, 0))], B, [*hill, post(-.218, 1.8, .035)])
own("mc ph i ch tr,sh", "Smith Machine Floor Press", [lying(**floor_low), lying(arm=(67, 0))], B, [post(-.27, 1.6, .035)])
own("mc ph i tr ch,sh", "Smith Machine JM Press", press(dict(arm=(32, 122)), dict(arm=(67.6, 0))), B, smith)
own("bb ph i tr ch,sh", "Close-Grip Floor Press", [lying(arm=(-2, 108)), lying(**PRESSED)], B)
own("bb ph i ch gl,tr", "Glute Bridge Floor Press", [bridge(arm=(-6, 100)), bridge(arm=(62, 2))], B)
own("bb ph i ch tr,sh", "EZ-Bar Floor Press", [lying(arm=(-2, 100)), lying(**PRESSED)], [barbell(.13)])

# On a bench with dumbbells and kettlebells
benches = {"": (flat, LOWERED, PRESSED, CLOSE, rack), "Incline ": (incline, INCLINED, UPWARD, TIGHT, hill), "Decline ": (decline, SUNK, RAISED, SLIM, [down_bench])}
for name, (who, down, top, near_, props) in benches.items():
    more = "ch,sh tr" if name == "Incline " else "ch tr,sh"
    own(f"db ph b {more}", f"Alternating {name}Dumbbell Bench Press", other(who, down, top), [two(dumbbell)], props)
    own(f"db ph i {more}", f"Reverse-Grip {name}Dumbbell Bench Press", [who(**near_), who(**top)], [two(dumbbell)], props)
    own(f"db ph b {more}", f"{name}Dumbbell Squeeze Press", [who(**near_), who(**top)], [shape("front", "line", .2, lambda f: [plus(hand()(f), (-.03, 0)), plus(hand()(f), (.03, 0))]), shape("front", "line", .025, lambda f: [plus(hand()(f), (0, -.1)), plus(hand()(f), (0, .1))], layer="gap")], props)
    own(f"kb ph i {more}", f"{name}Kettlebell Bench Press", [who(**down), who(**top)], [two(kettlebell, to=wrist_back)], props)
    if name:
        own(f"db ph i {more}", f"One-Arm {name}Dumbbell Bench Press", [who(**down, **one_free), who(**top, **one_free)], [dumbbell()], props)
        own(f"bd ph b {more}", f"{name}Band Press", [who(**down), who(**top)], [band(-.42, .03), roller(hand(), .04, layer=GEAR)], props)
own("db ph i ch tr,sh", "Decline Dumbbell Bench Press with Neutral Grip", [decline(**SLIM), decline(**RAISED)], [two(hammer)], [down_bench])
own("kb ph i ch tr,sh", "One-Arm Kettlebell Bench Press", [flat(**LOWERED, **one_free), flat(**PRESSED, **one_free)], [kettlebell(0, wrist_back)], rack)
own("kb ph i ch tr,sh", "Alternating Kettlebell Bench Press", other(flat, LOWERED, PRESSED), [two(kettlebell, to=wrist_back)], rack)
own("db ph i tr ch,sh", "Dumbbell JM Press", press(dict(arm=(32, 122))), [two(hammer)], rack)
own("db ph i ch la,tr", "Dumbbell Pullover to Press", [flat(arm=(184, 12)), flat(arm=(-38, 131)), flat(**PRESSED)], [two(hammer)], rack)

# On the ground and on a ball
own("db ph b ch tr,sh", "Dumbbell Floor Press with Neutral Grip", [lying(arm=(-2, 104)), lying(**PRESSED)], [two(hammer)])
own("db ph b ch tr,sh", "One-Arm Dumbbell Floor Press", [lying(**floor_low, arm2=(25, 5)), lying(**PRESSED, arm2=(25, 5))], [dumbbell()])
own("db ph b ch tr,sh", "Alternating Dumbbell Floor Press", other(lying, floor_low, PRESSED), [two(dumbbell)])
own("db ph i ch gl,tr", "Dumbbell Glute Bridge Floor Press", [bridge(arm=(-6, 100)), bridge(arm=(62, 2))], [two(dumbbell)])
own("kb ph i ch tr,sh", "Double Kettlebell Floor Press", [lying(**floor_low), lying(**PRESSED)], [two(kettlebell, to=wrist_back)])
own("kb ph a ch fo,tr", "Bottoms-Up Kettlebell Floor Press", [lying(**floor_low, arm2=(25, 5)), lying(**PRESSED, arm2=(25, 5))], [kettlebell(0, "arm")])
own("bd ph b ch tr,sh", "Band Floor Press", [lying(**floor_low), lying(**PRESSED)], [band(-.44, .03), roller(hand(), .04, layer=GEAR)])
own("ot ph b ch tr,sh", "Sandbag Floor Press", [lying(**floor_low), lying(**PRESSED)], [sandbag()])
own("ot ph b ch tr,sh", "Plate Floor Press", [lying(arm=(-2, 108)), lying(**PRESSED)], [disc(.16)])
own("ot ph b ch tr,sh", "Medicine Ball Floor Press", [lying(arm=(-2, 108)), lying(**PRESSED)], [med_ball()])
own("bb ph i ch tr,sh", "Landmine Floor Press", [lying(**floor_low, arm2=(25, 5)), lying(arm=(84, 2), arm2=(25, 5))], [many(shape("front", "line", .035, lambda f: [(-1.5, .05), hand()(f)]), plates(hand(), .14))])
ball_press = [on_ball(**LOWERED), on_ball(**PRESSED)]
own("db ph i ch tr,ab", "Dumbbell Bench Press on Stability Ball", ball_press, [two(dumbbell)], [big_ball])
own("db ph i ch tr,ab", "One-Arm Dumbbell Press on Stability Ball", [on_ball(**LOWERED, **one_free), on_ball(**PRESSED, **one_free)], [dumbbell()], [big_ball])
own("db ph i ch tr,ab", "Alternating Dumbbell Press on Stability Ball", other(on_ball, LOWERED, PRESSED), [two(dumbbell)], [big_ball])
own("bb ph i ch tr,ab", "Barbell Bench Press on Stability Ball", ball_press, B, [big_ball])
own("db ph i ch sh,ab", "Incline Dumbbell Press on Stability Ball", [Side(hip=(.1, .4), torso=142, foot=(.52, A), **INCLINED), Side(hip=(.1, .4), torso=142, foot=(.52, A), **UPWARD)], [two(dumbbell)], [dot(-.28, .24, .24)])

# Cables and bands
free_arm = dict(arm2=(10, 30))
stood = dict(low=dict(arm=(-12, 104)), mid=dict(arm=(90, 4)), up_=dict(arm=(124, 4)), down_=dict(arm=(58, 4)))
own("cb ph b ch tr,sh", "Flat Bench Cable Press", press(), [rope(-1.0, .12)], rack)
own("cb ph b ch tr,sh", "One-Arm Standing Cable Chest Press", [Side(**split_, **stood["low"], **free_arm), Side(**split_, **stood["mid"], **free_arm)], [rope(-.8, 1.2)])
own("cb ph b ch tr,sh", "Alternating Standing Cable Chest Press", other(lambda **k: Side(**split_, **k), stood["low"], stood["mid"]), [rope(-.8, 1.2), rope(-.8, 1.2, 1, tower=False, stage="far")])
own("cb ph b ch tr,sh", "High-to-Low Cable Chest Press", [Side(**split_, **stood["low"]), Side(**split_, **stood["down_"])], [rope(-.8, 1.85)])
own("cb ph b ch sh,tr", "Low-to-High Cable Chest Press", [Side(**split_, **stood["low"]), Side(**split_, **stood["up_"])], [rope(-.8, .25)])
own("cb ph b ch tr,ab", "Half-Kneeling Cable Chest Press", [half_kneel(**stood["low"], **free_arm), half_kneel(**stood["mid"], **free_arm)], [rope(-.85, .85)])
own("cb ph b ch tr,ab", "Tall-Kneeling Cable Chest Press", [kneel(**stood["low"]), kneel(**stood["mid"])], [rope(-.85, .85)])
own("cb ph b ch tr,sh", "Seated One-Arm Cable Chest Press", [sit(**lean, arm=(-6, 100), **free_arm), sit(**lean, arm=(88, 4), **free_arm)], [rope(-.62, 1.12)], chair)
band_post = [post(-.82, 1.95)]
own("bd ph b ch tr,sh", "One-Arm Band Chest Press", [Side(**split_, **stood["low"], **free_arm), Side(**split_, **stood["mid"], **free_arm)], [band(-.8, 1.2)], band_post)
own("bd ph b ch tr,sh", "Alternating Band Chest Press", other(lambda **k: Side(**split_, **k), stood["low"], stood["mid"]), [band(-.8, 1.2), band(-.8, 1.2, 1, stage="far")], band_post)
own("bd ph b ch sh,tr", "Band Incline Chest Press", [Side(**split_, **stood["low"]), Side(**split_, **stood["up_"])], [band(-.8, .3)], band_post)
own("bd ph b ch tr,sh", "Band Decline Chest Press", [Side(**split_, **stood["low"]), Side(**split_, **stood["down_"])], [band(-.8, 1.8)], band_post)
own("bd ph b ch tr,sh", "Seated Band Chest Press", [long_sit(arm=(-12, 104)), long_sit(arm=(88, 4))], [band(-.75, .62)], [post(-.77, 1.0)])
own("bd ph b ch tr,ab", "Kneeling Band Chest Press", [kneel(**stood["low"]), kneel(**stood["mid"])], [band(-.8, .9)], [post(-.82, 1.3)])
own("mc ph b ch tr,sh", "One-Arm Machine Chest Press", [sit(**lean, arm=(-6, 100), arm2=(20, 30)), sit(**lean, arm=(88, 4), arm2=(20, 30))], [handles((.12, 1.72))], [*chair, line((-.25, 1.2), (.12, 1.72), width=.05)])
own("mc ph b ch tr,sh", "Alternating Machine Chest Press", other(lambda **k: sit(**lean, **k), dict(arm=(-6, 100)), dict(arm=(88, 4))), [handles((.12, 1.72)), lever((.12, 1.72), hand(1), .045, "far")], [*chair, line((-.25, 1.2), (.12, 1.72), width=.05)])
own("mc ph b tr ch,sh", "Close-Grip Machine Chest Press", [sit(**lean, arm=(-2, 118)), sit(**lean, arm=(86, 4))], [handles((.12, 1.72))], [*chair, line((-.25, 1.2), (.12, 1.72), width=.05)])

# One end of a bar on the ground
jam = many(shape("front", "line", .04, lambda f: [(1.35, .05), plus(hand()(f), (-.1, .06))]), shape("front", "ring", .15, lambda f: [plus(hand()(f), (.06, -.04))]))
own("bb ph b sh ch,tr", "Half-Kneeling Landmine Press", [half_kneel(80, arm=(6, 132), arm2=(-10, 40)), half_kneel(80, arm=(132, 4), arm2=(-10, 40))], [jam])
own("bb ph b sh ch,tr", "Tall-Kneeling Landmine Press", [kneel(82, arm=(6, 132)), kneel(82, arm=(132, 4))], [jam])
own("bb ph b sh ch,tr", "Seated Landmine Press", [sit(torso=88, arm=(6, 132)), sit(torso=88, arm=(128, 4))], [jam], [stool])
jammed = lambda **k: Side(hip=(-.06, .84), torso=78, foot=(.2, A), foot2=(-.34, A + .06), toes2=-35, **k)
own("bb ph i sh ch,tr", "Landmine Push Press", [jammed(arm=(4, 124)), Side(hip=(-.1, .74), torso=78, foot=(.2, A), foot2=(-.34, A + .06), toes2=-35, arm=(4, 124)), jammed(arm=(128, 4))], [jam])
own("bb ph i ch sh", "Landmine Chest Squeeze Press", [jammed(arm=(28, 118)), jammed(arm=(106, 4))], [jam])
own("bb ph a sh qu,tr", "Landmine Split Jerk", [jammed(arm=(4, 124)), Side(hip=(-.1, .74), torso=78, foot=(.2, A), foot2=(-.3, A + .06), toes2=-35, arm=(4, 124)), Side(hip=(0, .64), torso=80, foot=(.42, A), foot2=(-.42, A + .09), toes2=-45, arm=(130, 4))], [jam])
own("ot ph b ch sh", "Standing Plate Press-Out", [up(arm=(14, 118)), up(arm=(88, 4))], [flat_plate(half=.15, width=.06)])
own("ot ph b ch sh,tr", "Medicine Ball Press-Out", [up(arm=(2, 120)), up(arm=(88, 4))], [med_ball()])

# Push-ups from the side
own("bw ph b ch tr,sh", "Knee Push-Up", [Side(hip=plus((0, .07), way(t, .42)), torso=t, leg=(0, t + 34, 10), hand=(.77, .045)) for t in (8, 35)])
own("bw ph b tr ch,sh", "Close-Grip Knee Push-Up", [Side(hip=plus((0, .07), way(t, .42)), torso=t, leg=(0, t + 34, 10), hand=(.68, .045)) for t in (9, 35)])
own("bw ph b ch tr,sh", "Wall Push-Up", [plank(66, (.84, 1.2), (0, .09), toes=0), plank(74, (.84, 1.2), (0, .09), toes=0)], [], [wall(.88)])
spider = dict(foot=None, foot2=(0, .175), toes2=-70)
own("bw ph i ch tr,ab", "Spiderman Push-Up", [plank(18.2, H), plank(5, H, leg=(140, 146), **spider), plank(18.2, H)])
own("bw ph i ch tr,ab", "Push-Up with Knee Tuck", [plank(4, H), plank(18.2, H), plank(18.2, H, leg=(122, 134), **spider)])
own("bw ph i ch tr,sh", "Push-Up with Shoulder Tap", [plank(4, H), plank(18.2, H), plank(18.2, H, arm2=(46, 138))])
own("bw ph i ch gl,tr", "One-Leg Push-Up", [plank(4, H, leg=(-14, 4, 40), **spider), plank(18.2, H, leg=(-14, 4, 40), **spider)])
own("bw ph a sh ch,tr", "Pseudo Planche Push-Up", [plank(5, (1.0, .045)), plank(18.2, (1.0, .045))])
own("bw ph i ch sh,tr", "Hindu Push-Up", [Side(hip=(.5, .86), torso=-44, foot=(0, .16), toes=-55, hand=(1.16, .045)), plank(3, (1.16, .045)), Side(hip=(.8, .2), torso=52, foot=(0, .1), toes=-80, hand=(1.16, .045))])
own("bw ph i ch sh,tr", "Dive Bomber Push-Up", [Side(hip=(.5, .86), torso=-44, foot=(0, .16), toes=-55, hand=(1.16, .045)), plank(3, (1.16, .045)), Side(hip=(.8, .2), torso=52, foot=(0, .1), toes=-80, hand=(1.16, .045)), plank(3, (1.16, .045))], loop=True)
own("bw ph i ch sh,tr", "Push-Up to Downward Dog", [plank(4, H), plank(18.2, H), Side(hip=(.56, .84), torso=-42, foot=(0, .16), toes=-55, hand=(1.28, .045))])
grips = [box(1.14, 1.38, .15, "front")]
own("bw ph i ch tr,sh", "Deficit Push-Up", [plank(7, (1.26, .19)), plank(24, (1.26, .19))], [], grips)
back_plate = shape("front", "line", .06, lambda f: [f.at(-.15, -.02), f.at(-.15, -.34)])
own("bw ph i ch tr,sh", "Weighted Push-Up", [down_, high], [back_plate])
own("bd ph i ch tr,sh", "Band Push-Up", [down_, high], [between_places(hand(), lambda f: f.at(-.12, -.04)), between_places(lambda f: f.at(-.12, -.04), lambda f: f.at(-.12, -.2), .045)])
own("bw ph b ch tr,sh", "Hand Release Push-Up", [plank(18.2, H), Side(hip=(.846, .13), torso=2, foot=(0, .1), toes=-80, hand=(1.24, .045)), Side(hip=(.846, .13), torso=2, foot=(0, .1), toes=-80, hand=(1.22, .24))])
own("bw ph a fo ch,tr", "Knuckle Push-Up | Fingertip Push-Up", [plank(6, (1.28, .1)), plank(20, (1.28, .1))])
own("bw ph i ch tr,sh 20", "Push-Up Hold", [plank(18.2, H), plank(17.4, H)])
own("bw ph i ch tr,sh 15", "Low Push-Up Hold", [plank(7, H), plank(8, H)])
own("bw ph b ch tr,sh", "Negative Push-Up", [high, down_])
tempo("Negative Push-Up", 2.4, rest=.3)
own("ot ph i tr ch,sh", "Medicine Ball Push-Up", [plank(12, (1.24, .3)), plank(28, (1.24, .3))], [], [dot(1.26, .14, .14)])
own("ot ph i ch tr,ab", "Stability Ball Push-Up", [plank(27, (1.02, .56)), plank(41, (1.02, .56))], [], [dot(1.08, .27, .27)])
own("ot ph i ch tr,ab", "Bosu Ball Push-Up", [plank(9, (1.24, .24)), plank(25, (1.24, .24))], [], [still("area", .05, (1.04, .2), (1.46, .2), (1.38, .06), (1.12, .06))])
hung_ = lambda t, hand, ankle=(0, .175): plank(t, hand, ankle)
ring_bits = many(shape("front", "line", .03, lambda f: [(1.2, 1.9), hand()(f)]), shape("front", "ring", .08, lambda f: [plus(hand()(f), (0, -.02))]))
ring_beam = [line((.95, 1.9), (1.45, 1.9))]
own("ot ph a ch tr,ab", "Ring Push-Up", [plank(9, (1.26, .24)), plank(25, (1.26, .24))], [ring_bits], ring_beam)
own("ot ph a ch tr,ab", "Ring Push-Up with Feet Elevated", [plank(-10, (1.22, .22), lifted), plank(6, (1.22, .22), lifted)], [ring_bits], [*ring_beam, box(-.26, .16, .42)])
own("ot ph i ch tr,ab", "Suspended Push-Up with Knee Tuck", [plank(0, H, (0, .42), toes=-95), plank(8, H, (0, .42), toes=-95), Side(hip=(.82, .58), torso=-9, foot=(.5, .42), toes=-95, hand=H)], [foot_straps(-.1)], [line((-.4, 1.7), (.2, 1.7))])
own("bw ph a ch tr,sh", "Clapping Push-Up", [plank(4, H), Side(hip=(.8, .54), torso=20, foot=(0, .175), toes=-70, arm=(72, 14))])
tempo("Clapping Push-Up", .45, rest=.1)
own("bw ph a tr ch,sh", "Sphinx Push-Up", [Side(hip=plus((0, .175), way(5, .846)), torso=5, foot=(0, .175), toes=-70, hand=(1.52, .045)), plank(16, (1.52, .045))])
own("bw ph a tr sh,ch", "Tiger Bend Push-Up", [plank(4, H), plank(12, (1.34, .045)), plank(18.2, H)])
own("bw ph i ch tr,ab", "Plank to Push-Up", [Side(hip=plus((0, .175), way(9.5, .846)), torso=9.5, foot=(0, .175), toes=-70, arm=(80, 90)), plank(14, H, arm2=None, hand2=(1.55, .045)), plank(18.2, H)])
own("db ph i ch ub,tr", "Push-Up to Renegade Row", [plank(8, (1.28, .2)), plank(23, (1.28, .2)), plank(23, (1.28, .2), hand2=None, arm2=(-34, 104))], [shape("front", "dot", .09, lambda f: [(1.28, .1)]), hammer(1)])
own("bw ph i sh tr,ch", "Elevated Pike Push-Up", [Side(hip=(.72, .92), torso=-62, foot=(0, .56), toes=-70, hand=(.86, .045)), Side(hip=(.62, 1.14), torso=-80, foot=(0, .56), toes=-70, hand=(.78, .045))], [], [box(-.28, .14, .42)])
own("bw ph i ch tr,ab", "Push-Up Jack", [Front(hip=(0, .46), size=.36, leg=((.1, .36), (.12, .16)), arm=((.3, .34), (.3, .05))), Front(hip=(0, .26), size=.36, leg=((.24, .2), (.44, .12)), arm=((.4, .26), (.3, .05)))])
own("bw ph i ch ab,tr", "Scapular Push-Up", [plank(15.6, H), plank(19.6, H)])

# Push-ups from the front
def low_front(h, x=0, hands=(.3, .3), out=.1, lift=0):
    """Somebody who leans on the hands, seen from the head. [hands] are how far each hand is from the middle."""
    f = Front(hip=(x, h), size=.36, leg=((.1, h - .1), (.12, .16)))
    arms = []
    for i, side in enumerate((1, -1)):
        target = (side * hands[i], .05 + lift)
        start = f.arms[i][0]
        away = math.dist(start, target)
        bend = math.sqrt(max(.295 ** 2 - (min(away, .588) / 2) ** 2, 0))
        middle = mix(start, target, .5)
        x_, y_ = (target[1] - start[1]) / away, -(target[0] - start[0]) / away
        s = 1 if x_ * side > 0 else -1
        elbow = middle[0] + s * x_ * bend, max(middle[1] + s * y_ * bend, .08)
        arms.append(((side * (elbow[0] - x), elbow[1]), (side * (target[0] - x), target[1])))
    return Front(hip=(x, h), size=.36, leg=((.1, h - .1), (.12, .16)), arm=arms[0], arm2=arms[1])



own("bw ph i tr ch,sh", "Diamond Push-Up", [low_front(.24, hands=(.05, .05)), low_front(.46, hands=(.05, .05))])
own("bw ph b tr ch,sh", "Kneeling Diamond Push-Up", [low_front(.22, hands=(.06, .06)), low_front(.42, hands=(.06, .06))])
own("bw ph a ch tr,sh", "Archer Push-Up", [low_front(.44, hands=(.5, .5)), low_front(.22, .24, (.5, .5)), low_front(.44, hands=(.5, .5)), low_front(.22, -.24, (.5, .5))], loop=True)
own("bw ph a ch tr,sh", "Typewriter Push-Up", [low_front(.22, .24, (.5, .5)), low_front(.22, 0, (.5, .5)), low_front(.22, -.24, (.5, .5))])
own("bw ph i ch tr,sh", "Lateral Push-Up Walk", [low_front(.46, -.2, (.05, .5)), low_front(.24, 0, (.34, .34)), low_front(.46, .2, (.5, .05))])
own("bw ph i ch tr,sh", "Staggered Push-Up", [plank(4, H, hand2=(1.0, .045)), plank(18.2, H, hand2=(1.0, .045))])
own("ot ph a ch tr,sh", "Uneven Medicine Ball Push-Up", [plank(6, H, hand2=(1.24, .3)), plank(19, H, hand2=(1.24, .3))], [], [dot(1.32, .14, .14)])
sliders = many(*[shape("front", "line", .05, lambda f, n=n: [plus(f.arms[n][2], (-.09, -.02)), plus(f.arms[n][2], (.09, -.02))], layer=PROP) for n in (0, 1)])
own("ot ph a ch sh", "Sliding Fly Push-Up", [low_front(.46, hands=(.18, .18)), low_front(.24, hands=(.56, .56))], [sliders])
own("ot ph a ch sh", "Suspended Chest Fly", [low_front(.52, hands=(.12, .12), lift=.22), low_front(.34, hands=(.62, .62), lift=.24)], [two_rings(1.7, .06)], [line((-.75, 1.7), (.75, 1.7), width=.03)])
own("bw ph a ch tr,sh", "One-Arm Incline Push-Up", [plank(26, (1.06, .5), hand2=None, arm2=(-18, 40)), plank(39, (1.06, .5), hand2=None, arm2=(-18, 40))], [], [pad((.86, .44), (1.36, .44))])
own("bw ph a ch tr,sh", "One-Arm Knee Push-Up", [Side(hip=plus((0, .07), way(t, .42)), torso=t, leg=(0, t + 34, 10), hand=(.77, .045), arm2=(-18, 40)) for t in (9, 35)])

# Upside down
on_hands = lambda h, x=0, hand=(.0, .045), t=-89, leg=(0, 0, 40), **k: Side(hip=(x, h), torso=t, leg=leg, hand=hand, **k)
near_wall = [wall(.2)]
own("bw pv a sh tr,tp", "Wall Handstand Push-Up", [on_hands(.84, 0, (-.06, .045), -92), on_hands(1.13, .02, (-.04, .045), -90)], [], near_wall)
own("bw pv a sh tr,tp 20", "Wall Handstand Hold", [on_hands(1.13, .02, (-.04, .045), -90), on_hands(1.14, .02, (-.04, .045), -90)], [], near_wall)
own("bw pv a sh tr,ab 15", "Handstand Hold", [on_hands(1.13, 0, (0, .045), -88, (4, 2, 40)), on_hands(1.13, .02, (0, .045), -92, (-4, 2, 40))])
own("bw pv a sh tr,ab", "Freestanding Handstand Push-Up", [on_hands(.84, .02, (-.06, .045), -96, (8, 4, 40)), on_hands(1.13, 0, (0, .045), -89)])
own("bw pv a sh tr,ab 20", "Handstand Walk", [on_hands(1.12, -.03, (-.12, .045), -88, (10, 6, 40), hand2=(.1, .2), leg2=(-12, 6, 40)), on_hands(1.12, .03, (.1, .2), -88, (-12, 6, 40), hand2=(.12, .045), leg2=(10, 6, 40))])
own("bw pv i sh tr,ab", "Wall Walk", [plank(16, (1.28, .045)), Side(hip=(.84, .68), torso=-10, foot=(.0, .72), toes=-60, hand=(1.3, .045)), Side(hip=(.2, 1.1), torso=-80, foot=(.05, 1.93), toes=60, hand=(.32, .045))], [], [wall(-.1)])
own("bw pv i sh tr,ab 20", "Pike Hold", [Side(hip=(.5, .84), torso=-46, foot=(.02, .16), toes=-55, hand=(1.02, .045)), Side(hip=(.5, .85), torso=-47, foot=(.02, .16), toes=-55, hand=(.96, .045))])
own("bw pv a sh ab,tr 10", "Planche Lean", [plank(18.2, (1.14, .045)), plank(18.2, (1.02, .045))])
own("bw pv a sh ab,tr 10", "Tuck Planche", [Side(hip=(.0, .58), torso=2, leg=(132, 140), hand=(.42, .045)), Side(hip=(.0, .6), torso=2, leg=(132, 140), hand=(.42, .045))])
own("bw pv a sh ab,tr 10", "Straddle Planche | Full Planche", [Side(hip=(.0, .55), torso=1, leg=(0, 0, 60), hand=(.32, .045)), Side(hip=(.0, .57), torso=1, leg=(-2, 0, 60), hand=(.32, .045))])
own("bw pv a sh ab,tr", "Press to Handstand", [Side(hip=(-.18, .88), torso=-48, foot=(-.02, A), hand=(.16, .045)), Side(hip=(.06, 1.06), torso=-78, leg=(110, 6, 40), hand=(.16, .045)), on_hands(1.13, .16, (.16, .045), -90)])
own("bw pv a ab sh,tr 20", "Headstand", [Side(hip=(0, .72), torso=-88, leg=(6, 4, 40), hand=(-.24, .045)), Side(hip=(0, .72), torso=-90, leg=(0, 2, 40), hand=(-.24, .045))])

# Dips
hung_belt = hip_belt(.4)
own("ot ph a ch tr,sh", "Weighted Dip", dip(80, .05, (4, 40)), [hung_belt], bars)
own("bd ph b tr ch,sh", "Band Assisted Dip", dip(86, .02, (24, 100)), [shape("behind", "line", .035, lambda f: [(-.2, 1.2), plus(f.legs[0]["joints"][1], (0, -.07)), (.3, 1.2)])], bars)
own("mc ph b tr ch,sh", "Machine Assisted Dip", dip(88, .02, (4, 92)), [shape("behind", "line", .08, lambda f: [plus(f.legs[0]["joints"][1], (-.3, -.1)), plus(f.legs[0]["joints"][1], (.08, -.1))], layer=PROP), lever((-.75, .7), lambda f: plus(f.legs[0]["joints"][1], (-.3, -.1)))], [*bars, post(-.75, 1.9, .07)])
one_rail = [dot(.2, 1.18, .035), post(.2, 1.17, .04)]
own("pu ph i tr ch,sh", "Straight Bar Dip", [Side(hip=(-.1, .88), torso=66, hand=(.2, 1.2), leg=(10, 30)), Side(hip=(.04, 1.24), torso=84, hand=(.2, 1.2), leg=(6, 10))], [], one_rail)
own("pu ph a tr sh,ch", "Korean Dip", [Side(hip=(.16, .9), torso=98, hand=(-.12, 1.2), leg=(6, 20)), Side(hip=(.08, 1.25), torso=88, hand=(-.12, 1.2), leg=(4, 10))], [], [dot(-.12, 1.18, .035), post(-.12, 1.17, .04)])
own("ot ph a tr ch,sh", "Russian Dip", [Side(hip=(0, .92), torso=74, arm=(-26, 116), leg=(4, 70)), *dip(86, .02)], [], bars)
own("ot ph b tr ch,sh", "Negative Dip", dip(88, .02)[::-1], [], bars)
tempo("Negative Dip", 2.4, rest=.3)
own("ot ph b tr ch,sh 20", "Dip Support Hold", [dip(88, .02)[1], Side(hip=(0, 1.262), torso=88, hand=(.02, 1.2), leg=(4, 70))], [], bars)
ring_line = [shape("front", "line", .03, lambda f: [(.03, 2.2), (.03, 1.27)]), shape("front", "ring", .08, lambda f: [(.03, 1.2)])]
own("ot ph i sh tr,ch 15", "Ring Support Hold", [dip(86, .03, (4, 6))[1], Side(hip=(0, 1.262), torso=88, hand=(.03, 1.2), leg=(4, 6))], ring_line, [line((-.3, 2.2), (.36, 2.2))])
own("ot ph a ch tr,sh", "Bulgarian Ring Dip", dip(74, .1, (14, 40)), [shape("front", "line", .03, lambda f: [(.1, 2.2), (.1, 1.27)]), shape("front", "ring", .08, lambda f: [(.1, 1.2)])], [line((-.3, 2.2), (.36, 2.2))])
own("ot ph a tr ab,ch", "L-Sit Dip", dip(94, .04, (88, 2, 40)), [], bars)
own("bw ph b tr sh,ch", "Bench Dip with Bent Knees", [behind(.22, (.46, A), toes=0), behind(.53, (.46, A), toes=0)], [], [back_bench])
own("bw ph i tr sh,ch", "Bench Dip with Feet Elevated", [behind(.24, (.76, .5)), behind(.55, (.76, .5))], [], [back_bench, pad((.66, .39), (1.06, .39))])
own("bw ph i tr sh,ch", "One-Leg Bench Dip", [behind(.22, leg2=(96, 4, 0), foot2=None), behind(.53, leg2=(80, 4, 0), foot2=None)], [], [back_bench])
own("bw ph b tr sh,gl", "Floor Dip", [Side(hip=(0, .15), torso=122, foot=(.48, A), hand=(-.44, .05)), Side(hip=(0, .27), torso=130, foot=(.48, A), hand=(-.44, .05))])

# Over the head with a bar
own("bb pv i sh tr,ab", "Barbell Z Press", [long_sit(94, **CHIN), long_sit(94, **TOP)], B)
own("bb pv i sh tr,tp", "Seated Behind-the-Neck Barbell Press", nape(sit), B, [backrest])
own("mc pv i sh tr,tp", "Smith Machine Behind-the-Neck Press", [sit(hand=sit().at(-.13, .1), straight=True), sit(hand=(-.13, 1.58), straight=True)], B, [backrest, post(-.13, 2.0, .035)])
own("mc pv b sh tr,tp", "Standing Smith Machine Shoulder Press", [up(hand=(.12, 1.5), straight=True), up(hand=(.12, 1.97), straight=True)], B, [post(.12, 2.15, .035)])
own("bb pv i sh tr,tp", "Pin Overhead Press", [up(arm=(60, 116)), up(**TOP)], B, [post(.2, 1.62, .04), line((.04, 1.63), (.32, 1.63), width=.04)])
own("bb pv i sh tr,ch", "Swiss Bar Overhead Press | EZ-Bar Overhead Press", [up(arm=(30, 138)), up(**TOP)], [barbell(.13)])
like("bb pv i sh tr,tp", "Axle Overhead Press", "Standing Military Press")
like("bb pv a sh tr,tp", "Snatch-Grip Behind-the-Neck Press", "Standing Barbell Press Behind Neck")
sat_low = dict(torso=76, hip=(-.2, .47))
own("bb pv a sh qu,tr", "Sots Press", [low(**sat_low, **RACK), low(**sat_low, arm=(172, 0))], B)
half_dip = lambda arms: low(88, (-.05, .78), **arms)
own("bb pv a sh tr,qu +olympic_weightlifting", "Push Jerk", [up(**RACK), dip_(RACK), half_dip(TOP), up(**TOP)], [barbell(.2)])
from_neck = dict(hand=up().at(-.13, .1))
own("bb pv a sh tr,qu +olympic_weightlifting", "Behind-the-Neck Push Jerk", [up(**from_neck), low(89, (-.02, .8), hand=low(89, (-.02, .8)).at(-.13, .1)), half_dip(TOP), up(**TOP)], [barbell(.2)])
own("bb pv a sh tr,qu +olympic_weightlifting", "Behind-the-Neck Split Jerk", [up(**from_neck), low(89, (-.02, .8), hand=low(89, (-.02, .8)).at(-.13, .1)), lunge_(.68, **TOP), up(**TOP)], [barbell(.2)])
thrust = lambda gear: ([low(**sat_low, **RACK), up(**TOP)], gear)
own("bb pv i qu,sh gl,tr", "Barbell Thruster", *thrust(B))
own("db pv i qu,sh gl,tr", "Dumbbell Thruster", *thrust([two(hammer)]))
own("db pv i qu,sh gl,tr", "One-Arm Dumbbell Thruster", [low(**sat_low, **RACK, arm2=(40, 20)), up(**TOP, arm2=(20, 20))], [hammer()])
own("kb pv i qu,sh gl,tr", "Double Kettlebell Thruster", [low(**sat_low, **RACK), up(**TOP)], [two(kettlebell, to=(-.35, -.93))])
own("kb pv i qu,sh gl,tr", "Kettlebell Goblet Thruster", [low(**sat_low, grip=(.16, -.1)), up(arm=(172, 8))], [kettlebell(0)])
own("bd pv b qu,sh gl,tr", "Band Thruster", *thrust([band(.02, .03), roller(hand(), .04, layer=GEAR)]))
own("ot pv i qu,sh gl,tr", "Sandbag Thruster", *thrust([sandbag()]))
own("ot pv b qu,sh gl,tr", "Medicine Ball Thruster", *thrust([med_ball()]))
own("ot pv b qu,sh gl,tr", "Plate Thruster", *thrust([disc(.16)]))
own("bb pv i qu,sh gl,tr", "Landmine Thruster", [Side(hip=(-.28, .5), torso=66, foot=(.0, A), arm=(8, 124)), Side(hip=(-.04, .92), torso=78, foot=(0, A), arm=(130, 4))], [jam])
own("bb pv a qu,sh ha,gl", "Barbell Cluster", [Side(hip=(-.34, .58), torso=30, foot=(0, A), hand=(.07, .225)), up(arm=(4, 2)), low(**sat_low, **RACK), up(**TOP)], [barbell(.2)])
own("ot pv i sh tr,qu +strongman", "Viking Press", [up(arm=(16, 128)), up(arm=(160, 4))], [many(lever((1.3, .7), hand(), .05, "front"), roller(hand(), .045, layer=GEAR), plates(lambda f: mix((1.3, .7), hand()(f), .5), .16))], [post(1.3, .7)])
own("ot pv i sh tr,tp", "Trap Bar Overhead Press", [up(arm=(20, 150)), up(**TOP)], [plates(hand(), .19, "behind")])
own("ot pv b sh tr,tp", "Plate Overhead Press", [up(arm=(34, 132)), up(**TOP)], [disc(.16)])
own("ot pv b sh tr,tp", "Medicine Ball Overhead Press", [up(arm=(24, 130)), up(**TOP)], [med_ball()])
own("ot pv i sh tr,tp", "Sandbag Overhead Press", [up(arm=(24, 130)), up(**TOP)], [sandbag()])
own("ot pv a sh qu,tr +strongman", "Log Clean and Press", [Side(hip=(-.32, .56), torso=34, foot=(0, A), hand=(.1, .27)), low(80, (-.24, .5), arm=(20, 100)), up(arm=(24, 134)), up(**TOP)], [shape("front", "dot", .13, lambda f: [hand()(f)]), shape("front", "dot", .035, lambda f: [hand()(f)], layer="gap")])
own("bb pv a sh qu,ha +strongman", "Axle Clean and Press", [Side(hip=(-.34, .58), torso=30, foot=(0, A), hand=(.07, .225)), up(arm=(8, 110)), up(**CHIN), up(**TOP)], [barbell(.2)])
own("mc pv b sh tr", "One-Arm Machine Shoulder Press", [sit(**CHIN, arm2=(10, 30)), sit(**TOP, arm2=(10, 30))], [handles((-.5, 1.05))], [backrest, post(-.5, 1.05)])
own("mc pv b sh tr", "Reverse-Facing Machine Shoulder Press", [sit(torso=88, arm=(34, 130)), sit(torso=88, arm=(160, 2))], [handles((.62, 1.0))], [stool, post(.62, 1.0), line((.18, .7), (.18, 1.1), width=.08)])

# Over the head with dumbbells, seen from the front
BELLS = {"db": ("Dumbbell", D, [bell(0)], SHOULDERS), "kb": ("Kettlebell", both, [kb()], K)}
chair_front = {"Seated": (front_sit, seat_front), "Tall-Kneeling": (front_kneel, []), "Half-Kneeling": (front_half, [])}
for key, (what, pair, single, start) in BELLS.items():
    for how, (who, props) in chair_front.items():
        if key == "db" or how != "Seated":
            own(f"{key} pv b sh tr,ab", f"{how} One-Arm {what} Press", [who(arm=start, arm2=AT_SIDE), who(arm=ABOVE, arm2=AT_SIDE)], single, props)
        if how != "Seated" or key == "kb":
            own(f"{key} pv i sh tr,ab", f"{how} Double {what} Press" if key == "kb" else f"{how} {what} Press", [who(arm=start), who(arm=ABOVE)], pair, props)
    own(f"{key} pv i sh tr,ab", f"{what} Z Press", [front_floor(arm=start), front_floor(arm=ABOVE)], pair)
    own(f"{key} pv i sh tr,ab", f"One-Arm {what} Z Press", [front_floor(arm=start, arm2=AT_SIDE), front_floor(arm=ABOVE, arm2=AT_SIDE)], single)
own("db pv b sh tr", "Seated Alternating Dumbbell Press", [front_sit(arm=SHOULDERS, arm2=ABOVE), front_sit(arm=ABOVE, arm2=SHOULDERS)], D, seat_front)
own("db pv b sh tr", "Seated Neutral-Grip Dumbbell Press", [front_sit(arm=NARROW), front_sit(arm=ABOVE)], ends, seat_front)
turned_in = (6, 186, .8, .95)
own("db pv b sh tr", "Standing Arnold Press", [front(arm=turned_in), front(arm=(62, 172)), front(arm=ABOVE)], D)
own("db pv b sh tr", "One-Arm Arnold Press", [front(arm=turned_in, arm2=AT_SIDE), front(arm=(62, 172), arm2=AT_SIDE), front(arm=ABOVE, arm2=AT_SIDE)], [bell(0)])
own("db pv b sh tr", "Alternating Arnold Press", [front(arm=turned_in, arm2=ABOVE), front(arm=(62, 172), arm2=(62, 172)), front(arm=ABOVE, arm2=turned_in)], D)
own("db pv i sh tr,qu", "Dumbbell Push Press", [front(arm=SHOULDERS), front(arm=SHOULDERS, **crouch), front(arm=ABOVE)], D)
own("db pv i sh tr,qu", "One-Arm Dumbbell Push Press", [front(arm=SHOULDERS, arm2=AT_SIDE), front(arm=SHOULDERS, arm2=AT_SIDE, **crouch), front(arm=ABOVE, arm2=AT_SIDE)], [bell(0)])
own("db pv a sh tr,qu", "Dumbbell Push Jerk", [front(arm=SHOULDERS), front(arm=SHOULDERS, **crouch), front(arm=ABOVE, **crouch), front(arm=ABOVE)], D)
own("db pv i sh tr,ub", "Dumbbell W Press", [front(arm=(46, 150)), front(arm=(120, 156))], D)
own("db pv i sh tr,tp", "Scott Press", [front(arm=(30, 186, .8, .9)), front(arm=(104, 172)), front(arm=ABOVE)], D)
upside_kb = lambda n=0: many(shape("front", "line", .035, lambda f: [f.arms[n][2], plus(f.arms[n][2], (0, .09))]), shape("front", "dot", .09, lambda f: [plus(f.arms[n][2], (0, .16))]))
own("kb pv a sh fo,tr", "Bottoms-Up Kettlebell Press", [front(arm=K, arm2=AT_SIDE), front(arm=ABOVE, arm2=AT_SIDE)], [upside_kb()])
own("kb pv a sh fo,tr", "Seated Bottoms-Up Kettlebell Press", [front_sit(arm=K, arm2=AT_SIDE), front_sit(arm=ABOVE, arm2=AT_SIDE)], [upside_kb()], seat_front)
own("kb pv a sh fo,ab", "Half-Kneeling Bottoms-Up Kettlebell Press", [front_half(arm=K, arm2=AT_SIDE), front_half(arm=ABOVE, arm2=AT_SIDE)], [upside_kb()])
own("kb pv i sh fo,tr", "Kettlebell Waiter Press", [front(arm=K, arm2=AT_SIDE), front(arm=ABOVE, arm2=AT_SIDE)], [shape("front", "dot", .09, lambda f: [plus(f.arms[0][2], (0, .11))]), shape("front", "ring", .05, lambda f: [plus(f.arms[0][2], (0, .22))])])
seat_bands = [shape("behind", "line", .03, lambda f, n=n, x=x: [(x, .4), f.arms[n][2]]) for n, x in ((0, .14), (1, -.14))]
own("bd pv b sh tr", "Seated Band Overhead Press", sit_top, seat_bands, seat_front)
own("bd pv b sh tr", "One-Arm Band Overhead Press", [front(arm=SHOULDERS, arm2=AT_SIDE), front(arm=ABOVE, arm2=AT_SIDE)], bands[:1])
own("bd pv b sh tr,ab", "Half-Kneeling Band Press", [front_half(arm=SHOULDERS, arm2=AT_SIDE), front_half(arm=ABOVE, arm2=AT_SIDE)], bands[:1])
low_wire = shape("behind", "line", .018, lambda f: [(.5, .1), f.arms[0][2]])
own("cb pv b sh tr", "One-Arm Cable Shoulder Press", [front(arm=SHOULDERS, arm2=AT_SIDE), front(arm=ABOVE, arm2=AT_SIDE)], [low_wire, bell(0, flat=False)], [dot(.5, .1, .05)])
own("cb pv b sh tr,ab", "Half-Kneeling Cable Shoulder Press", [front_half(arm=SHOULDERS, arm2=AT_SIDE), front_half(arm=ABOVE, arm2=AT_SIDE)], [low_wire, bell(0, flat=False)], [dot(.5, .1, .05)])
