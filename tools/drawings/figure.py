"""A figure with joints that moves between poses, for the drawings with the exercises.

Everything is measured in metres with the ground at y = 0. Seen from the side the figure looks to the right.
Angles are in degrees: 0 is to the right and 90 is up. The angles of joints say how far they bend, whatever way
the body lies: `arm=(90, 0)` is an arm straight ahead, `leg=(90, 90)` is how somebody sits.

A move is a list of poses. What stays on the same spot, like a foot on the ground or a hand on a bar, stays there in
between as well, and the knee or elbow follows. Everything else turns around its joint, as it does in a body.
"""
import math

SHIN, THIGH, LOW, UP, NECK, ARM, FORE, FOOT = .43, .42, .25, .25, .21, .30, .29, .17
ANKLE = .075
STEPS = 6


def way(angle, length=1.0):
    return length * math.cos(math.radians(angle)), length * math.sin(math.radians(angle))


def plus(a, b):
    return a[0] + b[0], a[1] + b[1]


def minus(a, b):
    return a[0] - b[0], a[1] - b[1]


def mix(a, b, u):
    if isinstance(a, tuple):
        return tuple(mix(x, y, u) for x, y in zip(a, b))
    return a + (b - a) * u


def angle_of(v):
    return math.degrees(math.atan2(v[1], v[0]))


def near(a, b):
    return math.dist(a, b) < .02


PROBLEMS = []


def wrong(text):
    """Written down instead of raised, so that all faults of a move show at once."""
    PROBLEMS.append(text)


def reach(start, target, first, second, side):
    """How far a limb with two parts turns and bends to get somewhere. [side] is 1 for an arm and -1 for a leg."""
    v = minus(target, start)
    far = math.hypot(*v)
    if far > first + second + .035:
        wrong(f"cannot reach {tuple(round(x, 2) for x in target)} from {tuple(round(x, 2) for x in start)}: {far:.2f} of {first + second:.2f}")
    far = min(max(far, abs(first - second) + .02), first + second - .0005)
    bend = 180 - math.degrees(math.acos((first ** 2 + second ** 2 - far ** 2) / (2 * first * second)))
    turn = math.degrees(math.atan2(second * math.sin(math.radians(bend)), first + second * math.cos(math.radians(bend))))
    return angle_of(v) - side * turn, bend


class Side:
    """One pose seen from the side.

    hip      where the hips are. Left out, it follows from the foot or the hand that stays in place.
    torso    the way from the hips to the chest: 90 stands up, 180 lies on the back, 0 lies face down.
    curl     how far the upper back bends forward. head bends the neck forward.
    arm      (how far the upper arm is lifted forward, how far the elbow bends), or hand = where the hand is. An elbow below
             0 is an arm that is turned outwards, as under a bar on the back.
    leg      (how far the thigh is lifted forward, how far the knee bends, how far the toes point), or foot = where the ankle is.
    toes     the angle of the foot when the ankle has a place. 0 is flat on the ground.
    grip     where the hand is, measured from the shoulder: (forward, up) for somebody who stands.
    shrug    how far the shoulders go up.
    flare    below 1 the upper arms look shorter, because the elbows point to who looks.
    arm2, hand2, grip2, leg2, foot2, toes2 are for the other side of the body, when that does something else.
    straight what the hands and feet hold goes in a straight line to the next pose.
    """

    def __init__(self, hip=None, torso=90, curl=0, head=0, arm=None, hand=None, grip=None, leg=None, foot=None, toes=0,
                 arm2=None, hand2=None, grip2=None, leg2=None, foot2=None, toes2=None, shrug=0, flare=1, on=None, straight=False):
        self.torso, self.curl, self.head, self.shrug, self.flare, self.straight = torso, curl, head, shrug, flare, straight
        self.grips = grip, grip2
        if hip is None:
            if on == "hand":
                a = torso - curl + 180 + arm[0]
                shoulder = minus(hand, plus(way(a, ARM), way(a + arm[1], FORE)))
                hip = minus(shoulder, plus(way(torso, LOW), way(torso - curl, UP)))
                arm = None
            else:
                bend = leg or (0, 0)
                ankle = foot or (0, ANKLE)
                a = torso + 180 + bend[0]
                hip = minus(ankle, plus(way(a, THIGH), way(a - bend[1], SHIN)))
                foot, leg = ankle, None
        self.hip = hip
        self.limbs(arm, hand, leg, foot, toes, arm2, hand2, leg2, foot2, toes2)

    def limbs(self, arm, hand, leg, foot, toes, arm2, hand2, leg2, foot2, toes2):
        grip, grip2 = getattr(self, "grips", (None, None))
        if arm is None and hand is None and grip is None:
            arm = (4, 8)
        if leg is None and foot is None:
            leg = (0, 0)
        if arm2 is None and hand2 is None and grip2 is None:
            arm2, hand2, grip2 = arm, hand, grip
        if leg2 is None and foot2 is None:
            leg2, foot2 = leg, foot
            toes2 = toes if toes2 is None else toes2
        self.waist = plus(self.hip, way(self.torso, LOW))
        self.shoulder = plus(self.waist, way(self.torso - self.curl, UP))
        self.skull = plus(self.shoulder, way(self.torso - self.curl - self.head, NECK))
        self.top = plus(self.shoulder, way(self.torso - self.curl, self.shrug))
        self.arms = [self.arm(arm, hand, grip), self.arm(arm2, hand2, grip2)]
        self.legs = [self.leg(leg, foot, toes), self.leg(leg2, foot2, toes2 or 0)]

    def at(self, forward, up):
        """A place on or next to the chest."""
        a = self.torso - self.curl
        return plus(self.top, plus(way(a - 90, forward), way(a, up)))

    def arm(self, bend, hand, grip):
        up = self.torso - self.curl + 180
        if hand is not None or grip is not None:
            a, e = reach(self.top, hand or self.at(*grip), ARM * self.flare, FORE, 1)
            flex = (a - up + 120) % 360 - 120
        else:
            flex, e = bend
        a = up + flex
        elbow = plus(self.top, way(a, ARM * self.flare))
        if not -190 <= flex <= 290 or not -165 <= e <= 172:
            wrong(f"an arm does not go there: lifted {flex:.0f}, bent {e:.0f}")
        return dict(bend=(flex, e), joints=(self.top, elbow, plus(elbow, way(a + e, FORE))))

    def leg(self, bend, foot, toes):
        if foot is not None:
            a, k = reach(self.hip, foot, THIGH, SHIN, -1)
            flex = (a - self.torso - 180 + 120) % 360 - 120
            tip = toes
        else:
            flex, k = bend[:2]
            a = self.torso + 180 + flex
            tip = a - k + 90 - (bend[2] if len(bend) > 2 else 15)
        if not -75 <= flex <= 173 or not -8 <= k <= 172:
            wrong(f"a leg does not go there: lifted {flex:.0f}, bent {k:.0f}")
        a = self.torso + 180 + flex
        knee = plus(self.hip, way(a, THIGH))
        ankle = plus(knee, way(a - k, SHIN))
        return dict(bend=(flex, k), toes=tip, joints=(self.hip, knee, ankle, plus(ankle, plus(way(tip, FOOT), way(tip - 90, .03)))))


def flat(tip, height):
    """The nearest way for the toes to point that does not go into the ground."""
    least = max(-1.0, min(1.0, (.04 - height) / FOOT))
    if math.sin(math.radians(tip)) >= least:
        return tip
    a = math.degrees(math.asin(least))
    return min((a, 180 - a), key=lambda way_: abs((way_ - tip + 180) % 360 - 180))


def grounded(pose):
    """The same pose without anything in the ground: a foot or hand that would be, stays on it, and the knee or elbow bends."""
    for _ in range(3):
        deep = min(leg["joints"][1][1] for leg in pose.legs)
        args, changed = {}, False
        for i, name in ((0, ""), (1, "2")):
            arm, leg = pose.arms[i], pose.legs[i]
            hand, ankle = arm["joints"][2], leg["joints"][2]
            low = hand[1] < .035
            args["hand" + name], args["arm" + name] = ((hand[0], .045), None) if low else (None, arm["bend"])
            foot = ankle[1] < .05
            place = (ankle[0], .06) if foot else ankle
            tip = flat(leg["toes"], place[1])
            changed |= low or foot or abs(tip - leg["toes"]) > 1
            args["foot" + name], args["leg" + name], args["toes" + name] = place, None, tip
        if deep < .04:
            pose.hip = plus(pose.hip, (0, .06 - deep))
        elif not changed:
            return pose
        kept, pose.grips = getattr(pose, "grips", (None, None)), (None, None)
        faults = len(PROBLEMS)
        pose.limbs(**args)
        del PROBLEMS[faults:]
        pose.grips = kept
    return pose


def grounded_front(pose):
    lift = lambda limb, low: tuple(p if p[1] >= y else (p[0], y) for p, y in zip(limb, low))
    pose.arms = [lift(limb, (.05, .05, .045)) for limb in pose.arms]
    pose.legs = [lift(limb, (.07, .07, .055, .035)) for limb in pose.legs]
    return pose


def over(x, y):
    """An arm that goes round, as in swimming, does not come back the way it went."""
    return (x[0] + (360 if x[0] < y[0] else -360), x[1]) if abs(x[0] - y[0]) > 230 else x


def between(a, b, u):
    """The pose on the way from one to the other."""
    pose = Side.__new__(Side)
    pose.torso, pose.curl, pose.head = mix(a.torso, b.torso, u), mix(a.curl, b.curl, u), mix(a.head, b.head, u)
    pose.hip, pose.shrug, pose.flare, pose.straight = mix(a.hip, b.hip, u), mix(a.shrug, b.shrug, u), mix(a.flare, b.flare, u), a.straight
    args = {}
    for i, name in ((0, ""), (1, "2")):
        x, y = a.arms[i], b.arms[i]
        ends = x["joints"][2], y["joints"][2]
        args["hand" + name], args["arm" + name] = (mix(*ends, u), None) if near(*ends) or a.straight else (None, mix(over(x["bend"], y["bend"]), y["bend"], u))
        x, y = a.legs[i], b.legs[i]
        ends = x["joints"][2], y["joints"][2]
        turn = (y["toes"] - x["toes"] + 180) % 360 - 180
        tip = x["toes"] + turn * u
        if near(*ends) or a.straight:
            args["foot" + name], args["leg" + name], args["toes" + name] = mix(*ends, u), None, tip
        else:
            bend = mix(x["bend"], y["bend"], u)
            low = mix(a.torso, b.torso, u) + 180 + bend[0] - bend[1]
            args["leg" + name], args["foot" + name], args["toes" + name] = (*bend, low + 90 - tip), None, None
    pose.limbs(**args)
    return pose


class Front:
    """One pose seen from the front or the back. Both sides are the same unless `arm2` or `leg2` says something else.

    Angles of limbs: 0 hangs down, 90 points out to the side, 180 is up, and below 0 goes to the middle. The two numbers
    after them make a part shorter, for when it comes towards who looks.
    `leg` can also be (knee, ankle) as places, with x counted from the middle of the body.
    size makes the trunk shorter, for somebody who bends over towards who looks.
    """

    def __init__(self, hip=None, lean=90, arm=(6, 4), leg=(5, 3), arm2=None, leg2=None, turn=0, tilt=0, size=1, shrug=0):
        self.lean, self.turn, self.tilt = lean, turn, tilt
        arms, legs = [arm, arm2 or arm], [leg, leg2 or leg]
        if hip is None:
            if isinstance(leg[0], tuple):
                wrong("a front pose with places needs its hips")
            hip = (0, ANKLE + sum(way(a - 90, l * s)[1] * -1 for a, l, s in zip(leg[:2], (THIGH, SHIN), (*leg[2:], 1, 1))))
        self.hip = hip
        self.chest = plus(hip, way(lean, (LOW + UP) * size))
        self.skull = plus(self.chest, way(lean - tilt, (NECK + .02) * (size if size > .75 else size * .6)))
        self.spec = arms, legs
        out = lean - 90
        self.arms, self.legs = [], []
        for side, spec in zip((1, -1), arms):
            start = plus(self.chest, plus(way(out, side * .165), way(lean, shrug - .035)))
            self.arms.append(self.limb(start, side, spec, (ARM, FORE), hip))
        for side, spec in zip((1, -1), legs):
            start = plus(hip, way(out, side * .085))
            joints = self.limb(start, side, spec, (THIGH, SHIN), hip)
            toe = plus(joints[2], (side * .045, -.045)) if len(spec) < 5 else plus(joints[2], (side * spec[4][0], spec[4][1]))
            self.legs.append((*joints, toe))
        if turn:
            c, s = math.cos(math.radians(turn)), math.sin(math.radians(turn))
            spin = lambda p: plus(hip, ((p[0] - hip[0]) * c - (p[1] - hip[1]) * s, (p[0] - hip[0]) * s + (p[1] - hip[1]) * c))
            self.chest, self.skull = spin(self.chest), spin(self.skull)
            self.arms = [tuple(map(spin, l)) for l in self.arms]
            self.legs = [tuple(map(spin, l)) for l in self.legs]

    @staticmethod
    def limb(start, side, spec, lengths, middle):
        if isinstance(spec[0], tuple):
            return (start, *((middle[0] + side * x, y) for x, y in spec[:2]))
        size = (*spec[2:4], 1, 1)[:2] if len(spec) > 2 else (1, 1)
        joint = plus(start, (side * lengths[0] * size[0] * math.sin(math.radians(spec[0])), -lengths[0] * size[0] * math.cos(math.radians(spec[0]))))
        return start, joint, plus(joint, (side * lengths[1] * size[1] * math.sin(math.radians(spec[1])), -lengths[1] * size[1] * math.cos(math.radians(spec[1]))))


def between_fronts(a, b, u):
    pose = Front.__new__(Front)
    pose.hip, pose.chest, pose.skull = mix(a.hip, b.hip, u), mix(a.chest, b.chest, u), mix(a.skull, b.skull, u)
    pose.lean, pose.turn, pose.tilt = mix(a.lean, b.lean, u), mix(a.turn, b.turn, u), 0
    pose.arms, pose.legs = [], []
    for list_, x, y in ((pose.arms, a.arms, b.arms), (pose.legs, a.legs, b.legs)):
        for i in (0, 1):
            list_.append(swing(x[i], y[i], u))
    return pose


def swing(x, y, u):
    """A limb on its way: each part turns, unless its end stays where it is."""
    if near(x[2], y[2]):
        return tuple(mix(p, q, u) for p, q in zip(x, y))
    points = [mix(x[0], y[0], u)]
    for i in range(1, len(x)):
        v, w = minus(x[i], x[i - 1]), minus(y[i], y[i - 1])
        turn = (angle_of(w) - angle_of(v) + 180) % 360 - 180
        points.append(plus(points[-1], way(angle_of(v) + turn * u, mix(math.hypot(*v), math.hypot(*w), u))))
    return tuple(points)


class Drawing:
    """The shapes of one move. A shape is (layer, kind, width, name, places in every frame)."""

    def __init__(self, poses, gear=(), props=(), loop=False, floor=True):
        self.loop, self.floor, self.once = loop, floor, False
        self.pace, self.rest = (.5, 0) if loop else (.85 if len(poses) < 3 else .6, .3)
        self.side = isinstance(poses[0], Side)
        step = between if self.side else between_fronts
        if floor:
            settle = grounded if self.side else grounded_front
            poses = [settle(p) for p in poses]
            way_there = step
            step = lambda a, b, u: settle(way_there(a, b, u))
        self.frames = [poses[0]]
        around = [*poses, poses[0]] if loop else poses
        for a, b in zip(around, around[1:]):
            self.frames += [step(a, b, i / STEPS) for i in range(1, STEPS + 1)]
        if loop:
            self.frames.pop()
        if len(poses) == 1:
            self.frames = poses
        self.shapes = []
        for prop in props:
            prop(self, "behind")
        for g in gear:
            g(self, "behind")
        self.body(gear)
        for g in gear:
            g(self, "front")
        for prop in props:
            prop(self, "front")

    def add(self, layer, kind, width, name, places):
        """[places] gives the points in one frame, or is a list of points that never move."""
        frames = [places(f, i) for i, f in enumerate(self.frames)] if callable(places) else [places]
        if all(all(near(p, q) and math.dist(p, q) < .0015 for p, q in zip(frames[0], f)) for f in frames[1:]):
            frames = frames[:1]
        self.shapes.append([layer, kind, width, name, frames])

    def body(self, gear):
        if self.side:
            far = (.05, .012)
            moved = lambda points: [plus(p, far) for p in points]
            self.add("far", "line", .1, "arm2", lambda f, i: moved(f.arms[1]["joints"][:2]))
            self.add("far", "line", .078, "fore2", lambda f, i: moved(f.arms[1]["joints"][1:]))
            for g in gear:
                g(self, "far")
            self.add("far", "line", .078, "foot2", lambda f, i: moved(f.legs[1]["joints"][2:]))
            self.add("far", "line", .1, "shin2", lambda f, i: moved(f.legs[1]["joints"][1:3]))
            self.add("far", "line", .14, "thigh2", lambda f, i: moved(f.legs[1]["joints"][:2]))
            self.add("body", "dot", .115, "head", lambda f, i: [f.skull])
            self.add("body", "line", .085, "neck", lambda f, i: [f.shoulder, mix(f.shoulder, f.skull, .5)])
            self.add("body", "line", .2, "torso", lambda f, i: [f.hip, f.waist, f.shoulder])
            self.add("gap", "line", .185, "", lambda f, i: [f.hip, mix(f.legs[0]["joints"][0], f.legs[0]["joints"][1], 1.0)])
            self.add("gap", "line", .125, "", lambda f, i: f.legs[0]["joints"][1:3])
            self.add("body", "line", .078, "foot", lambda f, i: f.legs[0]["joints"][2:])
            self.add("body", "line", .1, "shin", lambda f, i: f.legs[0]["joints"][1:3])
            self.add("body", "line", .14, "thigh", lambda f, i: f.legs[0]["joints"][:2])
            for g in gear:
                g(self, "middle")
            self.add("gap", "line", .14, "", lambda f, i: f.arms[0]["joints"][:2])
            self.add("gap", "line", .115, "", lambda f, i: f.arms[0]["joints"][1:])
            self.add("body", "line", .1, "arm", lambda f, i: f.arms[0]["joints"][:2])
            self.add("body", "line", .078, "fore", lambda f, i: f.arms[0]["joints"][1:])
        else:
            for n, tag in ((0, ""), (1, "2")):
                self.add("body", "line", .075, "foot" + tag, lambda f, i, n=n: f.legs[n][2:])
                self.add("body", "line", .1, "shin" + tag, lambda f, i, n=n: f.legs[n][1:3])
                self.add("body", "line", .135, "thigh" + tag, lambda f, i, n=n: f.legs[n][:2])
            self.add("body", "dot", .115, "head", lambda f, i: [f.skull])
            self.add("body", "line", .085, "neck", lambda f, i: [f.chest, mix(f.chest, f.skull, .5)])
            self.add("body", "area", .1, "torso", lambda f, i: self.trunk(f))
            for g in gear:
                g(self, "middle")
            for n, tag in ((0, ""), (1, "2")):
                self.add("gap", "line", .13, "", lambda f, i, n=n: f.arms[n][:2])
                self.add("gap", "line", .11, "", lambda f, i, n=n: f.arms[n][1:])
                self.add("body", "line", .098, "arm" + tag, lambda f, i, n=n: f.arms[n][:2])
                self.add("body", "line", .076, "fore" + tag, lambda f, i, n=n: f.arms[n][1:])

    @staticmethod
    def trunk(f):
        across = minus(f.arms[0][0], f.arms[1][0])
        wide = math.hypot(*across) or 1
        x, y = across[0] / wide, across[1] / wide
        up = minus(f.chest, f.hip)
        top = plus(f.hip, (up[0] * .9, up[1] * .9))
        middle = plus(f.hip, (up[0] * .42, up[1] * .42))
        at = lambda p, w: (plus(p, (x * w, y * w)), plus(p, (-x * w, -y * w)))
        (a, b), (c, d), (e, g) = at(top, .125), at(middle, .078), at(f.hip, .088)
        return [a, c, e, g, d, b]

    def bounds(self):
        points = [(x, y, s[2] / 2 if s[1] in ("line", "area") else s[2]) for s in self.shapes if s[0] != "gap" for f in s[4] for x, y in f]
        return min(x - w for x, y, w in points), min(y - w for x, y, w in points), max(x + w for x, y, w in points), max(y + w for x, y, w in points)
