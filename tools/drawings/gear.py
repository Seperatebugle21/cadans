"""What somebody holds, lies on or pushes against. Everything here is a function that adds its shapes to a drawing."""
import math

from figure import Side, minus, mix, plus, way

GEAR, PROP = "gear", "prop"


def hand(n=0, off=(0, 0)):
    def place(f):
        if isinstance(f, Side):
            p = f.arms[n]["joints"][2]
            return plus(p, (.05, .012)) if n else p
        return f.arms[n][2]
    return lambda f: plus(place(f), off)


def fore(f, n=0):
    j = f.arms[n]["joints"] if isinstance(f, Side) else f.arms[n]
    x, y = minus(j[2], j[1])
    s = math.hypot(x, y) or 1
    return x / s, y / s


def shape(stage, kind, width, place, layer=GEAR, name=""):
    def draw(d, now):
        if now == stage:
            d.add(layer, kind, width, name, lambda f, i: place(f))
    return draw


def many(*parts):
    def draw(d, now):
        for p in parts:
            p(d, now)
    return draw


def still(kind, width, *points, stage="behind", layer=PROP):
    def draw(d, now):
        if now == stage:
            d.add(layer, kind, width, "", list(points))
    return draw


# What is held, seen from the side

def plates(place, r=.17, stage="front"):
    """A barbell seen from its end."""
    return many(shape(stage, "ring", r, lambda f: [place(f)]), shape(stage, "dot", .035, lambda f: [place(f)]))


def barbell(r=.17):
    return plates(hand(), r)


def bar():
    return shape("front", "dot", .04, lambda f: [hand()(f)])


def on_back(r=.17):
    return plates(lambda f: f.at(-.1, .03), r)


def on_chest(r=.17):
    return plates(lambda f: f.at(.12, .0), r)


def on_hips(r=.17):
    return plates(lambda f: plus(f.hip, way(f.torso - 90, .14)), r)


def dumbbell(n=0, stage=None):
    """Seen from its end, as when both palms look forward or back."""
    return many(shape(stage or ("far" if n else "front"), "dot", .072, lambda f: [hand(n)(f)]), *([] if n else [shape(stage or "front", "dot", .026, lambda f: [hand(n)(f)], layer="gap")]))


def two(kind, **k):
    return many(kind(1, **k), kind(0, **k))


def bar_with_heads(ends, stage):
    def heads(f, i):
        a, b = ends(f)
        x, y = minus(b, a)
        s = math.hypot(x, y) or 1
        u, v = -y / s * .045, x / s * .045
        p = (a, b)[i]
        return [plus(p, (u, v)), plus(p, (-u, -v))]
    return many(shape(stage, "line", .038, lambda f: list(ends(f))), shape(stage, "line", .06, lambda f: heads(f, 0)), shape(stage, "line", .06, lambda f: heads(f, 1)))


def hammer(n=0, stage=None):
    """A dumbbell with the thumb up: its length crosses the lower arm."""
    def ends(f):
        x, y = fore(f, n)
        p = hand(n)(f)
        return plus(p, (-y * .1, x * .1)), plus(p, (y * .1, -x * .1))
    return bar_with_heads(ends, stage or ("far" if n else "front"))


def upright(n=0, down=.12, stage="front"):
    """One dumbbell held at its top end, that hangs down from both hands."""
    return bar_with_heads(lambda f: (plus(hand(n)(f), (.02, 0)), plus(hand(n)(f), (.02, -down * 2))), stage)


def along(n=0, length=.12, stage="front"):
    """One dumbbell in both hands that points the way of the lower arm."""
    def ends(f):
        x, y = fore(f, n)
        p = hand(n)(f)
        return plus(p, (x * .02, y * .02)), plus(p, (x * length * 2, y * length * 2))
    return bar_with_heads(ends, stage)


def kettlebell(n=0, to=None, stage=None):
    """[to] is the way from the hand to the ball: down, unless something else is said, or "arm" for the way of the arm."""
    def ball(f):
        x, y = (0, -1) if to is None else fore(f, n) if to == "arm" else to
        return plus(hand(n)(f), (x * .15, y * .15))
    stage = stage or ("far" if n else "front")
    return many(shape(stage, "line", .035, lambda f: [hand(n)(f), ball(f)]), shape(stage, "dot", .095, lambda f: [ball(f)]))


def disc(r=.15, off=0):
    """A plate held with both hands."""
    def place(f):
        x, y = fore(f)
        return [plus(hand()(f), (x * off, y * off))]
    return many(shape("front", "ring", r, place), shape("front", "dot", .03, place))


def med_ball(r=.13, off=.06):
    def place(f):
        x, y = fore(f)
        return [plus(hand()(f), (x * off, y * off))]
    return shape("middle", "dot", r, place)


def rope(x, y, n=0, tower=True, grip=True, stage="front", foot=False):
    """A cable from a pulley to a hand, or to an ankle."""
    end = (lambda f: f.legs[n]["joints"][2] if isinstance(f, Side) else f.legs[n][2]) if foot else hand(n)
    parts = [shape(stage, "line", .018, lambda f: [(x, y), end(f)])]
    if grip:
        parts.append(shape(stage, "dot", .042, lambda f: [end(f)]))
    if tower:
        parts.append(column(x, y))
    return many(*parts)


def column(x, y, top=None):
    """The post of a cable machine with its pulley."""
    side = .06 if x > 0 else -.06
    return many(still("line", .07, (x + side, .03), (x + side, top or max(1.95, y + .1))), still("dot", .055, (x, y), stage="front"))


def band(x, y, n=0, stage="front", foot=False):
    end = (lambda f: f.legs[n]["joints"][2] if isinstance(f, Side) else f.legs[n][2]) if foot else hand(n)
    return shape(stage, "line", .03, lambda f: [(x, y), end(f)])


def between_places(a, b, width=.03, stage="front"):
    return shape(stage, "line", width, lambda f: [a(f), b(f)])


def chain(place):
    return shape("behind", "line", .03, lambda f: [place(f), (place(f)[0], .02)])


# What is held, seen from the front

def long_bar(wide=.78, plate=.34, bend=False, stage="middle", off=0):
    """A barbell through both hands."""
    def ends(f):
        a, b = f.arms[0][2], f.arms[1][2]
        m = mix(a, b, .5)
        x, y = minus(a, b)
        s = math.hypot(x, y) or 1
        x, y = x / s, y / s
        m = plus(m, (-y * off, x * off))
        return m, (x, y)
    def at(f, side, w, v=0):
        m, (x, y) = ends(f)
        return plus(m, (x * side * w - y * v, y * side * w + x * v))
    parts = [shape(stage, "line", .035, lambda f: [at(f, -1, wide + .06), at(f, 1, wide + .06)])]
    if plate:
        for side in (-1, 1):
            parts.append(shape(stage, "line", .055, lambda f, side=side: [at(f, side, wide - .02, plate / 2), at(f, side, wide - .02, -plate / 2)]))
    return many(*parts)


def bell(n=0, stage="front", flat=True, turned=0):
    """A dumbbell seen from the front: lying in the picture, or from its end."""
    if not flat:
        return many(shape(stage, "dot", .075, lambda f: [f.arms[n][2]]), shape(stage, "dot", .027, lambda f: [f.arms[n][2]], layer="gap"))
    x, y = way(turned, .1)
    return bar_with_heads(lambda f: (plus(f.arms[n][2], (-x, -y)), plus(f.arms[n][2], (x, y))), stage)


def cross_bell(n=0, stage="front"):
    """A dumbbell that crosses the lower arm."""
    def ends(f):
        x, y = fore(f, n)
        p = f.arms[n][2]
        return plus(p, (-y * .1, x * .1)), plus(p, (y * .1, -x * .1))
    return bar_with_heads(ends, stage)


# Furniture

def pad(a, b, width=.08, legs=True, stage="behind"):
    """Something soft to lie or sit on, with legs to the ground."""
    parts = [still("line", width, a, b, stage=stage)]
    if legs:
        for t in (.15, .85):
            x, y = mix(a, b, t)
            parts.insert(0, still("line", .04, (x, y), (x, .02), stage=stage))
    return many(*parts)


def box(x0, x1, h, stage="behind"):
    e = .025
    return still("area", .05, (x0 + e, e), (x1 - e, e), (x1 - e, h - e), (x0 + e, h - e), stage=stage)


def wall(x):
    return still("line", .06, (x, .02), (x, 1.95))


def post(x, y, width=.05, stage="behind"):
    return still("line", width, (x, .02), (x, y), stage=stage)


def line(*points, width=.05, stage="behind", layer=PROP):
    return still("line", width, *points, stage=stage, layer=layer)


def dot(x, y, r, stage="behind", layer=PROP):
    return still("dot", r, (x, y), stage=stage, layer=layer)


def ring(x, y, r, stage="behind", layer=PROP):
    return still("ring", r, (x, y), stage=stage, layer=layer)


def at_foot(width=.07, length=.36, off=.07, n=0, stage="front", tilt=0):
    """A plate that the feet push against."""
    def place(f):
        j = f.legs[n]["joints"]
        a, t = j[2], j[3]
        x, y = minus(t, a)
        s = math.hypot(x, y)
        x, y = x / s, y / s
        m = plus(plus(a, (x * .06, y * .06)), (y * off, -x * off))
        return [plus(m, (-x * length / 2, -y * length / 2)), plus(m, (x * length / 2, y * length / 2))]
    return shape(stage, "line", width, place, layer=PROP)


def roller(place, r=.06, stage="front", layer=PROP):
    return shape(stage, "dot", r, lambda f: [place(f)], layer=layer)


def shin(t=.85, off=0, n=0):
    """A place on the lower leg. [off] is to the front."""
    def place(f):
        _, k, a = f.legs[n]["joints"][:3]
        x, y = minus(a, k)
        s = math.hypot(x, y)
        return plus(mix(k, a, t), (-y / s * off, x / s * off))
    return place


def lever(pivot, place, width=.05, stage="behind"):
    """An arm of a machine that turns around one place."""
    return shape(stage, "line", width, lambda f: [pivot, place(f)], layer=PROP)


# More of what is held, for the exercises that we added ourselves

def sandbag(place=None, n=0):
    """A soft bag that lies in both arms, seen from its end."""
    at = place or hand(n)
    return many(shape("middle", "line", .23, lambda f: [plus(at(f), (-.03, .0)), plus(at(f), (.05, .0))]), shape("middle", "line", .03, lambda f: [plus(at(f), (.02, .09)), plus(at(f), (.02, -.09))], layer="gap"))


def flat_plate(place=None, half=.2, width=.055, stage="front"):
    """A plate that lies flat, seen from its side."""
    at = place or hand()
    return shape(stage, "line", width, lambda f: [plus(at(f), (-half, 0)), plus(at(f), (half, 0))])


def on_spot(place, kind=dumbbell):
    """What rests on the body instead of in a hand."""
    if kind is kettlebell:
        return many(shape("front", "dot", .095, lambda f: [place(f)]), shape("front", "ring", .06, lambda f: [plus(place(f), (0, .11))]))
    if kind is hammer:
        return bar_with_heads(lambda f: (plus(place(f), (-.1, 0)), plus(place(f), (.1, 0))), "front")
    return many(shape("front", "dot", .072, lambda f: [place(f)]), shape("front", "dot", .026, lambda f: [place(f)], layer="gap"))


def hip_belt(n=.42):
    """A plate that hangs from the hips."""
    return many(shape("front", "line", .025, lambda f: [f.hip, plus(f.hip, (0, -n))]), shape("front", "ring", .14, lambda f: [plus(f.hip, (0, -n - .12))]), shape("front", "dot", .03, lambda f: [plus(f.hip, (0, -n - .12))]))


def two_rings(y=2.3, r=.085):
    """Rings on straps, seen from the front."""
    return many(*[many(shape("behind", "line", .028, lambda f, n=n: [(f.arms[n][2][0] * .92, y), f.arms[n][2]]), shape("front", "ring", r, lambda f, n=n: [plus(f.arms[n][2], (0, -.03))])) for n in (0, 1)])


def straps_from(x, y=1.95, n=None, width=.028):
    """Straps from above to the hands, seen from the side."""
    hands = (0,) if n is None else (n,)
    return many(*[many(shape("front", "line", width, lambda f, h=h: [(x, y), hand(h)(f)]), shape("front", "dot", .042, lambda f, h=h: [hand(h)(f)])) for h in hands])


def foot_straps(x, y=1.7):
    return many(shape("front", "line", .028, lambda f: [(x, y), f.legs[0]["joints"][2]]), shape("front", "dot", .042, lambda f: [f.legs[0]["joints"][2]]))


def crossbeam(x0, x1, y):
    return still("line", .05, (x0, y), (x1, y))


def cuffs(r=.055):
    """Small weights around the ankles."""
    return shape("front", "dot", r, lambda f: [f.legs[0]["joints"][2] if isinstance(f, Side) else f.legs[0][2]])


def loop_band(part=1, width=.045):
    """A small band around both legs: 1 above the knees and 2 at the ankles, seen from the front."""
    def place(f, n):
        a, b, c = f.legs[n][:3]
        return mix(a, b, .86) if part == 1 else mix(b, c, .9)
    return shape("front", "line", width, lambda f: [place(f, 0), place(f, 1)])
