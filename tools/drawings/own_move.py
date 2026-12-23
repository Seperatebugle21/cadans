"""Jumping, running drills, crawling, ropes, boxing, throwing, machines and sports that we added ourselves."""
import math

from figure import ANKLE as A, Front, Side, mix, plus, way
from gear import *
from stances import *
from moves_run import *  # after the general ones, because some names mean something else there
from register import like, own, tempo
from stances import front_squat

quick = lambda names, pace=.42, rest=.12, once=None: tempo(names, pace, rest, once)

# Jumps on the spot
own("bw ju i qu,gl ca,ha", "Vertical Jump", [up(arm=(150, 10)), crouch(), air(0, 1.26, arm=(174, 2)), land(0)])
own("bw ju i ca qu", "Pogo Jump", [stand(0, arm=(10, 60)), air(0, 1.06, arm=(20, 60), leg=(2, 6, 50))])
own("bw ju i ca qu", "Single-Leg Pogo Jump", [Side(foot=(0, A), leg=(4, 10), leg2=(20, 90), arm=(10, 60)), air(0, 1.06, arm=(20, 60), leg=(2, 6, 50), leg2=(20, 90))])
quick("Pogo Jump | Single-Leg Pogo Jump", .24, .02)
own("bw ju i qu,gl ca", "Squat Jump with a Half Turn", [crouch(), air(0, 1.16, arm=(60, 60)), land(0)])
own("bw ju a qu,gl ca,ab", "Tuck Jump with Hold of the Knees", [crouch(), air(0, 1.24, leg=(120, 124), arm=(56, 60), torso=78)])
quick("Vertical Jump | Squat Jump with a Half Turn | Tuck Jump with Hold of the Knees")
JF = dict(arm=(3, 2))
for name, code, gear in (("Dumbbell", "db", [two(hammer)]), ("Kettlebell", "kb", [two(kettlebell)]), ("Trap Bar", "ot", [plates(hand(), .19, "behind")])):
    own(f"{code} ju i qu,gl ca,ha", f"{name} Squat Jump", [crouch(arm=(38, 2)), air(0, 1.12, **JF)], gear)
    quick(f"{name} Squat Jump")
own("ot ju i qu,gl ca,ab", "Medicine Ball Squat Jump", [crouch(arm=(8, 124)), air(0, 1.16, arm=(8, 128))], [med_ball()])
own("bw ju i qu,gl ca", "Lunge Jump to Squat", [lunged(1), fly, low(60, (-.24, .56), arm=(60, 30)), fly], loop=True)
own("db ju a qu,gl ca", "Dumbbell Jump Lunge", [Side(hip=(0, .54), torso=86, arm=(3, 2), **(dict(foot=(.42, A), foot2=(-.42, A + .1), toes2=-50))), Side(hip=(0, 1.04), torso=88, leg=(6, 14, 40), leg2=(-6, 14, 40), arm=(3, 2)), Side(hip=(0, .54), torso=86, arm=(3, 2), foot2=(.42, A), foot=(-.42, A + .1), toes=-50, toes2=0), Side(hip=(0, 1.04), torso=88, leg=(6, 14, 40), leg2=(-6, 14, 40), arm=(3, 2))], [two(hammer)], loop=True)
quick("Medicine Ball Squat Jump | Lunge Jump to Squat | Dumbbell Jump Lunge")
own("bw ju b ca,sh qu,od 30 +cardio", "Seal Jack", [Front(hip=(0, .92), arm=((.2, 1.36), (.04, 1.36)), leg=(2, 2)), Front(hip=(0, .9), arm=(90, 94), leg=(24, 24))])
own("bw ju b ca,qu od 30 +cardio", "Squat Jack", [front(arm=(40, 150, .8, .8)), front_squat(arm=(40, 150, .8, .8))])
own("bw ju b ca,od qu 30 +cardio", "Half Jack", [front(), Front(hip=(0, .92), arm=(88, 90), leg=(24, 24))])
own("bw ju b ca,od ad,sh 30 +cardio", "Cross Jack", [Front(hip=(0, .92), arm=((.1, 1.34), (-.18, 1.36)), arm2=((.1, 1.3), (-.18, 1.28)), leg=((.02, .5), (-.1, A)), leg2=((.02, .5), (-.1, A))), Front(hip=(0, .92), arm=(90, 94), leg=(24, 24))])
own("bw ju b ca,od - 30 +cardio", "Step Jack", [front(), Front(hip=(-.08, .92), arm=(140, 160), leg=(30, 30), leg2=(-4, -4)), front(), Front(hip=(.08, .92), arm=(140, 160), leg2=(30, 30), leg=(-4, -4))], loop=True)
own("bw ju i ca,qu gl 30 +cardio", "Scissor Jack", [Side(hip=(0, .84), torso=88, foot=(.26, A), foot2=(-.26, A + .05), toes2=-30, arm=(150, 10), arm2=(-20, 10)), air(0, 1.02, arm=(60, 30)), Side(hip=(0, .84), torso=88, foot2=(.26, A), foot=(-.26, A + .05), toes=-30, toes2=0, arm2=(150, 10), arm=(-20, 10)), air(0, 1.02, arm=(60, 30))], loop=True)
quick("Seal Jack | Squat Jack | Half Jack | Cross Jack | Step Jack | Scissor Jack", .32, .04)

# Boxes, lines and hurdles
own("bw ju i qu,gl ca", "Seated Box Jump", [sitb(), air(.2, 1.24, leg=(76, 86, 10), torso=74), land(.66, .42)], [], [pad((-.76, .39), (-.36, .39)), jump_box(.42, .42)])
own("bw ju a qu,gl ca", "Single-Leg Box Jump", [hop1(-.4), air(-.06, 1.22, leg=(74, 84, 10), leg2=(60, 90), torso=74), Side(hip=(.2, 1.12), torso=60, foot=(.34, .4 + A), leg2=(40, 80), arm=(50, 30))], [], [jump_box(.1, .4)])
own("bw ju i qu,gl ca", "Box Jump Over", [crouch(-.65), air(0, 1.4, leg=(84, 94, 10), torso=74), land(.65)], [], [box(-.2, .2, .5)])
own("db ju i qu,gl ca", "Dumbbell Box Jump", [crouch(-.5, arm=(38, 2)), air(-.1, 1.2, leg=(74, 84, 10), torso=74, arm=(8, 6)), land(.34, .42, arm=(20, 10))], [two(hammer)], [jump_box(.1, .42)])
own("bw ju i qu,ca gl", "Depth Drop", [stand(-.3, .4), air(-.02, 1.1), land(.16)], [], [jump_box(-.52, .4, .42)])
own("bw ju a qu,gl ca", "Depth Jump", [stand(-.36, .4), land(.14), air(.14, 1.3, arm=(174, 4)), land(.14)], [], [jump_box(-.58, .4, .42)])
own("bw ju a qu,gl ca", "Burpee Box Jump", [plank(18.2, (.66, .045), ankle=(-.62, .175)), low(20, (-.36, .42), hand=(.12, .05)), air(.1, 1.26, leg=(74, 84, 10), torso=74), land(.66, .45)], [], [jump_box(.42, .45)])
quick("Seated Box Jump | Single-Leg Box Jump | Box Jump Over | Dumbbell Box Jump | Depth Drop | Depth Jump | Burpee Box Jump", .42, .35, True)
own("bw ju b ca qu 30", "Lateral Line Hop", [Front(hip=(-.16, .88), arm=(30, -20, .85, .85), leg=(-2, 2)), leap(0, 1.0), Front(hip=(.16, .88), arm=(30, -20, .85, .85), leg=(2, -2)), leap(0, 1.0)], [], [line((0, .012), (.04, .012), width=.03)], loop=True)
own("bw ju b ca qu 30", "Forward and Backward Line Hop", [stand(-.16, arm=(10, 70)), air(0, 1.0, arm=(20, 70)), stand(.16, arm=(10, 70)), air(0, 1.0, arm=(20, 70))], [], [line((0, .012), (.04, .012), width=.03)], loop=True)
own("bw ju i ca qu", "Single-Leg Line Hop", [one_leg(-.16), Front(hip=(0, 1.0), leg=(6, 0, .95, .9), leg2=((.2, .78), (.1, .44)), arm=(60, 40, .8, .8)), one_leg(.16), Front(hip=(0, 1.0), leg=(6, 0, .95, .9), leg2=((.2, .78), (.1, .44)), arm=(60, 40, .8, .8))], [], [line((0, .012), (.04, .012), width=.03)], loop=True)
quick("Lateral Line Hop | Forward and Backward Line Hop | Single-Leg Line Hop", .26, .02)
own("bw ju i qu,gl ca,od", "Lateral Hurdle Jump", [ready(-.45), leap(0, 1.22), ready(.45)], [], [hurdle(0, .4)])
own("bw ju i qu,gl ca", "Broad Jump to Vertical Jump", [crouch(-.6), air(-.1, .98, torso=62, leg=(46, 40, 20)), land(.4), air(.4, 1.26, arm=(174, 2))])
own("bw ju i gl,ha qu,ca", "Triple Broad Jump", [crouch(-.8), air(-.4, .98, torso=62, leg=(46, 40, 20)), land(0), air(.4, .98, torso=62, leg=(46, 40, 20)), land(.8)])
quick("Lateral Hurdle Jump | Broad Jump to Vertical Jump | Triple Broad Jump", .4, .3, True)

# Burpees
low_hands = low(20, (-.22, .42), hand=(.3, .05))
PLANKED, FLAT_ = plank(18.2, H, ankle=(-.62, .175)), plank(5, H, ankle=(-.62, .175))
own("bw cd i qu,ch sh,ab 30", "Burpee without Push-Up", [up(), low_hands, PLANKED, low_hands, Side(hip=(0, 1.12), arm=(168, 4), leg=(4, 8, 50))], loop=True)
own("bw cd b qu,ab sh 30", "Squat Thrust", [up(), low_hands, PLANKED, low_hands], loop=True)
own("bw cd b qu,ab sh 30", "Step-Back Burpee", [up(), low_hands, Side(hip=(-.02, .5), torso=8, foot=(-.62, .175), toes=-70, foot2=(.0, A), hand=(.5, .045)), PLANKED, low_hands], loop=True)
own("bw cd i qu,ab sh 30", "Sprawl", [up(torso=84, arm=(40, 90)), low_hands, Side(hip=(-.06, .2), torso=22, curl=-10, foot=(-.86, .12), toes=-80, hand=(.52, .045)), low_hands], loop=True)
own("bw cd a qu,ch sh,ab 30", "Burpee with Tuck Jump", [up(), low_hands, PLANKED, FLAT_, low_hands, air(0, 1.22, leg=(112, 118), arm=(62, 70), torso=80)], loop=True)
own("bw cd a qu,gl ch,sh 30", "Burpee Broad Jump", [crouch(-.5), plank(18.2, (.16, .045), ankle=(-1.12, .175)), plank(5, (.16, .045), ankle=(-1.12, .175)), crouch(-.5), air(.1, .98, torso=62, leg=(46, 40, 20)), land(.6)])
own("db cd a qu,sh ch,gl 30", "Dumbbell Burpee", [up(arm=(3, 2)), low(26, (-.26, .5), hand=(.3, .16)), plank(20, (.66, .15), ankle=(-.62, .175)), low(26, (-.26, .5), hand=(.3, .16))], [two(hammer)], loop=True)
own("pu cd a la,qu ch,ab 30", "Burpee Pull-Up", [low_hands, FLAT_, low_hands, Side(hip=(0, 1.05), arm=(176, 2), leg=(4, 8, 50)), Side(hip=(-.02, 1.42), torso=94, hand=(.06, HIGH), leg=(4, 8, 50))], [], [side_bar(.06)], loop=True)
own("bw cd i qu,ch sh,ab 30", "Lateral Burpee over a Bar", [FLAT_, low_hands, air(0, 1.06, leg=(66, 80, 10), torso=78), low_hands], [], [ring(.3, .17, .17), dot(.3, .17, .035)], loop=True)
own("ot cd i qu,ch sh,ab 30", "Slam Ball Burpee", [low(24, (-.24, .46), hand=(.32, .16)), plank(20, (.66, .17), ankle=(-.62, .175)), low(24, (-.24, .46), hand=(.32, .16)), up(arm=(168, 6))], [shape("front", "dot", .13, lambda f: [plus(hand()(f), (.02, -.03))])], loop=True)
quick("Burpee without Push-Up | Squat Thrust | Step-Back Burpee | Sprawl | Burpee with Tuck Jump | Burpee Broad Jump | Dumbbell Burpee | Burpee Pull-Up | Lateral Burpee over a Bar | Slam Ball Burpee", .42, .05)

# On hands and feet
bear = [crawl(1), crawl(0)]
own("bw cd i ab,sh qu 30", "Bear Crawl", bear)
own("bw cd i ab,sh qu 30", "Backward Bear Crawl", bear[::-1])
side_bear = lambda s: Front(hip=(s * .1, .5), size=.34, leg=((.17 + (s > 0) * .1, .3), (.2 + (s > 0) * .16, .1)), leg2=((.17 + (s < 0) * .1, .3), (.2 + (s < 0) * .16, .1)), arm=((.26 + (s > 0) * .12, .3), (.24 + (s > 0) * .16, .06)), arm2=((.26 + (s < 0) * .12, .3), (.24 + (s < 0) * .16, .06)))
own("bw cd i ab,sh od 30", "Lateral Bear Crawl", [side_bear(-1), side_bear(1)])
crab = lambda n: Side(hip=(0, .34), torso=140, head=-6, **(dict(foot=(.5, A), foot2=(.32, A), hand=(-.5, .05), hand2=(-.34, .05)) if n else dict(foot2=(.5, A), foot=(.32, A), hand2=(-.5, .05), hand=(-.34, .05))))
own("bw cd b tr,gl sh,ab 30", "Crab Walk", [crab(1), crab(0)])
army = lambda n: Side(hip=(-.1, .16), torso=10, curl=-8, **(dict(arm=(120, 60), arm2=(60, 90), leg=(4, 4, 60), leg2=(40, 70, 30)) if n else dict(arm2=(120, 60), arm=(60, 90), leg2=(4, 4, 60), leg=(40, 70, 30))))
own("bw cd b ab,sh la,qu 30", "Army Crawl", [army(1), army(0)])
ape = [Side(hip=(-.2, .5), torso=14, foot=(-.1, A), hand=(.34, .06)), Side(hip=(.02, .62), torso=-8, foot=(-.02, A + .16), toes=-30, hand=(.46, .05)), Side(hip=(.24, .5), torso=14, foot=(.34, A), hand=(.78, .06))]
own("bw cd i qu,sh ab 30", "Gorilla Walk", ape)
liz = lambda n: Side(hip=(-.1, .26), torso=2, **(dict(hand=(.66, .045), hand2=(.36, .045), foot=(-.7, .12), toes=-60, leg2=(120, 120, 20)) if n else dict(hand2=(.66, .045), hand=(.36, .045), foot2=(-.7, .12), toes2=-60, leg=(120, 120, 20))))
own("bw cd a ch,ab sh,qu 30", "Lizard Crawl", [liz(1), liz(0)])
own("bw cd i ab,sh od 30", "Sit-Through", [Side(hip=(-.02, .52), torso=4, foot=(-.4, .12), toes=-60, hand=(.46, .045)), Side(hip=(.0, .3), torso=40, foot=(-.36, .12), toes=-50, leg2=(110, 4, 40), hand=(.34, .045), arm2=(60, 110))])
quick("Bear Crawl | Backward Bear Crawl | Lateral Bear Crawl | Crab Walk | Army Crawl | Lizard Crawl", .4, .05)
quick("Gorilla Walk", .4, .3, True)
own("db cd i ab,sh qu 30", "Dumbbell Bear Crawl", [Side(hip=(-.18, .62), torso=0, **(dict(foot=(-.1, A + .05), toes=-25, foot2=(-.62, A + .08), toes2=-50, hand=(.52, .14), hand2=(.3, .14)) if n else dict(foot2=(-.1, A + .05), toes2=-25, foot=(-.62, A + .08), toes=-50, hand2=(.52, .14), hand=(.3, .14)))) for n in (1, 0)], [two(hammer)])

# Running drills
own("bw cd b qu,ca gl", "Interval Run | Tempo Run", run(76, .93, 60, 70), loop=True)
own("bw cd i qu,gl ca,ha 60", "Stair Running", climber, [], [stairs])
quick("Stair Running", .26, .02)
own("bw cd b ha,gl ca 60", "Backward Running", run(96, .92, 40, 60, arms=(34, -30))[::-1], loop=True)
own("bw cd b qu,gl ca", "Power Walking", walk(84, arms=(44, -36), elbows=80), loop=True)
own("bw cd b qu,gl ca,ub", "Nordic Walking", walk(82, arms=(44, -10), elbows=40), [poles], loop=True)
own("mc cd b gl,ha qu,ca", "Incline Treadmill Walk", raise_by(walk(78), .14), [], [many(line((-.75, .02), (.72, .24), width=.09), line((.68, .24), (.8, 1.26), width=.05), line((.62, 1.2), (.84, 1.3), width=.05))], loop=True)
own("mc cd i qu,ha gl,ca 30", "Treadmill Sprint", raise_by(run(72, .95, 82, 84, arms=(62, -52)), .1), [], [belt], loop=True)
own("bw cd b qu ab,gl 60", "March in Place", stride(90, .92, ((84, 88, 0), (40, 50, 0)), ((0, 4, 0), (4, 8, 0)), arms=(40, -24)), loop=True)
own("bw cd b ca,qu gl 60", "Jog in Place", stride(88, .93, ((44, 80, 0), (20, 40, 0)), ((0, 4, 10), (4, 12, 0)), arms=(34, -24)), loop=True)
for name, pace in (("Interval Run | Tempo Run | Treadmill Sprint", .15), ("Backward Running | Jog in Place", .2), ("Power Walking | Nordic Walking | Incline Treadmill Walk | March in Place", .27)):
    quick(name, pace, None)
own("bw cd b qu,gl ca 30", "A-Skip", [skip_(True, .98), settle, skip_(False, .98), settle], loop=True)
kick_out = lambda n: Side(hip=(0, .97), torso=86, **(dict(leg=(84, 10, 0), leg2=(-4, 8, 30), arm=(-34, 84), arm2=(60, 84)) if n else dict(leg2=(84, 10, 0), leg=(-4, 8, 30), arm2=(-34, 84), arm=(60, 84))))
own("bw cd i ha,gl ca,qu 30", "B-Skip", [skip_(True, .98), kick_out(1), settle, skip_(False, .98), kick_out(0), settle], loop=True)
own("bw cd i gl,qu ca 30", "Power Skip", [skip_(True, 1.12), settle, skip_(False, 1.12), settle], loop=True)
own("bw cd b ha,gl ca 30", "Straight-Leg Run", stride(94, .95, ((56, 4, 0), (20, 4, 0)), ((-10, 4, 20), (10, 10, 0)), arms=(44, -36)), loop=True)
quick("A-Skip | B-Skip | Power Skip | Straight-Leg Run", .24, .02)
shuffle = lambda x, w: Front(hip=(x, .76), size=.88, leg=((w, .42), (w * 1.1, A)), arm=(26, 150, .8, .6))
own("bw cd b od,qu ca,gl 30", "Lateral Shuffle", [shuffle(-.34, .2), shuffle(-.12, .34), shuffle(.12, .2), shuffle(.34, .34)])
own("bw cd b qu,ca od 30", "Fast Feet", [Front(hip=(0, .78), size=.9, leg=((.2, .52), (.2, .24)), leg2=((.2, .42), (.22, A)), arm=(26, 150, .8, .6)), Front(hip=(0, .78), size=.9, leg2=((.2, .52), (.2, .24)), leg=((.2, .42), (.22, A)), arm=(26, 150, .8, .6))])
quick("Lateral Shuffle | Fast Feet", .2, .02)
rungs = [line((x, .012), (x + .02, .012), width=.03) for x in (-.6, -.3, 0, .3, .6)]
own("ot cd b ca,qu od 20", "Agility Ladder Run", run(84, .93, 66, 70), [], rungs, loop=True)
own("ot cd b ca,qu od 20", "Agility Ladder In and Out", [Front(hip=(0, .86), leg=(4, -4), arm=(26, 150, .8, .6)), Front(hip=(0, .84), leg=(24, 14), arm=(26, 150, .8, .6))], [], [line((-.26, .012), (-.24, .012), width=.03), line((.24, .012), (.26, .012), width=.03)])
own("ot cd i ca qu,od 20", "Agility Ladder Single-Leg Hop", [Side(hip=(-.3, .9), foot=(-.3, A), leg2=(20, 90), arm=(10, 70)), air(0, 1.0, arm=(20, 70), leg2=(20, 90)), Side(hip=(.3, .9), foot=(.3, A), leg2=(20, 90), arm=(10, 70))], [], rungs)
quick("Agility Ladder Run | Agility Ladder In and Out", .18, .02)
quick("Agility Ladder Single-Leg Hop", .3, .1, True)
cones = [cone(-.62), cone(.62)]
own("ot cd i qu,gl ca,od 20", "Five-Ten-Five Shuttle | T-Drill", run(72, .93, 66, 76, arms=(56, -46)), [], cones, loop=True)
quick("Five-Ten-Five Shuttle | T-Drill", .15, None)
own("bw cd b od,ca qu 60", "Side Step Touch", [Front(hip=(-.14, .92), arm=(40, 120, .8, .7), leg=(4, 4), leg2=(4, 4)), Front(hip=(0, .9), arm=(80, 90, .9, .8), leg=(20, 20)), Front(hip=(.14, .92), arm=(40, 120, .8, .7), leg=(4, 4)), Front(hip=(0, .9), arm=(80, 90, .9, .8), leg=(20, 20))], loop=True)
own("ot cd b qu,gl ca 60", "Step Aerobics Basic Step", [up(arm=(20, 70)), Side(hip=(.06, .9), torso=84, foot=(.24, A + .18), foot2=(-.02, A), arm=(-20, 70), arm2=(40, 70)), Side(foot=(.24, A + .18), leg=(3, 6), arm=(30, 70)), Side(hip=(.06, .9), torso=86, foot2=(.24, A + .18), foot=(-.02, A), arm=(40, 70), arm2=(-20, 70))], [], [box(.08, .44, .18)], loop=True)
own("bw cd b qu,ca gl", "Dancing | Aerobics", [Front(hip=(-.08, .88), lean=96, arm=(110, 170, .9, .9), arm2=(40, -30, .9, .9), leg=(20, 6), leg2=(8, -10)), Front(hip=(0, .92), arm=(60, 90, .9, .8), leg=(8, 6)), Front(hip=(.08, .88), lean=84, arm2=(110, 170, .9, .9), arm=(40, -30, .9, .9), leg2=(20, 6), leg=(8, -10)), Front(hip=(0, .92), arm=(60, 90, .9, .8), leg=(8, 6))], loop=True)
quick("Side Step Touch | Step Aerobics Basic Step | Dancing | Aerobics", .36, .05)

# Skipping rope
hop2 = lambda y, **k: Front(**{"hip": (0, .93 + y), "arm": (24, 52, .9, .9), "leg": (3, 2), **k})
own("ot cd i ca sh,fo 60", "Double-Under", [hop2(0), hop2(.06), hop2(.24), hop2(.06)], [skipped], loop=True)
own("ot cd i ca sh,fo 30", "Single-Leg Rope Jumping", [hop2(y, leg2=((.1, .66 + y), (.06, .36 + y))) for y in (0, .02, .13, .02)], [skipped], loop=True)
own("ot cd b ca,qu sh,fo 60", "Alternate Foot Rope Jumping | High-Knee Rope Jumping", [hop2(0, leg2=((.1, .72), (.08, .36))), hop2(.1), hop2(0, leg=((.1, .72), (.08, .36))), hop2(.1)], [skipped], loop=True)
own("ot cd i ca,sh fo 30", "Criss-Cross Rope Jumping", [hop2(0, arm=((.12, 1.12), (-.24, .98)), arm2=((.14, 1.1), (-.24, .94))), hop2(.02, arm=((.12, 1.12), (-.24, .98)), arm2=((.14, 1.1), (-.24, .94))), hop2(.13), hop2(.02)], [skipped], loop=True)
own("ot cd b ca,od sh,fo 60", "Rope Jumping with Jumping Jack Legs", [hop2(0, leg=(20, 20)), hop2(.12), hop2(0), hop2(.12)], [skipped], loop=True)
quick("Double-Under", .13, 0)
quick("Single-Leg Rope Jumping | Alternate Foot Rope Jumping | High-Knee Rope Jumping | Criss-Cross Rope Jumping | Rope Jumping with Jumping Jack Legs", .15, 0)


# Heavy ropes. [shift] is how far the second rope runs behind the first, and [high] how high the wave gets
def waving(shift=180, high=.16, end=1.7):
    def draw(d, now):
        n = max(len(d.frames) - 1, 1)
        for k, stage in ((1, "far"), (0, "front")):
            if now == stage:
                def points(f, i, k=k):
                    h = hand(k)(f)
                    turn = i / n * 180 + k * shift
                    return [plus(mix(h, (end, .03), j / 8), (0, high * math.sin(math.radians(turn + j * 70)) * math.sin(math.pi * j / 8))) for j in range(9)]
                d.add(GEAR, "line", .045, "", points)
    return draw


both_up, both_down = low(66, (-.2, .62), arm=(76, 20)), low(66, (-.2, .62), arm=(26, 20))
own("ot cd i sh,ab ub,fo 30", "Double Battle Rope Wave", [both_up, both_down], [waving(0, .2)])
own("ot cd i sh,ab la,qu 30", "Battle Rope Slam", [Side(hip=(0, .98), torso=92, foot=(.02, A + .05), toes=-20, arm=(160, 6)), low(48, (-.24, .62), arm=(50, 6))], [waving(0, .24)])
own("ot cd i sh,ab ub 30", "Kneeling Battle Rope Wave", [Side(hip=(-.05, .48), torso=80, foot=(-.47, .06), toes=186, arm=(70, 20), arm2=(28, 20)), Side(hip=(-.05, .48), torso=80, foot=(-.47, .06), toes=186, arm=(28, 20), arm2=(70, 20))], [waving()])
own("ot cd i sh,qu ab,gl 30", "Battle Rope Wave with Squat", [low(76, (-.18, .74), arm=(70, 20), arm2=(28, 20)), low(70, (-.24, .5), arm=(28, 20), arm2=(70, 20))], [waving()])
own("ot cd i sh,qu ab,gl 30", "Battle Rope Wave with Lunge", [Side(hip=(0, .54), torso=86, foot=(.42, A), foot2=(-.42, A + .1), toes2=-50, arm=(70, 20), arm2=(28, 20)), Side(hip=(0, .54), torso=86, foot=(.42, A), foot2=(-.42, A + .1), toes2=-50, arm=(28, 20), arm2=(70, 20))], [waving()])
snake = lambda x: Front(hip=(0, .78), size=.9, leg=((.2, .44), (.22, A)), arm=((.3, 1.0), (x, .84)))
flat_ropes = many(*[shape("front", "line", .045, lambda f, n=n: [f.arms[n][2], plus(f.arms[n][2], (.0, -.36)), plus(f.arms[n][2], (.02, -.78))]) for n in (0, 1)])
own("ot cd i sh,ch ab,ub 30", "Battle Rope Side-to-Side Wave", [snake(.12), snake(.46)], [flat_ropes])
circles = [Front(hip=(0, .78), size=.9, leg=((.2, .44), (.22, A)), arm=((.3, .98 + y * .4), (.26 + x, .84 + y))) for x, y in ((0, -.1), (.16, .04), (0, .2), (-.12, .04))]
own("ot cd i sh,ub ab 30", "Battle Rope Circle", circles, [flat_ropes], loop=True)
own("ot cd i sh,ca ab,od 30", "Battle Rope Jumping Jack", [front(arm=(16, 10)), Front(hip=(0, .92), arm=(130, 140), leg=(24, 24))], [flat_ropes])
quick("Double Battle Rope Wave | Battle Rope Slam | Kneeling Battle Rope Wave | Battle Rope Wave with Squat | Battle Rope Wave with Lunge | Battle Rope Side-to-Side Wave | Battle Rope Jumping Jack", .28, .02)
quick("Battle Rope Circle", .16, 0)

# Boxing and kicking
box_ = lambda t=86, a=G, b=G, **k: Side(torso=t, arm=a, arm2=b, **{**guard, **k})
REACH = (88, 4)
own("bw cd b sh,ch ab,tr 30", "Jab", [box_(), box_(84, REACH)])
own("bw cd b sh,ch ab,tr 30", "Cross Punch", [box_(), box_(78, b=REACH, hip=(.05, .84), toes2=-40)])
own("bw cd b sh,ch ab,tr 30", "Jab and Cross", [box_(), box_(84, REACH), box_(), box_(78, b=REACH, hip=(.05, .84), toes2=-40)], loop=True)
own("bw cd b sh,ch ab,bi 30", "Hook Punch", [box_(), box_(82, (84, 84), hip=(.03, .84))])
own("bw cd b sh,bi ab 30", "Uppercut", [box_(74, (0, 96), hip=(-.04, .78)), box_(92, (72, 104), hip=(.02, .87))])
own("db cd b sh,ch ab,tr 30", "Dumbbell Punch", [box_(), box_(82, REACH), box_(), box_(82, b=REACH)], [two(hammer)], loop=True)
hung_bag = many(line((.9, 2.1), (.9, 1.62), width=.03), line((.9, 1.5), (.9, .74), width=.32), line((.6, 2.1), (1.2, 2.1)))
own("ot cd i sh,ch ab,tr 60", "Heavy Bag Punching", [box_(), box_(82, REACH), box_(), box_(82, b=REACH)], [], [hung_bag], loop=True)
own("ot cd i sh fo,ub 60", "Speed Bag", [box_(90, (70, 110), (50, 120)), box_(90, (50, 120), (70, 110))], [], [line((.36, 1.98), (.9, 1.98), width=.07), line((.6, 1.94), (.6, 1.88), width=.03), dot(.6, 1.74, .11)])
own("ot cd i qu,gl ab,od 60", "Heavy Bag Kicking", [box_(), Side(hip=(-.04, .9), torso=100, foot2=(-.12, A), leg=(98, 6, 20), arm=G, arm2=G)], [], [hung_bag])
own("bw cd b sh,ab qu 30", "Speed Punches", [box_(88, (88, 4), (40, 130)), box_(88, (40, 130), (88, 4))])
quick("Jab | Cross Punch | Jab and Cross | Hook Punch | Uppercut | Dumbbell Punch | Heavy Bag Punching | Heavy Bag Kicking", .26, .14)
quick("Speed Punches | Speed Bag", .16, .02)
own("bw cd b qu,ab gl 30", "Front Kick", [box_(), Side(hip=(-.02, .92), torso=92, foot2=(-.08, A), leg=(84, 96), arm=G, arm2=G), Side(hip=(-.02, .92), torso=100, foot2=(-.08, A), leg=(104, 6, 10), arm=G, arm2=G)])
own("bw cd i od,gl qu,ab 30", "Side Kick", [Front(hip=(0, .9), arm=(24, 150, .8, .7), leg=(12, 6)), Front(hip=(-.06, .92), lean=104, arm=(24, 150, .8, .7), leg=((.24, 1.06), (.2, .72)), leg2=(4, 2)), Front(hip=(-.1, .92), lean=120, arm=(24, 150, .8, .7), leg=(84, 88), leg2=(4, 2))])
own("bw cd i qu,od gl,ab 30", "Roundhouse Kick", [box_(), Side(hip=(0, .92), torso=96, foot2=(-.04, A), leg=(80, 110), arm=G, arm2=G), Side(hip=(0, .92), torso=112, foot2=(-.04, A), leg=(112, 8, 60), arm=G, arm2=(-20, 60))])
own("bw cd b ab,qu gl 30", "Knee Strike", [Side(hip=(-.04, .84), torso=84, foot2=(.1, A), foot=(-.4, A + .06), toes=-35, arm=(110, 50)), Side(hip=(.04, .92), torso=100, foot2=(.06, A), leg=(112, 112), arm=(30, 60))])
own("bw cd b sh,ab ub 30", "Elbow Strike", [box_(), box_(82, (92, 140), hip=(.05, .84))])
own("bw cd b qu,ab gl 30", "Bob and Weave", [Front(hip=(-.1, .84), lean=98, arm=(24, 152, .8, .7), leg=(18, 10)), Front(hip=(0, .6), size=.92, leg=((.28, .42), (.24, A)), arm=(24, 152, .8, .7)), Front(hip=(.1, .84), lean=82, arm=(24, 152, .8, .7), leg=(18, 10)), Front(hip=(0, .6), size=.92, leg=((.28, .42), (.24, A)), arm=(24, 152, .8, .7))], loop=True)
quick("Front Kick | Side Kick | Roundhouse Kick | Knee Strike | Elbow Strike | Bob and Weave", .3, .14)

# Throwing and catching
own("ot cd i qu,sh gl,ab 40", "Wall Ball", [low(76, (-.2, .47), arm=(8, 124)), up(arm=(150, 4)), up(arm=(160, 4))], ball_with((.66, 2.3), hold=.5), [wall(.8)])
own("ot ju i qu,sh gl,tr", "Medicine Ball Squat Throw", [low(70, (-.22, .52), arm=(8, 124)), air(0, 1.08, arm=(170, 4)), air(0, 1.1, arm=(172, 6))], ball_with((.1, 2.7), hold=.5))
own("ot ju b ch,tr sh", "Medicine Ball Chest Pass against a Wall", [Side(hip=(0, .84), torso=86, foot=(.26, A), foot2=(-.28, A + .04), arm=(-6, 116)), Side(hip=(.06, .84), torso=78, foot=(.26, A), foot2=(-.28, A + .04), arm=(86, 2)), Side(hip=(.06, .84), torso=78, foot=(.26, A), foot2=(-.28, A + .04), arm=(80, 6))], ball_with((1.24, 1.24), (.9, 1.2), hold=.5), [wall(1.4)])
own("ot ju i ab,sh la", "Kneeling Medicine Ball Slam", [Side(hip=(-.05, .48), torso=94, foot=(-.47, .06), toes=186, arm=(168, 8)), Side(hip=(-.12, .4), torso=52, foot=(-.47, .06), toes=186, arm=(56, 6)), Side(hip=(-.12, .4), torso=50, foot=(-.47, .06), toes=186, arm=(52, 8))], ball_with((.5, .13), hold=.5))
own("ot ju i ab,sh la,tr", "Kneeling Overhead Medicine Ball Throw", [Side(hip=(-.05, .48), torso=100, foot=(-.47, .06), toes=186, arm=(170, 50)), Side(hip=(.0, .48), torso=74, foot=(-.42, .06), toes=186, arm=(130, 4)), Side(hip=(.0, .48), torso=66, foot=(-.42, .06), toes=186, arm=(90, 8))], ball_with((1.4, 1.0), hold=.5))
quick("Wall Ball | Medicine Ball Squat Throw | Medicine Ball Chest Pass against a Wall | Kneeling Medicine Ball Slam | Kneeling Overhead Medicine Ball Throw", .42, .3, True)

# Machines
ski_frame = many(line((.72, .03), (.72, 2.1), width=.07), dot(.72, 1.95, .1), line((.4, .04), (.95, .04), width=.07))
own("mc cd i la,ab tr,sh", "Ski Machine", [Side(hip=(0, .96), torso=92, foot=(0, A + .02), toes=-8, arm=(160, 10)), low(48, (-.24, .72), arm=(-10, 14))], [shape("front", "line", .02, lambda f: [(.68, 1.95), hand()(f)]), shape("front", "dot", .04, lambda f: [hand()(f)])], [ski_frame])
tempo("Ski Machine", .5, rest=.15)
arm_bike = many(ring(.66, 1.02, .16), line((.66, 1.0), (.66, .03), width=.07), line((.4, .04), (.95, .04), width=.07))
turning = [sit(hand=plus((.44, 1.02), way(90 - 90 * i, .1)), hand2=plus((.44, 1.02), way(270 - 90 * i, .1))) for i in range(4)]
own("mc cd b sh,ub bi,tr", "Arm Bike | Upper Body Ergometer", turning, [], [stool, arm_bike], loop=True)
tempo("Arm Bike | Upper Body Ergometer", .2)
climb_frame = many(line((.36, .03), (.36, 2.35), width=.07), line((.1, .04), (.62, .04), width=.07))
climb_up = lambda n: Side(hip=(-.04, 1.0), torso=88, **(dict(hand=(.28, 1.86), hand2=(.28, 1.5), foot=(.18, .3), foot2=(.18, .52), toes=0, toes2=0) if n else dict(hand2=(.28, 1.86), hand=(.28, 1.5), foot2=(.18, .3), foot=(.18, .52), toes=0, toes2=0)))
own("mc cd i qu,la sh,gl", "Vertical Climber", [climb_up(1), climb_up(0)], [], [climb_frame])
ladder = many(line((-.4, .08), (.8, 1.5), width=.05), *[line((-.3 + .2 * i, .1 + .236 * i), (-.18 + .2 * i, .06 + .236 * i), width=.05) for i in range(6)])
own("mc cd i qu,gl sh,ab", "Ladder Climbing Machine", [Side(hip=(-.12, .86), torso=58, **(dict(hand=(.52, 1.24), hand2=(.3, 1.0), foot=(-.16, .24), foot2=(.06, .48), toes=20, toes2=20) if n else dict(hand2=(.52, 1.24), hand=(.3, 1.0), foot2=(-.16, .24), foot=(.06, .48), toes=20, toes2=20))) for n in (1, 0)], [], [ladder])
tempo("Vertical Climber | Ladder Climbing Machine", .4, rest=.03)
own("mc cd i qu,gl ha,ca", "Indoor Cycling out of the Saddle | Spinning", pedals((.1, 1.05), 50, (.12, .38), hands=(.62, 1.12)), [], [fixed], loop=True)
tempo("Indoor Cycling out of the Saddle | Spinning", .2)
own("mc cd i qu,la gl,ha 60", "Rowing Machine Sprint", pulls, [shape("front", "line", .02, lambda f: [(1.0, .56), hand()(f)]), shape("front", "dot", .045, lambda f: [hand()(f)]), seat_], [erg])
own("mc cd i qu,sh gl,ab 30", "Fan Bike Sprint", pedals((-.08, 1.0), 66, (.12, .38), hands=(.42, 1.18), swing_=.14), [levers], [fan], loop=True)
tempo("Rowing Machine Sprint", .34, rest=.06)
tempo("Fan Bike Sprint", .13)

# Outside and in the water
own("ot cd i qu,gl ha,ca", "Mountain Biking", pedals((.02, 1.03), 40, (.1, .36), hands=(.6, 1.03)), [], [frame, line((-.95, .0), (-.4, -.05), (.2, .02), (.95, -.04), width=.03)], loop=True)
tempo("Mountain Biking", .2)
own("ot cd b qu,gl od,ab", "Inline Skating | Ice Skating", stride(58, .8, ((66, 62, 0), (58, 66, 0)), ((-24, 10, 0), (30, 70, 0)), arms=(60, -50), elbows=24), [many(*[shape("front" if n == 0 else "far", "line", .035, lambda f, n=n: [plus(f.legs[n]["joints"][2], (-.06, -.11)), plus(f.legs[n]["joints"][3], (.05, -.08))]) for n in (0, 1)])], loop=True)
planks = many(*[shape("front" if n == 0 else "far", "line", .03, lambda f, n=n: [plus(f.legs[n]["joints"][2], (-.5, -.1)), plus(f.legs[n]["joints"][2], (.6, -.1)), plus(f.legs[n]["joints"][2], (.7, -.03))]) for n in (0, 1)])
own("ot cd i qu,la gl,tr", "Cross-Country Skiing", [Side(hip=(0, .86), torso=70, foot=(.32, .11), foot2=(-.4, .14), toes=0, toes2=-14, arm=(-40, 10), arm2=(80, 20)), Side(hip=(0, .86), torso=70, foot2=(.32, .11), foot=(-.4, .14), toes2=0, toes=-14, arm2=(-40, 10), arm=(80, 20))], [planks, poles])
tempo("Inline Skating | Ice Skating", .3)
tempo("Cross-Country Skiing", .5, rest=.05)


def paddling(turn, half=.62):
    """A pole with two blades that goes from one side to the other."""
    def draw(d, now):
        n = max(len(d.frames) - 1, 1)
        if now == "front":
            mid = lambda f: mix(f.arms[0][2], f.arms[1][2], .5) if not d.side else mix(hand()(f), hand(1)(f), .5)
            a = lambda i: mix(turn, -turn, i / n)
            d.add(GEAR, "line", .032, "", lambda f, i: [plus(mid(f), way(a(i), -half)), plus(mid(f), way(a(i), half))])
            for s in (-1, 1):
                d.add(GEAR, "line", .085, "", lambda f, i, s=s: [plus(mid(f), way(a(i), s * half)), plus(mid(f), way(a(i), s * (half - .14)))])
    return draw


kayak = [still("line", .13, (-.42, .22), (.42, .22), stage="front"), line((-.95, .1), (-.5, .13), (0, .1), (.5, .13), (.95, .1), width=.03, stage="front")]
own("ot cd i la,sh ab,ub", "Kayaking", [Front(hip=(0, .3), leg=((.1, .24), (.12, .2)), arm=((.36, .9 - s * .1), (.3, .82 - s * .2)), arm2=((.36, .9 + s * .1), (.3, .82 + s * .2))) for s in (1, -1)], [paddling(-32)], kayak)
own("ot cd i la,sh ab,ub", "Canoeing", [Side(hip=(-.05, .56), torso=80, foot=(-.47, .2), toes=186, foot2=(.3, .2), toes2=0, arm=(60, 4), arm2=(120, 10)), Side(hip=(-.05, .56), torso=92, foot=(-.47, .2), toes=186, foot2=(.3, .2), toes2=0, arm=(2, 20), arm2=(70, 40))], [shape("front", "line", .035, lambda f: [hand(1)(f), hand()(f), plus(hand()(f), tuple(c * .8 for c in (hand()(f)[0] - hand(1)(f)[0], hand()(f)[1] - hand(1)(f)[1])))])], [boat])
board_ = many(line((-.95, .1), (.95, .1), width=.07), water(.04))
own("ot cd b ab,la sh,qu", "Stand-Up Paddling", [Side(hip=(0, .98), torso=78, foot=(0, .2), leg2=None, arm=(66, 4), arm2=(140, 4)), Side(hip=(-.04, .98), torso=84, foot=(0, .2), arm=(14, 10), arm2=(94, 20))], [shape("front", "line", .035, lambda f: [hand(1)(f), hand()(f), plus(hand()(f), tuple(c * 1.1 for c in (hand()(f)[0] - hand(1)(f)[0], hand()(f)[1] - hand(1)(f)[1])))])], [board_])
tempo("Kayaking | Canoeing | Stand-Up Paddling", .6, rest=.05)
holds_ = [dot(x, y, .045) for x, y in ((.26, 1.86), (-.3, 1.62), (.3, .5), (-.24, .3), (.05, 2.1), (.34, 1.2), (-.36, 1.02), (.0, .72))]
climbing = [Front(hip=(0, .9), arm=((.34, 1.6), (.26, 1.86)), arm2=((.36, 1.4), (.3, 1.62)), leg=((.34, .82), (.3, .5)), leg2=((.2, .58), (.24, .3))), Front(hip=(.02, 1.12), arm=((.26, 1.8), (.05, 2.1)), arm2=((.36, 1.5), (.3, 1.62)), leg=((.24, .84), (.3, .5)), leg2=((.32, .98), (.0, .72)))]
own("ot cd i la,fo ub,bi", "Rock Climbing | Bouldering", climbing, [], holds_)
tempo("Rock Climbing | Bouldering", .9, rest=.4)
own("ot cd i la,sh ub,ab", "Swimming, Sidestroke", [swim(arm=(172, 4), arm2=(20, 10), leg=(4, 4, 60)), swim(arm=(90, 60), arm2=(80, 40), leg=(50, 60, 40), leg2=(-10, 40, 40))], [], SURF, floor=False)
own("ot cd i qu,gl ca,ab", "Swimming with Fins", [swim(torso=2, arm=(172, 2), leg=(10, 8, 80), leg2=(-10, 6, 80)), swim(torso=2, arm=(172, 2), leg=(-10, 6, 80), leg2=(10, 8, 80))], [many(*[shape("front" if n == 0 else "far", "line", .05, lambda f, n=n: [f.legs[n]["joints"][3], plus(f.legs[n]["joints"][3], (-.22, .02))]) for n in (0, 1)])], SURF, floor=False)
own("ot cd i la,sh ub,tr", "Swimming with Pull Buoy", [swim(arm=(172, 4), arm2=(20, 10), leg=(2, 4, 60)), swim(arm=(95, 40), arm2=(-70, 60), leg=(2, 4, 60)), swim(arm=(20, 10), arm2=(172, 4), leg=(2, 4, 60)), swim(arm=(-70, 60), arm2=(95, 40), leg=(2, 4, 60))], [shape("front", "dot", .08, lambda f: [mix(f.hip, f.legs[0]["joints"][1], .7)])], SURF, loop=True, floor=False)
own("ot cd b qu,sh ab,ad", "Treading Water", [Front(hip=(0, .62), arm=((.4, 1.0), (.62, .98)), leg=((.3, .42), (.16, .1)), leg2=((.2, .28), (.3, -.06))), Front(hip=(0, .6), arm=((.36, .96), (.3, .94)), leg2=((.3, .4), (.16, .08)), leg=((.2, .26), (.3, -.08)))], [], [line((-.95, 1.12), (-.5, 1.15), (0, 1.12), (.5, 1.15), (.95, 1.12), width=.03)], floor=False)
own("bw cd b qu,sh ab,gl", "Water Aerobics", [Front(hip=(0, .92), arm=(60, 60, .9, .9), leg=(4, 4)), Front(hip=(0, .98), arm=(96, 96), leg=(24, 24))], [], [line((-.95, 1.24), (-.5, 1.27), (0, 1.24), (.5, 1.27), (.95, 1.24), width=.03)], floor=False)
own("bw cd b qu,ca gl", "Water Walking", walk(84, arms=(40, -30), elbows=60), [], [water(1.28)], loop=True, floor=False)
tempo("Swimming with Fins | Swimming with Pull Buoy | Treading Water | Water Aerobics", .4, rest=.02)
tempo("Swimming, Sidestroke", .6, rest=.2)
tempo("Water Walking", .36)
