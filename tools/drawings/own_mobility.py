"""Mobility, stretches, foam rolling and breathing that we added ourselves."""
import math

from figure import ANKLE as A, Front, Side, mix, plus, way
from gear import *
from stances import *
from moves_run import stride, wall
from moves_stretch import *  # after the general ones, because some names mean something else there
from register import ALL, like, own, tempo
from stances import front, kneel, long_sit, split_stand

before = set(ALL)
four = Side(hip=(-.02, .49), torso=6, **c4)
crossed = dict(hip=(0, .12), leg=((.36, .16), (-.08, .09)))
quick = []


def fast(names, pace=.6, rest=.15):
    quick.append((names, pace, rest))


# Hips
own("bw st b gl,ad qu", "90/90 Hip Switch", [Front(hip=(0, .13), leg=((.4, .14), (.24, .1)), leg2=((.36, .24), (.44, .09)), arm=(30, 24)), Front(hip=(0, .13), leg=((.26, .42), (.3, .09)), arm=(30, 24)), Front(hip=(0, .13), leg2=((.4, .14), (.24, .1)), leg=((.36, .24), (.44, .09)), arm=(30, 24))])
own("bw st b gl ad", "90/90 Hip Stretch", [Front(hip=(0, .13), leg=((.4, .14), (.24, .1)), leg2=((.36, .24), (.44, .09)), arm=(20, 14)), Front(hip=(.03, .13), size=.6, leg=((.4, .14), (.24, .1)), leg2=((.36, .24), (.44, .09)), arm=((.3, .24), (.12, .06)))])
own("bw st b gl,od ad", "Standing Hip Controlled Rotation", [Side(hip=(0, .925), foot2=(0, A), leg=g, arm=(20, 20)) for g in ((10, 40), (94, 100), (60, 100), (-24, 80))], loop=True)
own("bw st b gl,od lb", "Kneeling Hip Controlled Rotation", [Side(**all4, leg=(80, 84)), Side(**all4, leg=(118, 120)), Side(**all4, leg=(40, 90)), Side(**all4, leg=(0, 80))], loop=True)
own("bw st b ad gl", "Frog Stretch", [Side(hip=(-.02, .42), torso=8, foot=(-.42, .06), toes=186, arm=(82, 90)), Side(hip=(-.24, .3), torso=2, foot=(-.42, .06), toes=186, arm=(100, 88))])
own("bw st b ad gl", "Rocking Frog Stretch", [Side(hip=(.02, .46), torso=4, foot=(-.42, .06), toes=186, arm=(74, 90)), Side(hip=(-.28, .28), torso=6, foot=(-.42, .06), toes=186, arm=(112, 82))])
side_out = dict(leg=((.42, .3), (.74, .1)), leg2=((.12, .08), (.13, .07), 1, 1, (.02, -.02)))
own("bw st b ad ha", "Adductor Rock Back | Kneeling Adductor Stretch", [Front(hip=(0, .5), size=.4, arm=((.26, .36), (.2, .05)), **side_out), Front(hip=(-.08, .4), size=.3, arm=((.32, .3), (.28, .05)), leg=((.46, .26), (.82, .1)), leg2=((.1, .08), (.12, .07), 1, 1, (.02, -.02)))])
own("bw st b ad qu,gl", "Side Lunge Stretch", [Front(hip=(0, .8), leg=(32, 32), arm=(26, -30, .85, .85)), Front(hip=(-.2, .56), size=.9, leg=((.5, .34), (.84, .08)), leg2=((.32, .5), (.28, A)), arm=((.3, .72), (.1, .62)))])
own("bw st b ha,gl qu", "Leg Swing Front to Back", [Side(hip=(0, .925), foot2=(0, A), leg=(-36, 20, 30), hand2=(.42, 1.1), arm=(20, 20)), Side(hip=(0, .925), foot2=(0, A), leg=(76, 6, 0), hand2=(.42, 1.1), arm=(-20, 20))], [], [post(.44, 1.2)], loop=True)
own("bw st b ad,od gl", "Leg Swing Side to Side", [Front(hip=(0, .925), leg=(-26, -26), leg2=(4, 2), arm=(60, 60)), Front(hip=(0, .925), leg=(52, 52), leg2=(4, 2), arm=(60, 60))], loop=True)
fast("Leg Swing Front to Back | Leg Swing Side to Side", .45, 0)
own("bw st b gl lb", "Walking Knee Hug", [up(), Side(hip=(0, .94), foot2=(0, A), leg=(116, 122), hand=(.34, 1.1))])
own("bw st b qu gl", "Walking Quad Pull", [up(), Side(hip=(0, .925), torso=88, foot2=(0, A), leg=(-10, 142, 20), hand=(-.18, .88), arm2=(168, 4))])
own("bw st b gl,od lb", "Walking Leg Cradle", [front(), Front(hip=(0, .925), leg2=(2, 1), leg=((.36, .92), (.02, .86)), arm=((.36, 1.12), (.3, .9)), arm2=((.3, 1.08), (.02, .9)))])
own("bw st b ha ca", "Walking High Kick | Frankenstein Walk", [Side(hip=(0, .9), foot=(.2, A), foot2=(-.2, A + .03), toes2=-20, arm=(88, 2)), Side(hip=(0, .925), foot2=(0, A), leg=(90, 4, 0), arm=(80, 2))])
own("bw st b qu,gl lb", "Walking Lunge with Reach", [up(), Side(hip=(0, .54), torso=92, foot=(.42, A), foot2=(-.42, A + .1), toes2=-50, arm=(174, 4))])
fast("Walking Knee Hug | Walking Quad Pull | Walking Leg Cradle | Walking High Kick | Frankenstein Walk | Walking Lunge with Reach", .7, .3)
own("bw st i qu gl", "Couch Stretch", [Side(hip=(.02, .46), torso=40, foot=(.46, A), leg2=(24, 126, 40), hand=(.52, .5)), Side(hip=(-.02, .5), torso=92, foot=(.46, A), leg2=(-8, 154, 10), hand=(.2, .58))], [], [wall(-.36)])
own("bw st b qu,gl lb", "Half-Kneeling Hip Flexor Stretch with Reach", [half_kneel(arm=(20, 20)), Side(hip=(.1, .42), torso=92, foot=(.44, A), foot2=(-.46, .06), toes2=186, arm=(20, 30), arm2=(176, 4))])
own("bw st b gl lb", "Standing Figure Four Stretch", [Front(hip=(0, .925), leg2=(3, 1), leg=((.36, .74), (.0, .56)), arm=(40, -20, .8, .8)), Front(hip=(0, .68), size=.8, leg2=((.14, .46), (.06, A)), leg=((.42, .62), (-.04, .52)), arm=((.36, .86), (.2, .7)))])
own("bw st b gl lb", "Seated Figure Four Stretch", [Front(hip=(0, .53), leg2=((.17, .5), (.18, A)), leg=((.42, .54), (-.06, .54)), arm=((.3, .74), (.34, .58))), Front(hip=(0, .53), size=.62, leg2=((.17, .5), (.18, A)), leg=((.42, .54), (-.06, .54)), arm=((.34, .66), (.3, .54)))], [], seat_front)
own("bw st b gl ha", "Figure Four Stretch against the Wall", [Side(hip=(0, .11), torso=180, leg2=(90, 40), leg=(92, 96), arm=(10, 4)), Side(hip=(.02, .13), torso=180, leg2=(104, 70), leg=(100, 124), arm=(10, 4))], [], [wall(.42)])
own("bw st b gl qu", "Deep Squat Hold with Knee Push", [up(), low(76, (-.18, .28), arm=(30, 116))])
own("bw st b ad,ub gl", "Deep Squat with Rotation", [Front(hip=(0, .3), leg=((.36, .46), (.26, A)), arm=((.24, .5), (.1, .1)), size=.8), Front(hip=(0, .3), leg=((.36, .46), (.26, A)), arm=(176, 180), arm2=((.24, .5), (.1, .1)), size=.8)])
own("bw st b ha,ad gl", "Squat to Stand", [Side(hip=(-.1, .9), torso=-62, curl=14, foot=(0, A), hand=(.16, .1)), low(56, (-.2, .32), hand=(.16, .16)), low(72, (-.18, .3), arm=(168, 4))])
own("bw st b gl,lb ad", "Lying Pelvic Clock", [Side(hip=(0, .11), torso=180, foot=(.42, A), arm=(6, 4)), Side(hip=(0, .12), torso=184, curl=-6, foot=(.42, A), arm=(6, 4))])
own("bw st b lb,ab gl", "Lying Pelvic Tilt", [Side(hip=(0, .12), torso=178, curl=-8, foot=(.42, A), arm=(6, 4)), Side(hip=(0, .12), torso=186, curl=8, foot=(.42, A), arm=(6, 4))])
own("bw st b lb,gl ab", "Lying Knee Rock", [Front(hip=(0, 0), leg=((.12, -.36), (.1, -.62)), arm=(86, 88)), Front(hip=(0, 0), leg=((.4, -.22), (.42, -.5)), leg2=((-.22, -.26), (-.24, -.54)), arm=(86, 88)), Front(hip=(0, 0), leg=((.12, -.36), (.1, -.62)), arm=(86, 88)), Front(hip=(0, 0), leg2=((.4, -.22), (.42, -.5)), leg=((-.22, -.26), (-.24, -.54)), arm=(86, 88))], floor=False, loop=True)
own("bw st i lb,qu gl,ch", "Scorpion Stretch", [Side(hip=(0, .11), torso=1, leg=(0, 0, 60), arm=(90, 4)), Side(hip=(0, .16), torso=4, leg=(-40, 104, 30), leg2=(0, 0, 60), arm=(90, 4))])
fast("Squat to Stand", .9, .4)

# Backs of the legs
own("bw st b ha ca", "Standing Hamstring Stretch on a Bench", [Side(hip=(0, .925), foot2=(0, A), foot=(.68, .5), toes=70, arm=(20, 10)), Side(hip=(-.04, .92), torso=40, curl=10, foot2=(0, A), foot=(.68, .5), toes=70, hand=(.62, .72))], [], [pad((.5, .38), (.9, .38))])
own("bw st b ha ca", "Standing Heel Dig Hamstring Stretch", [Side(hip=(0, .9), torso=86, foot=(.36, .1), toes=50, foot2=(0, A), hand=(.12, .86)), Side(hip=(-.14, .8), torso=44, foot=(.36, .1), toes=50, foot2=(0, A), hand=(.12, .62))])
own("bd st b ha ca", "Band Hamstring Stretch", [raised(66, arm=(60, 24)), raised(94, arm=(66, 14))], [strap()])
own("ot st b ad ha", "Lying Adductor Stretch with Strap", [Front(hip=(0, 0), leg=(6, 4), leg2=(4, 3), arm=(20, 10)), Front(hip=(0, 0), leg=(70, 68), leg2=(4, 3), arm=(40, 34))], [shape("front", "line", .03, lambda f: [f.arms[0][2], f.legs[0][2]])], floor=False)
own("bw st b ha,ad lb", "Seated Straddle Side Bend", [Front(hip=(0, .12), leg=((.4, .13), (.78, .11)), arm=(20, 10), arm2=(170, 176)), Front(hip=(0, .12), leg=((.4, .13), (.78, .11)), lean=52, arm=((.46, .3), (.66, .16)), arm2=(218, 224))])
own("bw st b ca,ha -", "Downward Dog Calf Pedal", [Side(hip=(0, .86), torso=-45, foot=(-.36, .08), toes=0, foot2=(-.28, .14), toes2=-40, hand=(.74, .045)), Side(hip=(0, .86), torso=-45, foot2=(-.36, .08), toes2=0, foot=(-.28, .14), toes=-40, hand=(.74, .045))])
fast("Downward Dog Calf Pedal", .7, .15)

# Lower legs and feet
own("bw st b ca -", "Knee-to-Wall Ankle Mobilization", [Side(hip=(-.1, .5), torso=88, foot=(.2, A), foot2=(-.52, .06), toes2=186, hand=(.4, .96)), Side(hip=(-.02, .48), torso=88, foot=(.2, A), foot2=(-.46, .06), toes2=186, hand=(.46, .96))], [], [wall(.56)])
own("bw st b ca -", "Bent-Knee Calf Stretch against the Wall", [Side(hip=(-.02, .86), torso=80, foot2=(.2, A), foot=(-.3, A), hand=(.66, 1.32)), Side(hip=(-.04, .72), torso=78, foot2=(.24, A), foot=(-.3, A), hand=(.66, 1.2))], [], against)
own("bw st b ca -", "Calf Stretch on a Step", [Side(hip=(.02, 1.09), foot=(.0, .23), toes=0, hand=(.4, 1.2)), Side(hip=(.03, 1.03), foot=(-.02, .17), toes=32, hand=(.4, 1.2))], [], [box(.06, .5, .16), post(.44, 1.3)])
own("bw st b ca -", "Kneeling Toe Stretch", [kneel(), Side(hip=(-.24, .28), torso=90, foot=(-.42, .14), toes=-70, hand=(.04, .32))])
own("bw st b ca -", "Kneeling Shin Stretch", [Side(hip=(-.28, .22), torso=88, foot=(-.46, .06), toes=186, hand=(.02, .28)), Side(hip=(-.3, .26), torso=118, foot=(-.44, .12), toes=196, hand=(-.74, .14))])
own("bw st b ca -", "Seated Ankle Pump", [long_sit(100, hand=(-.3, .05), toes=108), long_sit(100, hand=(-.3, .05), toes=36)])
fast("Seated Ankle Pump | Knee-to-Wall Ankle Mobilization", .7, .15)

# The upper back and the sides
own("bw st b ub,ab sh", "Quadruped Thoracic Rotation", [Side(hip=(-.02, .49), torso=0, curl=6, foot=(-.45, .06), toes=186, hand2=(.46, .045), arm=(70, 140)), Side(hip=(-.02, .49), torso=10, curl=-6, foot=(-.45, .06), toes=186, hand2=(.46, .045), arm=(170, 140))])
own("bw st b ub,ch sh", "Open Book Stretch", [Front(hip=(0, 0), leg=((.24, -.28), (.02, -.5)), leg2=((-.12, -.3), (.1, -.52)), arm=(80, 84, .5, .5), arm2=(88, 90)), Front(hip=(0, 0), leg=((.24, -.28), (.02, -.5)), leg2=((-.12, -.3), (.1, -.52)), arm=(92, 94), arm2=(88, 90))], floor=False)
own("bw st b ub,ab sh", "World's Greatest Stretch with Rotation", [lunge_low(hand=(.42, .05)), lunge_low(torso=30, hand2=(.42, .05), arm=(-150, 4))])
own("bw st b ub,ab -", "Standing Trunk Twist", [Front(hip=(0, .9), leg=((.16, .48), (.18, A)), arm=(100, -110, .7, .7), arm2=(40, 40, .6, .7)), Front(hip=(0, .9), leg=((.16, .48), (.18, A)), arm=(20, 10)), Front(hip=(0, .9), leg=((.16, .48), (.18, A)), arm2=(100, -110, .7, .7), arm=(40, 40, .6, .7))])
own("bw st b ub,ab -", "Seated Chair Twist", [front_sit(arm=(20, 60, .9, .8)), front_sit(arm=((.1, .78), (-.16, .6)), arm2=(40, 20, .8, .9))], [], seat_front)
own("bw st b ub,lb sh", "Bench Thoracic Extension", [Side(hip=(-.3, .48), torso=20, foot=(-.7, .06), toes=186, arm=(130, 130)), Side(hip=(-.34, .44), torso=0, curl=-18, foot=(-.7, .06), toes=186, arm=(168, 120))], [], [pad((.36, .3), (.76, .3))])
own("bw st b la ub", "Kneeling Lat Stretch on a Bench", [Side(hip=(-.3, .48), torso=20, foot=(-.7, .06), toes=186, hand=(.6, .42)), Side(hip=(-.4, .44), torso=-6, curl=-8, foot=(-.7, .06), toes=186, hand=(.6, .42))], [], [pad((.5, .32), (.9, .32))])
own("bw st b la,sh ub", "Standing Lat Stretch against a Post", [split_stand(hand=(.56, 1.16)), Side(hip=(-.3, .8), torso=22, foot=(.04, A), hand=(.56, 1.12))], [], [post(.6, 1.7)])
own("bw st b la ab", "Doorway Lat Stretch", [Front(hip=(0, .925), arm=((.42, 1.5), (.52, 1.74)), arm2=(16, 10)), Front(hip=(-.16, .9), lean=78, leg=((.28, .5), (.34, A)), leg2=((.0, .5), (-.06, A)), arm=((.56, 1.5), (.68, 1.74)), arm2=(16, 10))], [], [post(.56, 2.0)])
own("bw st b la,ub sh", "Wall Lat Stretch", [Side(hip=(-.1, .88), torso=70, foot=(-.04, A), hand=(.55, 1.4)), Side(hip=(-.32, .84), torso=14, curl=-6, foot=(-.14, A), hand=(.66, 1.16))], [], [wall(.72)])
own("pu st b la,sh ub", "Bar Lat Stretch", [hang(.24, 1.1), hang(.24, 1.075, tilt=8)], [], [high_bar()])
own("bw st b ub,tp sh", "Eagle Arms Stretch", [Front(hip=(0, .925), arm=((.14, 1.16), (.0, 1.4)), arm2=((.14, 1.12), (-.03, 1.38))), Front(hip=(0, .925), arm=((.12, 1.26), (-.01, 1.5)), arm2=((.12, 1.22), (-.04, 1.48)))])
own("bw st b ub,tp sh", "Seated Rounded Back Stretch", [long_sit(92, curl=0, foot=(.42, A), toes=0, hand=(.36, .42)), long_sit(98, curl=40, head=14, foot=(.42, A), toes=0, hand=(.36, .42))])
own("bw st b lb ub", "Segmental Cat Stretch", [Side(hip=(-.02, .49), torso=4, curl=0, **c4), Side(hip=(-.02, .5), torso=24, curl=10, **c4), Side(hip=(-.02, .5), torso=26, curl=44, head=20, **c4)])
own("ot st b lb,ub ab", "Stability Ball Back Extension Stretch", [Side(hip=(-.02, .5), torso=150, foot=(.42, A), arm=(40, 60)), Side(hip=(.02, .5), torso=176, curl=-40, head=-10, foot=(.46, A), arm=(170, 4))], [], [dot(-.1, .24, .24)])
fast("Standing Trunk Twist | Open Book Stretch | Quadruped Thoracic Rotation", .9, .4)

# Chest, shoulders and arms
own("bw st b ch sh", "Doorway Chest Stretch", [Side(hip=(0, .9), foot=(.16, A), foot2=(-.22, A + .02), arm=(80, 90), flare=.5), Side(hip=(.12, .88), torso=86, foot=(.22, A), foot2=(-.26, A + .05), toes2=-20, arm=(40, 130), flare=.5)], [], [post(.06, 2.0, .06)])
own("bw st b ch sh,bi", "Wall Chest Stretch", [front(arm=(88, 90)), Front(hip=(-.06, .925), arm=(90, 92), arm2=(10, 6), lean=93)], [], [post(.84, 2.0, .05)])
own("bw st b ch,sh bi", "Clasped Hands Chest Opener", [up(arm=(-20, 6)), Side(leg=(3, 6), torso=94, curl=-10, arm=(-52, 4))])
own("bw st i ch,sh ub", "Lying Chest Stretch with Rotation", [Front(hip=(0, 0), leg=(5, 3), arm=(88, 90)), Front(hip=(0, 0), lean=96, leg=((-.1, -.36), (.02, -.72)), leg2=(5, 3), arm=(90, 92), arm2=(70, 170, .8, .8))], floor=False)
own("bw st b sh -", "Cross-Body Shoulder Stretch", [Front(hip=(0, .925), arm=((.1, 1.3), (-.18, 1.28)), arm2=((.3, 1.2), (.0, 1.24))), Front(hip=(0, .925), arm=((.02, 1.34), (-.26, 1.32)), arm2=((.3, 1.22), (-.06, 1.34)))])
own("bw st b sh -", "Sleeper Stretch", [Front(hip=(0, .17), turn=90, arm=(8, 6), arm2=((.36, .6), (.22, .82)), leg=(20, -10), leg2=(20, -10)), Front(hip=(0, .17), turn=90, arm=((.1, .5), (-.12, .74)), arm2=((.36, .6), (.1, .74)), leg=(20, -10), leg2=(20, -10))])
own("bw st b sh ub", "Behind-the-Back Shoulder Stretch", [up(arm=(-10, 60)), Side(leg=(3, 6), torso=92, hand=(-.12, 1.14), flare=.9)])
own("ot st b sh,tr ub", "Towel Shoulder Stretch", [Front(hip=(0, .925), arm=((.24, 1.64), (.08, 1.42)), arm2=((.34, 1.16), (.12, 1.02))), Front(hip=(0, .925), arm=((.2, 1.68), (.05, 1.5)), arm2=((.32, 1.2), (.06, 1.14)))], [shape("front", "line", .035, lambda f: [f.arms[0][2], f.arms[1][2]])])
own("bw st b sh ub", "Shoulder Controlled Rotation", [up(arm=(4, 2)), up(arm=(92, 2)), up(arm=(178, 2)), up(arm=(-80, 2))], loop=True)
own("bw st b sh,ch ub", "Arm Swing", [up(arm=(-50, 4)), up(arm=(150, 4))], loop=True)
own("bw st b ch,ub sh", "Horizontal Arm Swing", [Front(hip=(0, .925), arm=((.12, 1.32), (-.16, 1.34)), arm2=((.12, 1.28), (-.16, 1.26))), front(arm=(92, 96))], loop=True)
own("bw st b ub,tp sh", "Scapular Circle", [sh(0, 0), sh(9, .025), sh(0, .055), sh(-9, .02)], loop=True)
own("bw st b sh,ub ch", "Wall Angel", [Front(hip=(0, .9), leg=((.12, .48), (.13, A)), arm=(74, 176)), Front(hip=(0, .9), leg=((.12, .48), (.13, A)), arm=(160, 178))])
own("bw st b sh,ub ch", "Floor Angel", [Front(hip=(0, 0), leg=((.16, -.34), (.13, -.6)), arm=(74, 176)), Front(hip=(0, 0), leg=((.16, -.34), (.13, -.6)), arm=(160, 178))], floor=False)
own("bw st b ch,sh ub", "Cactus Arm Stretch", [front(arm=(74, 176)), front(arm=(92, 184))])
own("bw st b bi,ch fo", "Wall Biceps Stretch", [up(arm=(-40, 4)), Side(leg=(3, 6), torso=88, arm=(-70, 2))], [], [wall(-.56)])
fast("Arm Swing | Horizontal Arm Swing", .4, 0)
fast("Shoulder Controlled Rotation | Scapular Circle", .6, 0)
fast("Wall Angel | Floor Angel", 1.0, .3)
# Lower arms: the hand is pulled up or down
palm = lambda s: shape("front", "line", .06, lambda f: [hand()(f), plus(hand()(f), way(s, .12))], layer="body")
out_front = dict(arm=(88, 2), hand2=(.52, 1.36))
own("bw st b fo -", "Forearm Flexor Stretch", [Side(leg=(3, 6), arm=(88, 2), arm2=(40, 50)), Side(leg=(3, 6), **out_front)], [palm(78)])
own("bw st b fo -", "Forearm Extensor Stretch", [Side(leg=(3, 6), arm=(88, 2), arm2=(40, 50)), Side(leg=(3, 6), **out_front)], [palm(-78)])
own("bw st b fo -", "Prayer Stretch", [Front(hip=(0, .925), arm=((.3, 1.24), (.03, 1.34))), Front(hip=(0, .925), arm=((.36, 1.2), (.03, 1.12)))])
own("bw st b fo -", "Reverse Prayer Stretch", [Front(hip=(0, .925), arm=((.32, 1.24), (.03, 1.1))), Front(hip=(0, .925), arm=((.36, 1.28), (.03, 1.24)))])
own("bw st b fo -", "Wrist Extension Rock", [Side(hip=(-.06, .48), torso=8, foot=(-.49, .06), toes=186, hand=(.44, .045)), Side(hip=(.08, .5), torso=2, foot=(-.37, .06), toes=186, hand=(.44, .045))])
own("bw st b fo -", "Finger Stretch", [bent_arm, up(arm=(16, 82))], [shape("front", "line", .05, lambda f: [hand()(f), plus(hand()(f), (.1, .02))], layer="body"), shape("front", "line", .03, lambda f: [hand()(f), plus(hand()(f), (.08, .09))], layer="body"), shape("front", "line", .03, lambda f: [hand()(f), plus(hand()(f), (.09, -.06))], layer="body")])
fast("Wrist Extension Rock", .8, .2)

# Neck
turned = lambda t: Front(hip=(0, .925), tilt=t, arm=(8, 4))
own("bw st b ne tp", "Neck Tilt", [turned(-28), turned(0), turned(28), turned(0)], loop=True)
own("bw st b ne tp", "Neck Half Circle", [turned(-34), Front(hip=(0, .925), tilt=-18, arm=(8, 4), size=.99), turned(0), Front(hip=(0, .925), tilt=18, arm=(8, 4), size=.99), turned(34)])
nod = lambda h, c=0: Side(leg=(3, 6), curl=c, head=h)
own("bw st b ne tp", "Neck Nod", [nod(-26), nod(34)])
own("bw st b tp,ne -", "Upper Trapezius Stretch", [neck(6), neck(26)])
own("bw st b tp,ne ub", "Levator Scapulae Stretch", [Side(leg=(3, 6), curl=2, head=8, hand=(.06, 1.7), arm2=(-20, 30)), Side(leg=(3, 6), curl=4, head=42, hand=(.14, 1.62), arm2=(-20, 30))])
own("bw co b ne tp 20", "Isometric Neck Press Front", [Side(leg=(3, 6), hand=(.14, 1.68)), Side(leg=(3, 6), head=3, hand=(.14, 1.68))])
own("bw co b ne tp 20", "Isometric Neck Press Side", [Front(hip=(0, .925), arm=((.4, 1.44), (.12, 1.64)), arm2=(8, 4)), Front(hip=(0, .925), tilt=-3, arm=((.4, 1.44), (.12, 1.64)), arm2=(8, 4))])
own("bw co b ne tp 20", "Isometric Neck Press Back", [Side(leg=(3, 6), hand=(-.12, 1.7), flare=.8), Side(leg=(3, 6), head=-3, hand=(-.12, 1.7), flare=.8)])
fast("Neck Tilt | Neck Half Circle", .9, .1)
fast("Neck Nod", .9, .3)

# With a band that pulls at a joint
pulled = lambda place, end: shape("front", "line", .035, lambda f: [end, place(f)])
own("bd st i qu,gl -", "Banded Hip Flexor Mobilization", [half_kneel(hand=(.1, .56)), Side(hip=(.12, .43), torso=94, foot=(.44, A), foot2=(-.44, .06), toes2=186, hand=(.2, .5))], [pulled(lambda f: plus(f.hip, (-.02, -.04)), (1.0, .4))], [post(1.02, .9)])
own("bd st i gl,ad -", "Banded Hip Mobilization", [Side(hip=(.02, .5), torso=10, **c4), Side(hip=(-.2, .4), torso=12, foot=(-.45, .06), toes=186, hand=(.44, .045))], [pulled(lambda f: plus(f.hip, (0, -.08)), (-1.0, .4))], [post(-1.02, .9)])
own("bd st i ca -", "Banded Ankle Mobilization", [Side(hip=(-.12, .5), torso=88, foot=(.26, A + .12), foot2=(-.54, .06), toes2=186, hand=(.2, .62)), Side(hip=(.0, .52), torso=82, foot=(.26, A + .12), foot2=(-.44, .06), toes2=186, hand=(.32, .62))], [pulled(lambda f: plus(f.legs[0]["joints"][2], (-.02, .03)), (-1.0, .14))], [box(.14, .5, .12), post(-1.02, .6)])
own("bd st b la,sh -", "Banded Lat Stretch", [split_stand(arm=(120, 4)), Side(hip=(-.22, .8), torso=30, foot=(.1, A), foot2=(-.44, A + .06), toes2=-35, arm=(168, 2))], [pulled(hand(), (.8, 1.9))], [post(.82, 2.0)])
own("bd st b ch,sh -", "Banded Chest Stretch", [split_stand(arm=(-30, 4)), split_stand(82, (.06, .84), arm=(-66, 2))], [pulled(hand(), (-.96, 1.5))], [post(-.98, 1.9)])
own("bd st b sh,tr -", "Banded Overhead Triceps Stretch", [Side(leg=(3, 6), arm=(150, 100)), Side(leg=(3, 6), arm=(176, 128))], [pulled(hand(), (-.9, 1.9))], [post(-.92, 2.0)])
fast("Banded Hip Mobilization | Banded Ankle Mobilization | Banded Hip Flexor Mobilization", 1.0, .4)

# Rolling over foam, a ball or with a stick


def rolled(what, names, a, b, x, **k):
    own(f"ot st b {what}", names, [a, b], [], [foam(x, **k)])


rolled("gl -", "Foam Roll Glutes", Side(hip=(-.06, .3), torso=134, foot=(.42, A), hand=(-.6, .08)), Side(hip=(.08, .3), torso=140, foot=(.42, A), hand=(-.52, .06)), .0)
rolled("ub lb", "Foam Roll Upper Back", Side(hip=(.3, .28), torso=182, foot=(.74, A), arm=(130, 140), flare=.8), Side(hip=(.46, .28), torso=182, foot=(.78, A), arm=(130, 140), flare=.8), .0)
rolled("ub ab", "Foam Roller Thoracic Extension", Side(hip=(.36, .14), torso=164, curl=20, foot=(.78, A), arm=(130, 140), flare=.8), Side(hip=(.36, .14), torso=164, curl=-34, foot=(.78, A), arm=(130, 140), flare=.8), .02)
rolled("ad -", "Foam Roll Adductors", Front(hip=(0, .24), lean=160, arm=(14, 40, .8, .8), arm2=((.52, .12), (.34, .05)), leg=((.34, .22), (.6, .1)), leg2=(-78, -80)), Front(hip=(.1, .24), lean=160, arm=(14, 40, .8, .8), arm2=((.52, .12), (.34, .05)), leg=((.34, .22), (.6, .1)), leg2=(-78, -80)), .34)
rolled("qu gl", "Foam Roll Hip Flexors", Side(hip=(.02, .26), torso=6, arm=(80, 92), leg=(4, 4, 60)), Side(hip=(.12, .26), torso=8, arm=(74, 92), leg=(4, 4, 60)), .06)
rolled("od,gl -", "Foam Roll Outer Hip", Front(hip=(-.02, .28), lean=152, arm=(30, 44, .8, .7), arm2=((.5, .1), (.32, .05)), leg=((.3, .32), (.36, .05)), leg2=(-74, -74)), Front(hip=(.1, .28), lean=154, arm=(30, 44, .8, .7), arm2=((.5, .1), (.32, .05)), leg=((.3, .32), (.36, .05)), leg2=(-74, -74)), .06)
rolled("ca -", "Foam Roll Shins", Side(hip=(.12, .46), torso=8, foot=(-.26, .2), toes=196, hand=(.62, .045)), Side(hip=(.26, .46), torso=4, foot=(-.12, .2), toes=196, hand=(.74, .045)), .0)
rolled("ca -", "Foam Roll Single Calf", sup(-.52, .2, 130, leg=(22, 2, 0), leg2=(34, 2, 0), hand=(-.98, .05)), sup(-.36, .2, 140, leg=(22, 2, 0), leg2=(34, 2, 0), hand=(-.98, .05)), .16)
rolled("ch sh", "Foam Roll Chest", Side(hip=(-.42, .16), torso=8, leg=(0, 2, 60), arm=(150, 6)), Side(hip=(-.32, .16), torso=8, leg=(0, 2, 60), arm=(150, 6)), .06, y=.08, r=.075)
rolled("tr -", "Foam Roll Triceps", Front(hip=(.0, .2), lean=178, arm=(20, 60, .8, .6), arm2=((.72, .24), (.9, .4)), leg=((.3, .32), (.4, .06)), leg2=(-80, -80)), Front(hip=(.1, .2), lean=178, arm=(20, 60, .8, .6), arm2=((.72, .24), (.9, .4)), leg=((.3, .32), (.4, .06)), leg2=(-80, -80)), -.56)
own("ot st b ch,sh ub", "Foam Roller Chest Opener", [Side(hip=(0, .28), torso=180, foot=(.42, A), arm=(88, 4)), Side(hip=(0, .28), torso=180, foot=(.42, A), arm=(88, 4), flare=.4)], [], [still("line", .15, (-.6, .09), (.06, .09), layer=GEAR)])
own("ot st b ub,sh ab", "Foam Roller Snow Angel", [Side(hip=(0, .28), torso=180, foot=(.42, A), arm=(6, 4)), Side(hip=(0, .28), torso=180, foot=(.42, A), arm=(172, 4))], [], [still("line", .15, (-.6, .09), (.06, .09), layer=GEAR)])
small = lambda x, y, r=.04: many(dot(x, y, r, "front", GEAR))
own("ot st b gl -", "Ball Release Glutes", [Side(hip=(-.04, .2), torso=128, foot=(.42, A), leg2=(96, 100), hand=(-.5, .06)), Side(hip=(.03, .2), torso=130, foot=(.42, A), leg2=(96, 100), hand=(-.46, .06))], [], [small(.0, .05, .045)])
own("ot st b ub,tp -", "Ball Release Upper Back against the Wall", [Side(hip=(.1, .9), torso=94, foot=(.24, A), arm=(40, 110)), Side(hip=(.12, .8), torso=96, foot=(.24, A), arm=(40, 110))], [], [wall(-.16), small(-.09, 1.24, .05)])
own("ot st b ch,sh -", "Ball Release Chest against the Wall", [Side(hip=(0, .92), torso=84, foot=(-.08, A), arm=(-20, 20)), Side(hip=(.0, .88), torso=84, foot=(-.08, A), arm=(-20, 20))], [], [wall(.27), small(.2, 1.3, .05)])
stick_roll = many(shape("front", "dot", .05, lambda f: [hand()(f)]), shape("front", "ring", .08, lambda f: [hand()(f)]))
own("ot st b qu -", "Massage Stick Quads", [sit(torso=84, hand=(.12, .62)), sit(torso=72, hand=(.36, .6))], [stick_roll], [stool])
own("ot st b ca -", "Massage Stick Calves", [sit(torso=56, curl=10, hand=(.4, .4)), sit(torso=34, curl=18, hand=(.42, .2))], [stick_roll], [stool])
own("ot st b qu,ca -", "Massage Gun Legs", [sit(torso=84, hand=(.14, .64)), sit(torso=74, hand=(.34, .62))], [shape("front", "line", .07, lambda f: [hand()(f), plus(hand()(f), (.1, .05))]), shape("front", "line", .05, lambda f: [plus(hand()(f), (.08, .04)), plus(hand()(f), (.08, -.05))])], [stool])
fast("Foam Roll Glutes | Foam Roll Upper Back | Foam Roll Adductors | Foam Roll Hip Flexors | Foam Roll Outer Hip | Foam Roll Shins | Foam Roll Single Calf | Foam Roll Chest | Foam Roll Triceps | Ball Release Glutes | Ball Release Upper Back against the Wall | Ball Release Chest against the Wall | Massage Stick Quads | Massage Stick Calves | Massage Gun Legs", 1.0, .1)

# Breathing and calming down
own("bw st b ab - 180", "Diaphragmatic Breathing", [Side(hip=(0, .11), torso=180, foot=(.42, A), arm=(26, 96)), Side(hip=(0, .12), torso=179, curl=-5, foot=(.42, A), arm=(28, 94))])
own("bw st b ab ha 120", "90/90 Breathing", [Side(hip=(0, .11), torso=180, leg=(88, 88), arm=(20, 60)), Side(hip=(0, .12), torso=181, curl=5, leg=(88, 88), arm=(20, 60))], [], [pad((.44, .4), (.8, .4))])
own("bw st b ab lb 180", "Crocodile Breathing", [Side(hip=(0, .11), torso=1, leg=(0, 0, 60), arm=(150, 110)), Side(hip=(0, .12), torso=4, curl=4, leg=(0, 0, 60), arm=(150, 110))])
own("bw st b ab - 240", "Box Breathing", [Front(**crossed, size=.97, arm=((.24, .4), (.32, .2))), Front(**crossed, arm=((.24, .4), (.32, .2)), shrug=.02)])
own("bw st b ha,lb qu 600", "Full Body Stretching Session", [long_sit(92, hand=(.42, .2)), long_sit(56, curl=18, hand=(.78, .2))])
own("bw st b ub,gl ha 600", "Mobility Session", [lunge_low(hand=(.42, .05)), lunge_low(torso=30, hand2=(.42, .05), arm=(-150, 4))])

# A stretch goes slowly and is held
for name in ALL.keys() - before:
    tempo(name, .7 if ALL[name].loop else 1.3, rest=0 if ALL[name].loop else 1.2)
tempo("Diaphragmatic Breathing | 90/90 Breathing | Crocodile Breathing | Box Breathing", 2.6, rest=.8)
for names, pace, rest in quick:
    tempo(names, pace, rest)
