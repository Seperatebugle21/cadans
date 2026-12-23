"""The trunk: planks, crunches, sit-ups, raises, hanging, rolling out, turning and side bends that we added ourselves."""
from figure import ANKLE as A, Front, Side, mix, plus, way
from gear import *
from stances import *
from moves_core import *  # after the general ones, because some names mean something else there
from register import like, own, tempo
from stances import big_ball

# Planks. [low_plank] rests on the lower arms and [high] on the hands
ELBOW = (1.36, .06)


def low_plank(t=9.5, foot=(0, .175), back=.846, **k):
    f = Side(hip=plus(foot, way(t, back)), torso=k.pop("torso", t), foot=foot, toes=-70, arm=k.pop("arm", (80, 90)), **k)
    return f


def high(t=18.2, hands=H, **k):
    return plank(t, hands, **k)


still_ = lambda **k: [low_plank(**k), low_plank(10.2, torso=8.6, **k)]
own("bw co b ab sh,gl 30", "High Plank | Straight-Arm Plank", [high(), high(18.8)])
own("bw co i ab sh,gl 20", "RKC Plank", still_())
own("bw co a ab,sh gl 20", "Long-Lever Plank", [low_plank(8, arm=(108, 72)), low_plank(8.6, torso=7, arm=(108, 72))])
own("bw co b ab sh 30", "Knee Plank", [Side(hip=(0, .3), torso=8, foot=(-.62, .1), toes=186, arm=(82, 90)), Side(hip=(0, .31), torso=7, foot=(-.62, .1), toes=186, arm=(83, 90))])
on_hips_ = shape("front", "line", .07, lambda f: [f.at(-.12, -.08), f.at(-.12, -.36)])
own("ot co i ab sh,gl 30", "Weighted Plank", still_(), [on_hips_])
own("bw co i ab,sh gl 30", "Feet-Elevated Plank", [low_plank(3, foot=(0, .5)), low_plank(3.6, foot=(0, .5), torso=2)], [], [box(-.2, .16, .4)])
own("bw co i ab,gl sh", "Plank with Leg Lift", [low_plank(), low_plank(foot2=None, leg2=(-14, 2, 30))])
own("bw co i ab,sh gl", "Plank with Arm Reach", [high(16), high(16, arm2=(168, 2))])
own("bw co b ab,sh ch", "Plank Shoulder Tap", [high(18), Side(hip=high(18).hip, torso=18, foot=(0, .175), toes=-70, hand=H, arm2=(58, 118)), high(18), Side(hip=high(18).hip, torso=18, foot=(0, .175), toes=-70, hand2=H, arm=(58, 118))], loop=True)
own("bw co i ab sh,gl", "Plank Hip Dip", [low_plank(7.5), low_plank(14, torso=2), low_plank(7.5)])
own("bw co b ab,sh gl", "Plank Jack", [high(18), Side(hip=high(18).hip, torso=18, foot=(.05, .175), toes=-70, foot2=(-.04, .22), toes2=-60, hand=H)])
tempo("Plank Jack", .32, rest=.05)
own("bw co i ab,sh tr", "Plank Up-Down", [low_plank(9), Side(hip=low_plank(14).hip, torso=14, foot=(0, .175), toes=-70, hand=(1.32, .05), arm2=(76, 94)), high(18), Side(hip=low_plank(14).hip, torso=14, foot=(0, .175), toes=-70, hand2=(1.32, .05), arm=(76, 94))], loop=True)
own("bw co i ab,sh ha", "Plank Walkout", [up(arm=(10, 4)), Side(hip=(-.1, .86), torso=-54, curl=16, foot=(0, A), hand=(.36, .05)), plank(18.2, (1.28, .045))])
own("bw co i ab sh,gl", "Plank Knee to Elbow", [low_plank(), low_plank(12, foot2=None, leg2=(128, 128))])
own("bw co i ab,sh od", "Spiderman Plank", [high(16), high(16, foot2=None, leg2=(140, 138))])
own("bw co i ab,sh qu", "Cross-Body Mountain Climber", [high(18.2, foot2=None, leg2=(134, 146)), high(18.2, foot=None, leg=(134, 146), foot2=(0, .175), toes2=-70)], loop=True)
tempo("Cross-Body Mountain Climber", .4)
own("bw co b ab,sh ha", "Plank Toe Tap", [high(18), Side(hip=(.66, .68), torso=-30, foot=(0, .175), toes=-60, hand=(1.18, .045), arm2=(66, 4))])
own("bw co i ab,sh ha", "Plank to Pike", [high(18), Side(hip=(.62, .78), torso=-46, foot=(0, .175), toes=-50, hand=(1.1, .05))])
own("bw co b ab,sh qu 20", "Bear Plank", [Side(hip=(-.02, .52), torso=4, foot=(-.4, .12), toes=-60, hand=(.46, .045)), Side(hip=(-.02, .53), torso=3, foot=(-.4, .12), toes=-60, hand=(.46, .045))])
own("bw co i ab,sh qu", "Bear Plank Shoulder Tap", [Side(hip=(-.02, .52), torso=4, foot=(-.4, .12), toes=-60, hand=(.46, .045), arm2=(58, 118)), Side(hip=(-.02, .52), torso=4, foot=(-.4, .12), toes=-60, hand2=(.46, .045), arm=(58, 118))])
bed = lambda y, t, **k: Side(**{"hip": (0, y), "torso": t, "foot": (.84, .1), "toes": 70, "head": -6, "hand": (-.5, .05), **k})
own("bw co b gl,ab sh,tr 20", "Reverse Plank", [bed(.36, 158), bed(.37, 159)])
own("bw co i gl,ab sh,tr", "Reverse Plank Leg Lift", [bed(.36, 158), bed(.36, 158, leg=(34, 4, 40), foot=None, foot2=(.84, .1), toes2=70)])
table = lambda y, t: Side(hip=(0, y), torso=t, foot=(.46, A), hand=(-.52, .05), head=-6)
own("bw co b gl,sh ab,tr", "Reverse Tabletop", [Side(hip=(.06, .14), torso=128, foot=(.46, A), hand=(-.52, .05)), table(.48, 178)])
own("bw co i ab,qu sh", "Crab Toe Touch", [table(.4, 164), Side(hip=(0, .42), torso=160, foot=(.46, A), leg2=(96, 8, 40), hand=(-.52, .05), arm2=(96, 4), head=-2)])

# Planks on something that moves
rug = lambda n=0: shape("front", "line", .05, lambda f: [plus(f.legs[n]["joints"][2], (-.06, -.125)), plus(f.legs[n]["joints"][2], (.12, -.125))], layer=PROP)
own("ot co a ab,sh gl", "Body Saw", [low_plank(), Side(hip=(.72, .3), torso=10, foot=(-.12, .175), toes=-70, arm=(104, 66))], [rug()])
own("ot co i ab,qu sh", "Sliding Knee Tuck", [high(18), Side(hip=(.84, .46), torso=14, foot=(.6, .16), toes=-60, hand=H)], [rug()])
own("ot co i ab,qu sh", "Sliding Mountain Climber", [high(18.2, foot2=None, leg2=(100, 118)), high(18.2, foot=None, leg=(100, 118), foot2=(0, .175), toes2=-70)], [rug(0), rug(1)], loop=True)
own("ot co a ab,sh ha", "Sliding Pike", [high(18), Side(hip=(.76, .86), torso=-50, foot=(.36, .16), toes=-50, hand=(1.24, .05))], [rug()])
strapped = lambda **k: Side(foot=(0, .42), toes=-95, **k)
sling_line = [line((-.4, 1.7), (.2, 1.7))]
own("ot co i ab sh,gl 30", "Suspended Plank", [strapped(hip=(.845, .36), torso=2, arm=(86, 90)), strapped(hip=(.845, .37), torso=1, arm=(87, 90))], [slings], sling_line)
own("ot co a ab,sh gl", "Suspended Body Saw", [strapped(hip=(.845, .36), torso=2, arm=(86, 90)), Side(hip=(.72, .35), torso=4, foot=(-.12, .42), toes=-95, arm=(110, 64))], [slings], sling_line)
own("ot co a ab,sh ha", "Suspended Pike", [strapped(hip=(.845, .5), torso=7, hand=(1.36, .045)), Side(hip=(.94, .96), torso=-54, foot=(.38, .42), toes=-80, hand=(1.36, .045))], [slings], sling_line)
own("ot co i ab,qu sh", "Suspended Mountain Climber", [Side(hip=(.845, .5), torso=7, foot=(0, .42), toes=-95, leg2=(110, 110), hand=(1.36, .045)), Side(hip=(.845, .5), torso=7, foot2=(0, .42), toes2=-95, foot=None, leg=(110, 110), hand=(1.36, .045))], [many(shape("front", "line", .03, lambda f: [(-.1, 1.7), f.legs[0]["joints"][2]]), shape("behind", "line", .03, lambda f: [(-.1, 1.7), f.legs[1]["joints"][2]]))], sling_line, loop=True)
own("ot co a ab od,sh 20", "Suspended Side Plank", [Front(hip=(0, .4), lean=170, arm=(28, 40, .9, .6), arm2=((.52, .12), (.32, .05)), leg=(84, 86), leg2=(-84, -86)), Front(hip=(0, .42), lean=169, arm=(28, 40, .9, .6), arm2=((.52, .13), (.32, .05)), leg=(82, 84), leg2=(-82, -84))], [shape("front", "line", .03, lambda f: [(.84, 1.7), f.legs[0][2]])], [line((.6, 1.7), (1.1, 1.7))])
arms_on = dict(arm=(76, 96))
ball_under = many(shape("behind", "dot", .26, lambda f: [(hand()(f)[0] - .12, .26)], layer=PROP))
on_top_ = lambda t, x=0, **k: Side(hip=plus((0, .175), way(t, .846)), torso=t, foot=(0, .175), toes=-60, **{"arm": (84 + x, 94 - x), **k})
own("bw co i ab,sh gl 30", "Stability Ball Plank", [on_top_(24), on_top_(24.8)], [ball_under])
own("bw co a ab,sh gl", "Stir the Pot", [on_top_(24), on_top_(23, 16), on_top_(22, 6), on_top_(23, -12)], [ball_under], loop=True)
own("bw co i ab,sh gl", "Stability Ball Rollout", [kneel(58, arm=(56, 26)), Side(hip=(.16, .42), torso=20, foot=(-.42, .06), toes=186, arm=(134, 12))], [shape("behind", "dot", .26, lambda f: [(hand()(f)[0] - .04, .26)], layer=PROP)])
own("bw co a ab,sh ha", "Stability Ball Pike", [Side(hip=(.845, .56), torso=4, foot=(0, .56), toes=-95, hand=(1.36, .045)), Side(hip=(.98, 1.0), torso=-54, foot=(.52, .56), toes=-80, hand=(1.36, .045))], [shape("behind", "dot", .26, lambda f: [(mix(f.legs[0]["joints"][1], f.legs[0]["joints"][2], .9)[0], .26)], layer=PROP)])
own("ot co i ab,sh gl 30", "Medicine Ball Plank", [plank(23, (1.28, .3)), plank(23.6, (1.28, .3))], [], [dot(1.28, .15, .14)])
own("ot co i ab,sh gl 30", "Bosu Ball Plank", [Side(hip=plus((0, .175), way(17, .846)), torso=17, foot=(0, .175), toes=-60, arm=(82, 90)), Side(hip=plus((0, .175), way(17.6, .846)), torso=17, foot=(0, .175), toes=-60, arm=(82, 90))], [], [still("area", .06, (1.14, .05), (1.62, .05), (1.56, .18), (1.38, .24), (1.2, .18))])

# On one side, seen from the front
SHUT_ = dict(leg=(76, 76), leg2=(-76, -76))
side_plank = lambda y=.3, lean=164, **k: Front(**{"hip": (0, y), "lean": lean, "arm": (28, 40, .9, .6), "arm2": ((.52, .07), (.32, .05)), **SHUT_, **k})
tall_side = lambda y=.42, lean=152, **k: Front(**{"hip": (0, y), "lean": lean, "arm": (28, 40, .9, .6), "arm2": (62, 62), "leg": (69, 69), "leg2": (-69, -69), **k})
own("bw co i ab,od sh", "Side Plank Hip Dip", [side_plank(.16, 154, leg=(84, 88), leg2=(-84, -88)), side_plank(.34, 166, leg=(74, 74), leg2=(-74, -74))])
own("bw co i ab,od sh,gl", "Side Plank with Leg Lift", [side_plank(), side_plank(leg=(112, 114))])
own("bw co b ab,od sh 20", "Knee Side Plank", [side_plank(leg=(74, -14, 1, .6), leg2=(-74, 14, 1, .6)), side_plank(.31, leg=(73, -14, 1, .6), leg2=(-73, 14, 1, .6))])
own("bw co i ab,od sh 20", "High Side Plank", [tall_side(arm=(170, 172)), tall_side(.43, arm=(170, 172))])
own("bw co a ab,od sh,gl 15", "Star Side Plank", [tall_side(arm=(170, 172), leg=(112, 114)), tall_side(.43, arm=(170, 172), leg=(113, 115))])
own("bw co i ab,od sh", "Side Plank Reach-Through", [side_plank(arm=(168, 170)), side_plank(arm=(-10, -20, .9, .6))])
own("db co i ab,od sh", "Weighted Side Plank", [side_plank(arm=(50, 60, .9, .8)), side_plank(.31, arm=(50, 60, .9, .8))], [bell(0)])
own("bw co a ab,od sh 20", "Feet-Elevated Side Plank", [side_plank(.36, 172, leg=(86, 86), leg2=(-86, -86)), side_plank(.37, 171, leg=(85, 85), leg2=(-85, -85))], [], [box(.62, .98, .24)])
own("bw co i ab,od qu", "Side Plank Knee Drive", [side_plank(arm=(168, 170)), side_plank(arm=(60, 60, .8, .6), leg=(128, 10, .8, .8))])
own("bw co a ad,ab od 20", "Copenhagen Plank", [side_plank(.36, 172, leg=(92, 94), leg2=(-74, -78)), side_plank(.38, 171, leg=(91, 93), leg2=(-84, -88))], [], [box(.62, 1.0, .3)])
own("bw co i ad,ab od 20", "Short-Lever Copenhagen Plank", [side_plank(.36, 172, leg=(92, 94), leg2=(-78, 6, 1, .7)), side_plank(.38, 171, leg=(91, 93), leg2=(-78, 6, 1, .7))], [], [box(.36, .8, .3)])

# Crunches
own("bw co b ab -", "Vertical Leg Crunch", crunch(BEHIND_HEAD, foot=None, leg=(88, 6, 30)))
own("bw co b ab -", "Toe Reach Crunch", crunch(dict(arm=(88, 4)), foot=None, leg=(88, 6, 30)))
own("bw co b ab -", "Double Crunch", [Side(hip=(0, .11), torso=180, leg=(56, 100), **BEHIND_HEAD), Side(hip=(-.01, .15), torso=182, curl=38, leg=(112, 116), **BEHIND_HEAD)])
own("bw co b ab - 20", "Crunch Hold", [crunch(CROSSED)[1], crunch(CROSSED, 32)[1]])
own("bw co b ab -", "Crunch Pulse", [crunch(BEHIND_HEAD, 24)[1], crunch(BEHIND_HEAD, 36)[1]])
tempo("Crunch Pulse", .35, rest=.05)
own("bw co b ab lb", "McGill Curl-Up", [Side(hip=(0, .11), torso=180, foot=(.42, A), foot2=(.84, .08), toes2=80, arm=(-18, 30)), Side(hip=(0, .11), torso=178, curl=14, foot=(.42, A), foot2=(.84, .08), toes2=80, arm=(-18, 30))])
own("bw co b ab -", "Knee Slide Crunch", crunch(dict(arm=(38, 4))))
for name, code, gear, arms in (("Dumbbell", "db", [along(0, .1)], dict(arm=(90, 0))), ("Medicine Ball", "ot", [med_ball()], dict(arm=(90, 0))), ("Kettlebell", "kb", [kettlebell(0, "arm")], dict(arm=(90, 0)))):
    own(f"{code} co b ab -", f"{name} Crunch", crunch(arms), gear)
own("ot co i ab -", "Weighted Decline Crunch", [sloped(dict(grip=(.14, -.08))), sloped(dict(grip=(.14, -.08)), 197, 36, head=10)], [disc(.14)], [hill])
own("bd co b ab -", "Kneeling Band Crunch", [kneel_(78, 0), kneel_(34, 34)], [band(.62, 1.9), roller(hand(), .035, layer=GEAR)], [post(.64, 1.95)])
own("bd co b ab -", "Lying Band Crunch", crunch(dict(arm=(150, 60))), [shape("front", "line", .03, lambda f: [(-1.2, .3), hand()(f)]), roller(hand(), .035, layer=GEAR)], [post(-1.22, .5)])
own("cb co i ab -", "Lying Cable Crunch", crunch(dict(arm=(150, 60))), [rope(-1.25, .3)])
own("cb co i ab -", "Stability Ball Cable Crunch", [Side(hip=(.12, .54), torso=172, curl=-14, foot=(.6, A), arm=(150, 60)), Side(hip=(.12, .54), torso=168, curl=34, foot=(.6, A), arm=(150, 60))], [rope(-1.2, .3)], [ball_])
own("ot co i ab -", "Weighted Stability Ball Crunch", [Side(hip=(.12, .54), torso=172, curl=-14, foot=(.6, A), arm=(120, 4)), Side(hip=(.12, .54), torso=168, curl=34, foot=(.6, A), arm=(110, 4))], [disc(.13)], [ball_])
own("bw co b ab -", "Bosu Ball Crunch", [Side(hip=(.12, .3), torso=170, curl=-10, foot=(.56, A), **BEHIND_HEAD), Side(hip=(.12, .3), torso=158, curl=34, foot=(.56, A), **BEHIND_HEAD)], [], [bosu])
own("bw co b ab od", "Side-Lying Crunch with Both Legs Up | Side V-Up", [side_crunch(2), side_crunch(34, .5)])

# Sit-ups
own("bw co i ab -", "Decline Sit-Up", [sloped(BEHIND_HEAD), sloped(BEHIND_HEAD, 108, 10)], [], [hill])
own("ot co i ab -", "Weighted Decline Sit-Up", [sloped(dict(arm=(24, 132))), sloped(dict(arm=(24, 132)), 108, 10)], [disc(.13)], [hill])
own("bw co i ab od", "Decline Twisting Sit-Up", [sloped(BEHIND_HEAD), sloped(dict(grip=(-.03, .2), flare=.75, arm2=(74, 40)), 116, 14)], [], [hill])
own("ot co b ab -", "Plate Sit-Up", rises(CROSSED, 104), [disc(.14)])
own("ot co i ab,sh -", "Overhead Plate Sit-Up", rises(OVERHEAD, 96), [disc(.14)])
own("db co b ab -", "Dumbbell Sit-Up", rises(CROSSED, 104), [along(0, .1)])
own("db co i ab,sh tr", "Dumbbell Sit-Up and Press", [Side(hip=(0, .11), torso=180, foot=(.42, A), **CROSSED), Side(hip=(0, .11), torso=104, curl=8, foot=(.42, A), **CROSSED), Side(hip=(0, .11), torso=94, foot=(.42, A), arm=(174, 0))], [two(dumbbell)])
own("kb co i ab,sh tr", "Kettlebell Sit-Up and Press", [Side(hip=(0, .11), torso=180, foot=(.42, A), **CROSSED), Side(hip=(0, .11), torso=104, curl=8, foot=(.42, A), **CROSSED), Side(hip=(0, .11), torso=94, foot=(.42, A), arm=(174, 0))], [kettlebell(0, "arm")])
own("bb co a ab,sh tr", "Barbell Sit-Up", [Side(hip=(0, .11), torso=180, foot=(.42, A), arm=(90, 0)), Side(hip=(0, .11), torso=92, foot=(.42, A), arm=(176, 0))], [barbell(.15)])
own("ot co b ab -", "Medicine Ball Sit-Up", rises(CROSSED, 104), [med_ball()])
own("ot co i ab,ch sh", "Medicine Ball Sit-Up Throw", [Side(hip=(0, .11), torso=176, foot=(.42, A), arm=(170, 10)), Side(hip=(0, .11), torso=90, foot=(.42, A), arm=(92, 4)), Side(hip=(0, .11), torso=88, foot=(.42, A), arm=(88, 0))], [thrown((1.0, 1.0), (1.25, 1.1), hold=.55)], [wall(1.42)])
own("bw co b ab -", "Butterfly Sit-Up", [Side(hip=(0, .11), torso=180, leg=(20, 58, 40), arm=(176, 4)), Side(hip=(0, .11), torso=78, curl=22, foot=(.34, .07), toes=30, arm=(70, 6))])
own("bw co i ab ha", "Straight-Leg Sit-Up", [Side(torso=180, leg=(2, 2, 0), hip=(0, .11), **OVERHEAD), long_sit(84, curl=20, arm=(84, 4))])
own("bw co i ab od", "Twisting Sit-Up", [Side(hip=(0, .11), torso=180, foot=(.42, A), **BEHIND_HEAD), Side(hip=(0, .11), torso=108, curl=14, foot=(.42, A), grip=(-.03, .2), flare=.3, arm2=(74, 60))])
own("bw co i ab qu", "Sprinter Sit-Up", [Side(torso=180, leg=(2, 2, 60), arm=(20, 80), **legs_out), Side(torso=108, curl=8, leg=(132, 118), foot2=(.84, .1), toes2=60, arm=(-30, 90), arm2=(70, 80), **legs_out)])
ghd = [line((.1, .78), (-.12, .74), width=.14), post(0, .7, .06), line((.72, .84), (.72, .7), width=.12), line((0, .3), (.74, .3), width=.05), post(.74, .82)]
own("bw co a ab qu", "GHD Sit-Up", [Side(hip=(0, .92), torso=214, curl=-20, foot=(.8, .92), toes=95, arm=(176, 4)), Side(hip=(0, .92), torso=84, curl=16, foot=(.8, .92), toes=95, arm=(84, 4))], [], ghd)
own("bw co b ab - 30", "V-Sit Hold | Boat Hold", [Side(hip=(0, .12), torso=128, curl=6, leg=(86, 4, 50), arm=(60, 4)), Side(hip=(0, .12), torso=127, curl=6, leg=(88, 4, 50), arm=(60, 4))])
own("bw co b ab - 30", "Bent-Knee Boat Hold", [Side(hip=(0, .12), torso=122, curl=6, leg=(108, 60, 10), arm=(62, 4)), Side(hip=(0, .12), torso=121, curl=6, leg=(110, 60, 10), arm=(62, 4))])
own("bw co i ab ha", "V-Up", [Side(torso=180, leg=(2, 2, 60), **OVERHEAD, **legs_out), Side(torso=124, curl=14, leg=(106, 4, 50), arm=(72, 4), **legs_out)])
own("bw co i ab ha", "Single-Leg V-Up", [Side(torso=180, leg=(2, 2, 60), leg2=(2, 2, 60), **OVERHEAD, **legs_out), Side(torso=130, curl=14, leg=(104, 4, 50), leg2=(50, 2, 60), arm=(74, 4), **legs_out)])
own("ot co a ab ha", "Weighted V-Up", [Side(torso=180, leg=(2, 2, 60), **OVERHEAD, **legs_out), Side(torso=124, curl=14, leg=(106, 4, 50), arm=(72, 4), **legs_out)], [med_ball()])
own("bw co b ab -", "Tuck-Up", [Side(torso=176, curl=8, leg=(8, 2, 60), arm=(150, 4), **legs_out), Side(torso=116, curl=14, leg=(98, 118, 20), arm=(44, 20), **legs_out)])
own("bw co b ab qu", "Seated In-and-Out", [Side(hip=(0, .12), torso=132, leg=(60, 6, 50), hand=(-.3, .05)), Side(hip=(0, .12), torso=112, leg=(118, 116, 20), hand=(-.3, .05))])
own("bw co i ab,qu -", "Seated Pike Leg Lift", [Side(hip=(0, .11), torso=80, leg=(100, 2, 60), hand=(.3, .05)), Side(hip=(0, .11), torso=80, leg=(122, 2, 60), hand=(.3, .05))])

# Legs up, on the back
FLAT = dict(**back_flat, **AT_SIDES)
own("bw co b ab -", "Lying Leg Raise", [Side(**FLAT, leg=(4, 2, 40)), Side(**FLAT, leg=(88, 2, 30))])
own("bw co b ab -", "Lying Single-Leg Raise", [Side(**FLAT, leg=(4, 2, 40)), Side(**FLAT, leg=(88, 2, 30), leg2=(4, 2, 40))])
own("bw co i ab -", "Leg Raise with Hip Lift", [Side(**FLAT, leg=(4, 2, 40)), Side(**FLAT, leg=(88, 2, 30)), Side(hip=(-.02, .34), torso=208, curl=22, leg=(66, 2, 30), arm=(-26, 4))])
own("ot co i ab -", "Weighted Lying Leg Raise", [Side(**FLAT, leg=(4, 2, 40)), Side(**FLAT, leg=(88, 2, 30))], [shape("front", "dot", .085, lambda f: [f.legs[0]["joints"][2]])])
own("bw co b ab - 20", "Leg Raise Hold", [Side(**FLAT, leg=(14, 2, 50)), Side(**FLAT, leg=(16, 2, 50))])
own("bw co b ab -", "Lying Toe Tap", [Side(**FLAT, leg=(90, 90)), Side(**FLAT, leg=(56, 90, 20), leg2=(90, 90)), Side(**FLAT, leg=(90, 90)), Side(**FLAT, leg=(90, 90), leg2=(56, 90, 20))], loop=True)
own("bw co b ab -", "Lying Scissor Legs", [Side(**FLAT, leg=(64, 2, 40), leg2=(12, 2, 50)), Side(**FLAT, leg=(12, 2, 50), leg2=(64, 2, 40))])
own("bw co i ab -", "Double-Leg Lying Circle", [Side(**FLAT, leg=(14, 2, 50)), Side(**FLAT, leg=(50, 2, 40)), Side(**FLAT, leg=(84, 2, 30)), Side(**FLAT, leg=(44, 2, 40))], loop=True)
own("bw co i ab -", "Bench Reverse Crunch", [on_top(leg=(84, 96)), Side(hip=(-.02, .7), torso=198, curl=18, leg=(128, 96), hand=(-.62, .43))], [], flat_bench)
own("ot co i ab -", "Medicine Ball Reverse Crunch", [Side(**FLAT, leg=(74, 90)), Side(hip=(-.02, .24), torso=196, curl=16, leg=(126, 96), arm=(-14, 4))], [shape("front", "dot", .11, lambda f: [plus(f.legs[0]["joints"][1], (.04, -.12))])])
flag = lambda t, bend=2: Side(hip=plus((-.42, .56), way(t, .44)), torso=t + 180, head=0, leg=(0, bend, 60), hand=(-.62, .43))
own("bw co a ab ub,gl", "Dragon Flag", [flag(8), flag(64)], [], flat_bench)
own("bw co a ab ub,gl", "Negative Dragon Flag", [flag(78), flag(6)], [], flat_bench)
tempo("Negative Dragon Flag", 2.2, rest=.2)
own("bw co a ab ub,gl", "Tuck Dragon Flag", [flag(10, 128), flag(62, 128)], [], flat_bench)


own("bw co i ab od", "Lying Windshield Wiper", [Front(hip=(0, 0), arm=(90, 92), leg=(s * 58 + 2, s * 58 + 2, .9, .9), leg2=(-s * 58 + 2, -s * 58 + 2, .9, .9)) for s in (1, -1)], floor=False)
own("bw co b ab od", "Bent-Knee Windshield Wiper", [Front(hip=(0, 0), arm=(90, 92), leg=(s * 66 + 4, s * 10, .85, .8), leg2=(-s * 66 + 4, -s * 10, .85, .8)) for s in (1, -1)], floor=False)

# Dead bug, bird dog, hollow and arch
bug = dict(arm=(90, 0), leg=(90, 90))
own("bw co b ab -", "Dead Bug Heel Tap", [Side(**back_flat, **bug), Side(**back_flat, arm=(90, 0), leg=(52, 90), leg2=(90, 90))])
own("bw co b ab - 30", "Dead Bug Hold", [Side(**back_flat, **bug), Side(**back_flat, arm=(91, 0), leg=(91, 90))])
own("db co i ab sh", "Weighted Dead Bug", [Side(**back_flat, **bug), Side(**back_flat, arm=(168, 4), arm2=(90, 0), leg=(90, 90), leg2=(12, 6))], [two(dumbbell)])
own("bd co i ab la", "Band Dead Bug", [Side(**back_flat, arm=(80, 0), leg=(90, 90)), Side(**back_flat, arm=(80, 0), leg=(90, 90), leg2=(12, 6))], [shape("front", "line", .03, lambda f: [(-1.15, .7), hand()(f)]), roller(hand(), .035, layer=GEAR)], [post(-1.17, .9)])
own("ot co i ab sh", "Stability Ball Dead Bug", [Side(**back_flat, **bug), Side(**back_flat, arm=(168, 4), arm2=(90, 0), leg=(90, 90), leg2=(12, 6))], [], [dot(.14, .78, .2)])
own("kb co i ab la", "Dead Bug Pullover", [Side(**back_flat, **bug), Side(**back_flat, arm=(160, 4), leg=(90, 90), leg2=(12, 6))], [kettlebell(0, "arm")])
bird = lambda **k: Side(hip=(-.02, .49), torso=6, foot=(-.45, .06), toes=186, foot2=None, hand=(.46, .045), **k)
own("bw co b lb,ab gl 20", "Bird Dog Hold", [bird(leg2=(-4, 4, 30), arm2=(174, 2)), bird(leg2=(-6, 4, 30), arm2=(176, 2))])
own("bw co b ab,lb gl", "Bird Dog Crunch", [bird(leg2=(-4, 4, 30), arm2=(174, 2)), Side(hip=(-.02, .5), torso=6, curl=22, foot=(-.45, .06), toes=186, foot2=None, hand=(.46, .045), leg2=(118, 118), arm2=(50, 100))])
own("db co i ab,lb gl,sh", "Weighted Bird Dog", [Side(**all_four), bird(leg2=(-4, 4, 30), arm2=(174, 2))], [dumbbell(1)])
own("bw co i ab -", "Hollow Rock", [Side(hip=(0, .12), torso=170, curl=18, arm=(166, 4), leg=(20, 2, 60)), Side(hip=(0, .12), torso=184, curl=22, arm=(166, 4), leg=(6, 2, 60))])
tempo("Hollow Rock", .45, rest=.02)
own("bw co b ab - 20", "Tuck Hollow Hold", [Side(hip=(0, .12), torso=176, curl=26, arm=(54, 4), leg=(94, 104)), Side(hip=(0, .12), torso=176, curl=28, arm=(54, 4), leg=(96, 104))])
own("bw co i ab -", "Hollow Flutter Kick", [Side(hip=(0, .12), torso=176, curl=22, arm=(162, 4), leg=(22, 2, 60), leg2=(8, 2, 60)), Side(hip=(0, .12), torso=176, curl=22, arm=(162, 4), leg=(8, 2, 60), leg2=(22, 2, 60))])
tempo("Hollow Flutter Kick", .3, rest=.02)
arch = lambda t=8, l=-10, arm=(170, 2), **k: Side(hip=(0, .12), torso=t, curl=-14, leg=(l, 2, 60), arm=arm, **k)
own("bw co b lb,gl ub 20", "Superman Hold | Arch Hold", [arch(), arch(9, -11)])
own("bw co i lb,gl ub", "Arch Rock", [arch(16, -2), arch(0, -18)])
tempo("Arch Rock", .45, rest=.02)
own("bw co b lb,ub gl,la", "Superman Pull", [arch(), arch(10, -10, (40, 124))])
own("bw co b lb,gl ub", "Alternating Superman | Swimmer", [Side(hip=(0, .12), torso=6, curl=-10, leg=(-12, 2, 60), leg2=(0, 0, 60), arm=(150, 2), arm2=(178, 2)), Side(hip=(0, .12), torso=6, curl=-10, leg2=(-12, 2, 60), leg=(0, 0, 60), arm2=(150, 2), arm=(178, 2))])
own("bw co b lb gl", "Prone Back Extension", [belly(arm=(4, 4)), Side(hip=(0, .11), torso=14, curl=-16, leg=(0, 0, 60), arm=(6, 4))])
own("bw co b lb,ub gl", "Prone Cobra", [belly(arm=(20, 4)), Side(hip=(0, .11), torso=14, curl=-16, leg=(0, 0, 60), arm=(-20, 4))])

# Hanging and on bars
bent_ = (100, 104)
own("pu co b ab fo", "Hanging Knee Raise", [hanging((2, 6, 40)), hanging(bent_, 94)], [], HB)
own("pu co i ab od,fo", "Hanging Twisting Knee Raise", [hanging((2, 6, 40)), Side(hip=(.02, 1.04), torso=96, hand=(.06, HIGH), leg=(106, 104), leg2=(84, 100))], [], HB)
own("pu co i ab fo", "Single-Leg Hanging Raise", [hanging((2, 6, 40)), Side(hip=(.02, 1.04), torso=94, hand=(.06, HIGH), leg=(92, 4, 30), leg2=(2, 6, 40))], [], HB)
own("pu co a ab la,fo", "Toes to Bar", [hanging((2, 6, 40)), hanging((166, 4, 30), 122, (.2, 1.18), 16)], [], HB)
own("pu co i ab la,fo", "Knees to Elbows", [hanging((2, 6, 40)), hanging((146, 124), 124, (.2, 1.18), 20)], [], HB)
own("pu co i ab fo,qu 15", "Hanging L-Sit", [hanging((90, 2, 40), 94), hanging((92, 2, 40), 94)], [], HB)
own("pu co b ab fo 15", "Hanging Knee Raise Hold", [hanging(bent_, 94), hanging((102, 104), 94)], [], HB)
own("db co a ab fo", "Weighted Hanging Knee Raise", [hanging((2, 6, 40)), hanging(bent_, 94)], [shape("front", "dot", .075, lambda f: [plus(f.legs[0]["joints"][3], (0, -.02))])], HB)
own("ot co a ab fo", "Weighted Hanging Leg Raise", [hanging((2, 6, 40)), hanging((92, 4, 30), 98)], [shape("front", "dot", .075, lambda f: [plus(f.legs[0]["joints"][3], (0, -.02))])], HB)
own("pu co i ab qu", "Hanging Bicycle", [Side(hip=(.02, 1.04), torso=94, hand=(.06, HIGH), leg=(104, 104), leg2=(48, 30)), Side(hip=(.02, 1.04), torso=94, hand=(.06, HIGH), leg2=(104, 104), leg=(48, 30))], [], HB)
own("pu co i ab qu", "Hanging Flutter Kick", [Side(hip=(.02, 1.04), torso=94, hand=(.06, HIGH), leg=(72, 2, 40), leg2=(44, 2, 40)), Side(hip=(.02, 1.04), torso=94, hand=(.06, HIGH), leg2=(72, 2, 40), leg=(44, 2, 40))], [], HB)
tempo("Hanging Flutter Kick | Hanging Bicycle", .4, rest=.02)
slung = many(shape("front", "line", .035, lambda f: [(.0, HIGH), f.arms[0]["joints"][1]]), shape("front", "line", .07, lambda f: [plus(f.arms[0]["joints"][1], (-.06, -.03)), plus(f.arms[0]["joints"][1], (.06, -.03))]))
in_slings = lambda leg, t=92: Side(hip=(-.02, .98), torso=t, arm=(92, 80), leg=leg)
own("ot co i ab fo", "Ab Strap Leg Raise", [in_slings((2, 6, 40)), in_slings((92, 4, 30), 96)], [slung], HB)
own("ot co b ab fo", "Ab Strap Knee Raise", [in_slings((2, 6, 40)), in_slings((102, 104), 96)], [slung], HB)
own("bw co i ab qu,fo", "Straight-Leg Raise on Parallel Bars", [resting((4, 6, 40)), resting((92, 4, 40))], [], on_bars)
own("bw co i ab od", "Twisting Knee Raise on Parallel Bars", [resting((4, 6, 40)), Side(hip=(-.02, .95), torso=90, arm=(4, 88), leg=(104, 100), leg2=(82, 96))], [], on_bars)
own("bw co i ab qu,fo 15", "Leg Raise Hold on Parallel Bars", [resting((90, 4, 40)), resting((92, 4, 40))], [], on_bars)
own("bw co b ab tr 15", "Tuck L-Sit", [Side(hip=(-.02, .42), torso=92, hand=(.02, .37), leg=(98, 110)), Side(hip=(-.02, .43), torso=92, hand=(.02, .37), leg=(100, 110))], [], par)
own("bw co i ab tr,qu 15", "One-Leg L-Sit", [Side(hip=(-.02, .42), torso=92, hand=(.02, .37), leg=(88, 2, 40), leg2=(98, 110)), Side(hip=(-.02, .43), torso=92, hand=(.02, .37), leg=(91, 2, 40), leg2=(98, 110))], [], par)
own("bw co a ab tr,qu 10", "Floor L-Sit", [Side(hip=(0, .13), torso=94, hand=(.04, .06), leg=(90, 2, 50)), Side(hip=(0, .135), torso=94, hand=(.04, .06), leg=(92, 2, 50))])
own("bw co a ab tr,ad 10", "Straddle L-Sit", [Front(hip=(0, .2), arm=((.2, .42), (.17, .06)), leg=((.34, .24), (.7, .3))), Front(hip=(0, .21), arm=((.2, .43), (.17, .06)), leg=((.34, .26), (.7, .33)))])
own("bw co a ab tr,qu 8", "V-Sit", [Side(hip=(0, .16), torso=122, hand=(-.08, .06), leg=(88, 2, 50)), Side(hip=(0, .165), torso=122, hand=(-.08, .06), leg=(90, 2, 50))])

# Rolling out
own("ot co a ab,la sh", "Standing Ab Wheel Rollout", [Side(hip=(.42, .8), torso=-46, foot=(0, .12), toes=-20, hand=(.84, .12)), Side(hip=plus((0, .175), way(9, .846)), torso=7, foot=(0, .175), toes=-60, hand=(1.8, .12))], [wheel])
own("ot co i ab,la sh 15", "Ab Wheel Hold", [rolled[1], Side(hip=(.27, .375), torso=-1, foot=(-.42, .06), toes=186, hand=(1.29, .12))], [wheel])
own("bd co b ab,la sh", "Band Assisted Ab Wheel Rollout", rolled, [wheel, shape("behind", "line", .03, lambda f: [(-.7, 1.7), f.at(-.1, 0)])], [post(-.72, 1.8)])
own("ot co b ab,la sh", "Ab Wheel Rollout to a Wall", [rolled[0], Side(hip=(.16, .42), torso=4, foot=(-.42, .06), toes=186, hand=(1.12, .12))], [wheel], [wall(1.3)])
own("db co i ab,la sh", "Dumbbell Rollout", rolled, [many(shape("front", "dot", .1, lambda f: [(hand()(f)[0], .11)]), shape("front", "dot", .035, lambda f: [(hand()(f)[0], .11)], layer="gap"))])
own("ot co i ab,la sh", "Kneeling Slide Rollout", [Side(hip=(-.02, .49), torso=12, curl=8, foot=(-.42, .06), toes=186, hand=(.52, .08)), Side(hip=(.28, .35), torso=-3, foot=(-.42, .06), toes=186, hand=(1.3, .08))], [shape("front", "line", .05, lambda f: [(hand()(f)[0] - .09, .03), (hand()(f)[0] + .09, .03)], layer=PROP)])

# Turning
TWIST = [twisted(1, .24, lean=6), twisted(-1, .24, lean=6)]
own("kb co b ab od", "Kettlebell Russian Twist", TWIST, [KB])
own("db co b ab od", "Dumbbell Russian Twist", TWIST, [shape("front", "line", .035, lambda f: [plus(middle(f), (-.1, 0)), plus(middle(f), (.1, 0))]), shape("front", "line", .1, lambda f: [plus(middle(f), (-.1, .02)), plus(middle(f), (-.1, -.02))]), shape("front", "line", .1, lambda f: [plus(middle(f), (.1, .02)), plus(middle(f), (.1, -.02))])])
own("ot co b ab od", "Medicine Ball Russian Twist", TWIST, [shape("front", "dot", .13, lambda f: [middle(f)])])
raised_ = lambda s: Front(hip=(0, .14), size=.86, lean=90 - s * 6, leg=((.2, .44), (.16, .5)), **{k: v for k, v in zip(("arm", "arm2"), ((((.34, .48), (.44, .26)), ((-.04, .42), (-.36, .28))) if s > 0 else (((-.04, .42), (-.36, .28)), ((.34, .48), (.44, .26)))))})
own("bw co i ab od", "Russian Twist with Feet Up", [raised_(1), raised_(-1)])
own("ot co i ab od", "Weighted Russian Twist with Feet Up", [raised_(1), raised_(-1)], [shape("front", "dot", .12, lambda f: [middle(f)])])
own("bd co b ab od", "Band Russian Twist", TWIST, [shape("behind", "line", .03, lambda f: [(0, .1), middle(f)])])
CHOP, LIFT = [swung(1, 1.52, .5), swung(-1, .72, .44)], [swung(1, .72, .44), swung(-1, 1.52, .5)]
BALL = [shape("front", "dot", .13, lambda f: [middle(f)])]
one_bell = [shape("front", "dot", .09, lambda f: [middle(f)]), shape("front", "dot", .03, lambda f: [middle(f)], layer="gap")]
tight = lambda x, y: [shape("front", "line", .03, lambda f: [(x, y), middle(f)]), shape("front", "dot", .04, lambda f: [middle(f)])]
own("ot co b ab od,sh", "Medicine Ball Wood Chop", CHOP, BALL)
own("ot co b ab od,sh", "Medicine Ball Diagonal Lift", LIFT, BALL)
own("db co b ab od,sh", "Dumbbell Wood Chop", CHOP, one_bell)
own("db co b ab od,sh", "Dumbbell Diagonal Lift", LIFT, one_bell)
own("ot co b ab od,sh", "Plate Wood Chop", CHOP, [shape("front", "ring", .14, lambda f: [middle(f)]), shape("front", "dot", .03, lambda f: [middle(f)])])
own("bd co b ab od,sh", "Band Wood Chop", CHOP, tight(1.05, 1.9), [post(1.07, 1.95)])
own("bd co b ab od,sh", "Band Diagonal Lift", LIFT, tight(1.05, .12), [post(1.07, .5)])
ACROSS = [swung(1, 1.16, .5), Front(arm=((.17, 1.12), (.03, 1.2)), **wide_legs), swung(-1, 1.16, .5)]
own("cb co b ab od", "Standing Cable Twist", ACROSS, cable_x(1.15, 1.2), [column(1.15, 1.2)])
own("bd co b ab od", "Standing Band Twist", ACROSS, tight(1.1, 1.2), [post(1.12, 1.5)])
knee_legs = dict(leg=((.12, .08), (.13, .07), 1, 1, (.02, -.02)), hip=(0, .5))
half_legs = dict(leg=((.2, .5), (.22, A)), leg2=((.13, .08), (.14, .07), 1, 1, (.02, -.02)), hip=(0, .5))


def swung_low(s, y, legs, x=.5):
    near_, far_ = ((.34, (y + .86) / 2 + .02), (x, y)), ((-.1, (y + .82) / 2), (-x + .1, y + .01))
    arms = (near_, far_) if s > 0 else (far_, near_)
    return Front(arm=arms[0], arm2=arms[1], lean=90 - s * 5, **legs)


for name, legs in (("Tall-Kneeling", knee_legs), ("Half-Kneeling", half_legs)):
    own("cb co b ab od,sh", f"{name} Cable Chop", [swung_low(1, 1.12, legs, .46), swung_low(-1, .5, legs, .42)], cable_x(1.1, 1.8), [column(1.1, 1.8)])
    own("cb co b ab od,sh", f"{name} Cable Lift", [swung_low(1, .5, legs, .42), swung_low(-1, 1.12, legs, .46)], cable_x(1.1, .12), [column(1.1, .12)])
    for kind, code, gear, props in (("Cable", "cb", cable_x(1.1, .8), [column(1.1, .8)]), ("Band", "bd", tight(1.08, .8), [post(1.1, 1.1)])):
        own(f"{code} co b ab od", f"{name} {kind} Pallof Press", [Front(arm=((.2, .7), (.02, .84)), **legs), Front(arm=((.14, .74), (.03, .72)), size=.9, **legs)], gear, props)
own("ot co i ab od,sh", "Half-Kneeling Landmine Rotation", [swung_low(1, .62, half_legs, .46), swung_low(-1, .62, half_legs, .46)], [many(shape("front", "line", .04, lambda f: [(0, .06), middle(f), plus(middle(f), (0, .1))]), shape("front", "ring", .13, lambda f: [middle(f)]))])
beside = many(line((-.6, .02), (-.6, 1.6), width=.05))
own("bd co b ab od", "Band Pallof Press", [side_step(arm=(4, 118)), side_step(arm=(82, 4))], [shape("behind", "line", .03, lambda f: [(-.55, 1.28), hand()(f)]), roller(hand(), .035, layer=GEAR)], [beside])
away = [line((-.6, .02), (-.6, 1.95), width=.07), dot(-.55, 1.28, .05)]
wire_ = [shape("behind", "line", .018, lambda f: [(-.55, 1.28), hand()(f)]), shape("front", "dot", .045, lambda f: [hand()(f)])]
own("cb co b ab od 20", "Pallof Hold", [side_step(arm=(82, 4)), side_step(arm=(81, 4))], wire_, away)
own("cb co i ab,sh od", "Overhead Pallof Press", [side_step(arm=(20, 130)), side_step(arm=(172, 2))], wire_, away)
own("cb co i ab,qu gl", "Pallof Press with Squat", [side_step(arm=(82, 4)), low(76, (-.2, .52), arm=(82, 4))], wire_, away)
own("cb co i ab od", "Split-Stance Pallof Press", [split_stand(88, arm=(4, 118)), split_stand(88, arm=(82, 4))], wire_, away)
own("mc co b ab od", "Seated Torso Rotation Machine", [turned(.9), turned(-.9)], [shape("front", "line", .07, lambda f: [f.arms[0][2], f.arms[1][2]], layer=PROP)], [*fseat, line((0, .5), (0, 1.3), width=.2)])
own("ot co b ab od", "Standing Stick Twist", [Front(hip=(0, .925), arm=(40, 158, .75 - s * .2, .85), arm2=(40, 158, .75 + s * .2, .85)) for s in (.9, -.9)], [long_bar(.62, 0)])
own("ot co b ab od", "Standing Medicine Ball Twist", [swung(1, 1.12, .46), swung(-1, 1.12, .46)], BALL)
own("ot co i ab,od sh", "Rotational Medicine Ball Slam", [swung(1, 1.4, .4), Front(arm=((.2, 1.36), (.05, 1.66)), **wide_legs), swung(-1, .7, .44)], [thrown((-.62, .13), hold=.75)])
own("ot co i ab,od sh", "Medicine Ball Side Toss", [swung(-1, 1.0, .5), swung(1, 1.12, .5)], [thrown((1.0, 1.24), (1.2, 1.2), hold=.6)], [wall(1.38)])
own("cb co i ab od", "Seated Cable Twist", [Front(hip=(0, .53), leg=((.24, .5), (.26, A)), arm=((.34, .92), (.5, .82)), arm2=((-.1, .9), (-.38, .84))), Front(hip=(0, .53), leg=((.24, .5), (.26, A)), arm=((-.1, .9), (-.38, .84)), arm2=((.34, .92), (.5, .82)))], cable_x(1.1, .85), [*fseat, column(1.1, .85)])

# Bending to the side
leaning = lambda s, arm, arm2: Front(lean=90 - s, hip=(0, .925), arm=arm, arm2=arm2)
near_head = lambda s: ((.34 - s * .008, 1.55 + s * .003), (.09 - s * .012, 1.64))
SB = [to_head(-6), to_head(26)]
own("kb co b ab od", "Kettlebell Side Bend", SB, [shape("front", "dot", .09, lambda f: [plus(f.arms[0][2], (0, -.1))])])
own("ot co b ab od", "Plate Side Bend", SB, [shape("front", "line", .05, lambda f: [f.arms[0][2], plus(f.arms[0][2], (0, -.28))])])
own("bd co b ab od", "Band Side Bend", SB, [shape("middle", "line", .03, lambda f: [(.12, .04), f.arms[0][2]])])
own("cb co b ab od", "Low Cable Side Bend", SB, [shape("middle", "line", .018, lambda f: [(.95, .12), f.arms[0][2]]), bell(0, flat=False)], [column(.95, .12)])
own("db co i ab od,sh", "Overhead Dumbbell Side Bend", [leaning(0, (172, 176), (172, 176)), leaning(24, (148, 152), (196, 200)), leaning(0, (172, 176), (172, 176)), leaning(-24, (196, 200), (148, 152))], [bell(0), bell(1)], loop=True)
crunched = lambda s: Front(lean=90 - s, hip=(0, .925), arm=near_head(-s), arm2=(30, -28, .9, .9), leg=((.12, .5), (.13, A)) if s < 4 else ((.42, .94), (.3, .58)), leg2=((.12, .5), (.13, A)))
own("bw co b ab od", "Standing Side Crunch", [crunched(0), crunched(16)])
own("bw co b ab od,qu", "Standing Elbow to Knee", [Front(lean=90, hip=(0, .925), arm=near_head(0), arm2=near_head(0), leg=((.12, .5), (.13, A))), Front(lean=84, hip=(0, .925), arm=near_head(0), arm2=((.0, 1.3), (-.02, 1.5)), leg=((.02, 1.0), (.08, .62)), leg2=((.12, .5), (.13, A)))])
own("bw co b ab qu", "Standing Bicycle Crunch", [up(**BEHIND_HEAD), Side(hip=(0, .925), torso=78, curl=26, foot=(0, A), leg2=(108, 110), **BEHIND_HEAD)])
own("bw co b ab qu", "Standing Knee Raise", [up(arm=(150, 10)), Side(hip=(0, .925), torso=90, foot=(0, A), leg2=(104, 104), arm=(40, 60))])
on_side_bench = [line((-.3, .8), (.14, .8), width=.12), post(-.06, .76, .06), line((.62, .24), (.86, .12), width=.05)]
roman = lambda lean, arm: Front(hip=(-.06, .94), lean=lean, arm=arm, arm2=(20, 120, .9, .8), leg=((.26, .6), (.62, .24)), leg2=((-.2, .56), (-.56, .2)))
own("bw co i ab od", "45° Side Bend", [roman(196, (24, 130, .9, .8)), roman(146, (24, 130, .9, .8))], [], on_side_bench)
own("ot co i ab od", "Weighted 45° Side Bend", [roman(196, (50, 60, .7, .7)), roman(146, (50, 60, .7, .7))], [shape("front", "ring", .13, lambda f: [f.arms[0][2]]), shape("front", "dot", .03, lambda f: [f.arms[0][2]])], on_side_bench)

# Getting up from the ground with a weight in the air
half_up = [Side(hip=(0, .11), torso=180, foot=(.42, A), foot2=(.8, .1), toes2=70, arm=(90, 0), arm2=(-30, 4)), Side(hip=(0, .11), torso=142, curl=8, foot=(.42, A), foot2=(.8, .1), toes2=70, arm=(128, 0), arm2=(-46, 60)), Side(hip=(0, .11), torso=104, foot=(.42, A), foot2=(.8, .1), toes2=70, arm=(166, 0), arm2=(-34, 4))]
own("kb co i ab,sh gl,tr", "Half Kettlebell Get-Up", half_up, [kettlebell(0, "arm")])
own("db co i ab,sh gl,tr", "Half Dumbbell Get-Up", half_up, [dumbbell()])
whole_up = [*half_up, Side(hip=(.02, .4), torso=128, foot=(.42, A), foot2=(.8, .1), toes2=70, arm=(142, 0), arm2=(-38, 4)), half_kneel(arm=(172, 0), arm2=(10, 20)), up(arm=(174, 0), arm2=(10, 20))]
own("db co i ab,sh gl,qu", "Dumbbell Turkish Get-Up", whole_up, [dumbbell()])
own("bw co b ab,sh gl,qu", "Bodyweight Turkish Get-Up", whole_up)
own("kb co i sh,ab ub", "Kettlebell Arm Bar", [Side(hip=(0, .11), torso=180, foot=(.42, A), arm=(90, 0), arm2=(174, 4)), Side(hip=(0, .13), torso=180, leg=(4, 4, 40), leg2=(60, 90, 40), arm=(94, 0), arm2=(174, 4))], [kettlebell(0, "arm")])
