"""Trains the head on weighed plates (from above with their height, and from the side), on pictures with boxes and on pictures of dishes. python train2.py <out> <minutes>"""

import os

CADANS = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
import sys, os, time, json, collections, numpy as np

os.environ["TF_CPP_MIN_LOG_LEVEL"] = "3"
import tensorflow as tf, weighed as labels, head as head3
from head import sg

tf.config.threading.set_intra_op_parallelism_threads(int(os.environ.get("CORES", "3")))
tf.config.optimizer.set_experimental_options({"auto_mixed_precision_onednn_bfloat16": True})
PARTS = os.environ.get("PARTS", "over,side,oi,dish").split(",")
rng = np.random.default_rng(0)
names, val, dish, test = labels.load()
A = np.load("w/app.npz")
TA, MAP, DA = A["T"], A["M"], A["dens"]
NA = len(TA)
APP = [str(n) for n in A["names"]]
W = np.load("w/words.npz")
cnt = sum((d[1] > 0).astype(int) for d in dish.values())
rest = np.array([i for i in range(len(names)) if MAP[i] < 0 and cnt[i] >= 8 and names[i] != "deprecated"])
NQ = NA + len(rest)
P2 = np.zeros((len(names), NQ), np.float32)
for i in range(len(names)):
    if MAP[i] >= 0:
        P2[i, MAP[i]] = 1
    elif i in rest:
        P2[i, NA + list(rest).index(i)] = 1
G = {i: d[1] @ P2 for i, d in dish.items()}
TV = {i: np.concatenate([[d[1].sum()], d[1] @ val]) for i, d in dish.items()}  # grams, kcal, fat, carb, protein as weighed
tg = sum(d[1] for d in dish.values())
VQ = (P2.T @ (tg[:, None] * val)) / np.maximum(P2.T @ tg, 1e-6)[:, None]
weighed = P2.T @ cnt >= 8
wide = collections.defaultdict(list)
import csv


def catalog():
    """kcal and the rest in a gram, for foods that were never weighed, out of the food list of the app."""
    import sqlite3, glob

    f = sorted(glob.glob(CADANS + "/**/generic.db", recursive=True), key=os.path.getmtime)[-1]
    c = sqlite3.connect(f)
    return c


if os.path.exists("w/appval.npy"):
    V = np.load("w/appval.npy")
    VQ[:NA] = np.where(weighed[:NA, None], VQ[:NA], V)
TR = W["n5"][rest]
mean = np.concatenate([TA, W["oi"]]).mean(0).astype(np.float32)
TQ = np.concatenate([TA, TR])
med = np.array([np.median([g[k] for g in G.values() if g[k] > 0]) if weighed[k] else 30 for k in range(NQ)])
DQ = np.concatenate([DA, np.clip(med[NA:] / 60, 0.01, 1)]).astype(np.float32)
big = np.maximum(med, 3)
seen = (med > 5).astype(np.float32)
SIM = (lambda t: t @ t.T)((TQ - mean) / np.linalg.norm(TQ - mean, axis=1, keepdims=True)).astype(np.float32)
# A food without weighed plates is no fault when it looks like one that is there.
NEG = np.clip(1.15 - 1.3 * np.maximum(SIM, 0), 0, 1)
NEG[weighed] = np.clip(1.6 - 1.4 * np.maximum(SIM[weighed], 0), 0.15, 1)
np.fill_diagonal(NEG, 0)
OI = [str(n) for n in W["oin"]]
NOFOOD = {
    "Fork",
    "Knife",
    "Spoon",
    "Chopsticks",
    "Tableware",
    "Food",
    "Cutting board",
    "Snack",
    "Wok",
    "Frying pan",
    "Mixing bowl",
    "Fast food",
    "Baked goods",
    "Dessert",
}
FOOD = [n for n in OI if n not in NOFOOD]
TO = W["oi"][[OI.index(n) for n in FOOD]]
at = {n: k for k, n in enumerate(FOOD)}
BOX = json.loads(str(A["box"]))
LOOSEBOX = {
    "Salad",
    "Cheese",
    "Cake",
    "Pizza",
    "Egg",
    "Bread",
    "Sandwich",
    "Pasta",
    "Carrot",
    "Potato",
    "Pastry",
    "Tart",
    "Candy",
    "Squash (Plant)",
    "Mushroom",
    "Ice cream",
    "Zucchini",
}
ONE = [(at[n], l[0]) for n, l in BOX.items() if n in at and len(l) == 1 and n not in LOOSEBOX]
OC = np.array([a for a, _ in ONE])
OA = np.array([b for _, b in ONE])
TB = np.concatenate([TO, TA[OA]])


def usual(T):
    """How much every text usually looks like a picture of food, and the spread, for the whole picture and for its best places."""
    Q = (T - mean).T
    nrm = lambda x: x / np.linalg.norm(x, axis=-1, keepdims=True)
    al = np.load("w/align.npz")
    D = np.load("w/dish.npz")["pool"].astype(np.float32)
    O = np.load("w/oi.npz")["pool"].astype(np.float32)[::3]
    B = nrm(np.concatenate([D, O])) @ Q
    K = np.load("w/dish.tok.npy", mmap_mode="r")
    i = np.sort(np.random.default_rng(0).choice(len(K), 1500, replace=False))
    f = lambda x: nrm(x.astype(np.float32) / 24 @ al["w"] + al["b"]) @ Q
    P = np.stack([np.sort(f(K[j]), 0)[-12:].mean(0) for j in i])
    return np.stack([B.mean(0), B.std(0), P.mean(0), P.std(0)]).astype(np.float32)


if not os.path.exists("w/usual.npz") or np.load("w/usual.npz")["q"].shape[1] != NQ:
    np.savez("w/usual.npz", q=usual(TQ), b=usual(TB))
SQ, SB = [np.load("w/usual.npz")[k] for k in "qb"]
DISHES = {
    "Plate",
    "Bowl",
    "Platter",
    "Saucer",
    "Coffee cup",
    "Mug",
    "Bottle",
    "Wine",
    "Wine glass",
    "Beer",
    "Cocktail",
    "Juice",
    "Coffee (drink)",
    "Tea",
    "Milk",
    "Cake stand",
    "Serving tray",
}
ok = lambda i: i in G and 5 < TV[i][0] < 1500


class Part:
    def __init__(s, kind):
        s.kind = kind
        s.K = np.load(f"w/{kind}.tok.npy", mmap_mode="r")
        m = np.load(f"w/{kind}.npz")
        s.P = m["pool"].astype(np.float32)
        s.A = m["area"]
        s.id = json.load(open(f"w/{kind}.json"))
        H = m["H"]
        n = len(s.id)
        s.M = np.ones((n, 256), np.float32)
        s.H = np.full((n, 256), np.nan, np.float32)
        if kind == "over":
            c = np.arange(16) * 16 + 8.0
            u, v = np.meshgrid(c, c)
            q = np.stack([u.ravel(), v.ravel(), np.ones(256)])
            p = H @ q
            p = p[:, :2] / p[:, 2:]
            s.R = np.sqrt((p[:, 0] - 320) ** 2 + (p[:, 1] - 240) ** 2) * 0.0772
            s.M = (s.R < 19).astype(np.float32)
            s.A = s.A * s.M
            s.H = np.load("w/over.h.npy").astype(np.float32)
            s.H[s.R > 11.5] = np.nan
            s.H = np.clip(s.H, 0, 12)
            s.H[(s.R > 19) & (s.R < 26)] = 0
        s.dish = [i if kind == "over" else "_".join(i.split("_")[:2]) if kind == "side" else i for i, _ in s.id]
        if kind == "side":
            s.cam = np.array([ord(i.split("_")[-1 if len(i.split("_")) < 4 else 2][-1].upper()) % 4 for i, _ in s.id])
        if kind == "oi":
            s.box = json.load(open("oi/boxes.json"))
            s.train = np.arange(n)
            s.train = s.train[s.train % 15 != 0]
            s.hold = np.arange(0, n, 15)
        elif kind == "dish":
            J = json.load(open("dish/classes.json"))
            L = json.load(open("dish/labels.json"))
            s.lab = [[([APP.index(x) for x in J[k]["foods"]], c) for k, c in L[i].items() if J[k]["foods"]] for i in s.dish]
            good = np.array([bool(l) and s.P[k].any() for k, l in enumerate(s.lab)])
            s.hold = np.nonzero(good & (np.arange(n) % 15 == 0))[0]
            s.train = np.nonzero(good & (np.arange(n) % 15 != 0))[0]
        else:
            s.train = np.array([k for k, d in enumerate(s.dish) if ok(d) and d not in test])
            s.hold = np.array([k for k, d in enumerate(s.dish) if ok(d) and d in test and (kind == "side" or s.id[k][1] == 0)])
            if kind == "over":
                s.hold3 = np.array([k for k, d in enumerate(s.dish) if ok(d) and d in test and s.id[k][1] > 0])

    def take(s, i):
        i = np.asarray(i)
        o = np.argsort(i)
        r = np.empty((len(i), 256, 384), np.float32)
        r[o] = s.K[i[o]]
        return r / 24, s.P[i]


START = (0.9, 0.3, 0.7, -3.6)
if os.path.exists("w/start.npy"):
    START = tuple(float(x) for x in np.load("w/start.npy"))


def net_new(seed=0):
    al = np.load("w/align.npz")
    return head3.Head(
        own=NA, align=(al["w"], al["b"]), layers=int(os.environ.get("LAYERS", "2")), D=int(os.environ.get("WIDTH", "256")), seed=seed, start=START
    )


def restore(f):
    net = net_new()
    z = np.load(f)
    for i, v in enumerate(net.trainable_variables):
        v.assign(z[f"v{i}"])
    return net


def queries(net):
    return net.foods(TQ, mean, DQ, SQ, NA, weighed.astype(np.float32))


if __name__ == "__main__":
    out, minutes = sys.argv[1], float(sys.argv[2])
    P = {k: Part(k) for k in PARTS if k != "mix"}
    print({k: (len(p.train), len(p.hold)) for k, p in P.items()}, "foods", NQ, "weighed", int(weighed.sum()), "boxes", len(ONE), flush=True)
    net = net_new()
    V = net.trainable_variables
    print("numbers", sum(int(np.prod(v.shape)) for v in V))
    if os.environ.get("FROM"):
        z = np.load(os.environ["FROM"])
        [v.assign(z[f"v{i}"]) for i, v in enumerate(V)]
        # The photos from above have a known scale. What was learned about that belongs to the foods.
        sc = float(net.cam.numpy()[4])
        od = net.od.numpy()
        od[weighed[:NA], -1] += sc
        net.od.assign(od)
        c = net.cam.numpy()
        c[4] = 0
        net.cam.assign(c)
    M1 = [tf.Variable(tf.zeros_like(v)) for v in V]
    M2 = [tf.Variable(tf.zeros_like(v)) for v in V]
    EMA = [tf.Variable(v) for v in V]
    decay = [{"w": 0.05, "o": 0.5}.get(v.name.split(":")[0], 0.0) for v in V]
    vq = tf.constant(VQ, tf.float32)
    kc = vq[:, :1]
    wf = tf.constant(0.3 + 0.35 * np.minimum(VQ[:, 0], 9), tf.float32)
    neg = tf.constant(NEG, tf.float32)
    se = tf.constant(seen)
    wg = tf.constant(weighed.astype(np.float32))
    LQ = tf.math.log(tf.constant(DQ))

    def sure(l, y, w):
        p = tf.sigmoid(l)
        return w * tf.nn.sigmoid_cross_entropy_with_logits(y, l) * sg(tf.where(y > 0.5, (1 - p) ** 0.5, p * 2 + 0.05))

    def off(a, b, add):
        return tf.reduce_mean(tf.abs(a - b) / (b + add))

    def loss_plate(tok, pool, area, g, tv, cam, mask, high):
        q = queries(net)
        r = net(tok, pool, q, True)
        a = area * tf.exp(tf.where(cam == 4, 0.0, tf.gather(net.cam, cam)))[:, None]
        F = tf.sigmoid(r["fd"])
        S = net.share(r)
        gh = tf.reduce_sum(F[:, :, None] * S * r["dens"] * a[:, :, None], 1)
        y = tf.cast(g > 0, tf.float32)
        m = tv[:, :1]
        each = tf.reduce_mean(tf.reduce_sum(tf.abs(gh - g) * wf, 1) / (m[:, 0] + 60))
        nh = gh @ vq
        mh = tf.reduce_sum(gh, 1, keepdims=True)
        tot = off(mh, m, 40) + 1.3 * off(nh[:, :1], tv[:, 1:2], 50)
        mac = off(nh[:, 1:], tv[:, 2:], 8)
        al = tf.reduce_sum(r["mt"] * a[:, :, None] * tf.constant([1.0, 2.0]), 1)
        direct = off(al, tv[:, :2], 50)
        w = tf.minimum(1.0, 1 - y + 1) * (
            y * (0.3 + se) + (1 - y) * tf.reduce_min(tf.where(y[:, :, None] > 0, neg[None], 1.0), 1) * (0.25 + 0.75 * wg) * (0.3 + se)
        )
        pres = tf.reduce_mean(tf.reduce_sum(sure(r["lp"], y, w), 1)) * 0.12
        none = tf.reduce_mean(tf.reduce_sum(tf.nn.softplus(r["fd"]) * (1 - mask), 1)) * 0.01
        fs = sg(F) * mask
        um = tf.reduce_sum(fs * r["u"]) / (tf.reduce_sum(fs) + 1)
        hold = 0.5 * um**2 + 0.05 * tf.reduce_sum(fs * r["u"] ** 2) / (tf.reduce_sum(fs) + 1) + 0.04 * tf.reduce_sum(q["off"] ** 2) / NA
        out_ = tf.reduce_mean(tf.reduce_sum(fs * -tf.math.log(tf.reduce_sum(S * y[:, None], -1) + 1e-4), 1) / (tf.reduce_sum(fs, 1) + 1)) * 0.35
        kn = tf.cast(high >= 0, tf.float32)
        hi = tf.reduce_sum(kn * tf.abs(tf.math.log(r["h"] + 0.5) - tf.math.log(tf.maximum(high, 0.0) + 0.5))) / (tf.reduce_sum(kn) + 1)
        fk = kn * tf.cast((high > 0.7) | (high < 0.3), tf.float32)
        fd = tf.reduce_sum(fk * tf.nn.sigmoid_cross_entropy_with_logits(tf.cast(high > 0.5, tf.float32), r["fd"])) / (tf.reduce_sum(fk) + 1)
        return each * 1.5 + tot + 0.3 * mac + 0.5 * direct + pres + none + 0.7 * hi + 0.6 * fd + hold + out_, (each, tot, pres, hi, out_, hold)

    def loss_box(tok, pool, la, wa, lp, wp, c, wc, n, wn, fo, fw):
        q = net.foods(TB, mean, np.ones(len(TB), np.float32), SB)
        nA = len(TO)
        q = {
            k: (v if k in ("t", "c", "bc", "d", "off", "ld", "stat") else tf.concat([v[:nA], v[nA:] + tf.gather(o, OA)], 0))
            for k, v, o in ((k, q[k], {"a": net.oa[:, : net.D], "ba": net.oa[:, net.D], "bp": tf.zeros([NA])}.get(k)) for k in q)
        }
        r = net(tok, pool, q, True, len(TB))
        at_ = tf.reduce_sum(sure(r["la"], la, wa)) / (tf.reduce_sum(wa * la) + 20) * 0.6
        pr = tf.reduce_mean(tf.reduce_sum(sure(r["lp"], lp, wp), 1)) * 0.1
        h = tf.sigmoid(r["lc"])
        cen = tf.reduce_sum(wc * tf.nn.sigmoid_cross_entropy_with_logits(c, r["lc"]) * sg(tf.abs(c - h) ** 1.5 + 0.01)) / (tf.reduce_sum(wc * c) + 5) * 0.6
        nh = tf.reduce_sum(h * tf.cast(wa > 0, tf.float32), 1)
        cn = tf.reduce_sum(wn * tf.abs(tf.math.log1p(nh) - tf.math.log1p(n))) / (tf.reduce_sum(wn) + 1) * 0.5
        fd = tf.reduce_sum(fw * tf.nn.sigmoid_cross_entropy_with_logits(fo, r["fd"])) / (tf.reduce_sum(fw) + 1) * 0.5
        return at_ + pr + cen + cn + fd, (at_, cen, cn, fd)

    def loss_dish(tok, pool, yes, sets, ws, ramp):
        """yes: foods that a label names. sets: for every label the foods that it can be (label by food), ws how sure."""
        q = queries(net)
        r = net(tok, pool, q, True)
        lp = r["lp"][:, :NA]
        g = r["g"][:, :NA]
        big_ = -1e4
        S = net.share(r)
        best = tf.reduce_max(tf.where(sets > 0, lp[:, None], big_), 2)
        pos = tf.reduce_sum(ws * tf.nn.softplus(-best) * sg((1 - tf.sigmoid(best)) ** 0.5)) / (tf.reduce_sum(ws) + 1)
        t = tf.math.top_k(g, 14).values[:, -1:]
        no = tf.cast(g < t, tf.float32) * (1 - yes)
        ng = tf.reduce_mean(tf.reduce_sum(sure(lp, tf.zeros_like(lp), no), 1)) * 0.12
        # Nothing of what the open model already knows may get lost.
        old = tf.sigmoid(sg(START[0] * g + START[1] * r["zt"][:, :NA] + START[2] * (g - tf.reduce_max(g, 1, keepdims=True)) + START[3]))
        keep = (
            tf.reduce_mean(
                tf.reduce_sum(
                    tf.nn.sigmoid_cross_entropy_with_logits(old, lp)
                    - tf.nn.sigmoid_cross_entropy_with_logits(old, tf.math.log(old + 1e-6) - tf.math.log(1 - old + 1e-6)),
                    1,
                )
            )
            * 0.25
        )
        f = sg(tf.sigmoid(r["fd"]))
        like = sg(tf.math.top_k(g, 4).values[:, -1:])
        C = tf.cast((yes > 0) | (g >= like), tf.float32)
        cov = tf.reduce_mean(tf.reduce_sum(f * -tf.math.log(tf.reduce_sum(S[:, :, :NA] * C[:, None], -1) + 1e-4), 1) / (tf.reduce_sum(f, 1) + 1)) * 0.5
        emp = keep
        um = tf.reduce_mean(tf.reduce_sum(f * r["u"], 1) / (tf.reduce_sum(f, 1) + 1))
        cov += 0.1 * um**2
        return pos + ng + cov + keep, (pos, ng, cov, keep)

    def loss_mix(tok, pool, yes, sets, ws, old, like):
        """Two dishes on one plate. old: how sure the last model was of every food on its own plate. like: by place, the foods that the dish of that place can be."""
        q = queries(net)
        r = net(tok, pool, q, True)
        lp = r["lp"][:, :NA]
        S = net.share(r)
        best = tf.reduce_max(tf.where(sets > 0, lp[:, None], -1e4), 2)
        pos = tf.reduce_sum(ws * tf.nn.softplus(-best) * sg((1 - tf.sigmoid(best)) ** 0.5)) / (tf.reduce_sum(ws) + 1) * 1.5
        keep = (
            tf.reduce_mean(
                tf.reduce_sum(
                    (
                        tf.nn.sigmoid_cross_entropy_with_logits(old, lp)
                        - tf.nn.sigmoid_cross_entropy_with_logits(old, tf.math.log(old + 1e-6) - tf.math.log(1 - old + 1e-6))
                    )
                    * (1 + old),
                    1,
                )
            )
            * 0.3
        )
        f = sg(tf.sigmoid(r["fd"]))
        cov = tf.reduce_mean(tf.reduce_sum(f * -tf.math.log(tf.reduce_sum(S[:, :, :NA] * like, -1) + 1e-4), 1) / (tf.reduce_sum(f, 1) + 1)) * 0.5
        return pos + keep + cov, (pos, keep, cov)

    step = tf.Variable(0.0)

    def move(g, lr):
        g, _ = tf.clip_by_global_norm([tf.convert_to_tensor(x) if x is not None else tf.zeros_like(v) for x, v in zip(g, V)], 1.0)
        step.assign_add(1.0)
        e = tf.minimum(0.998, step / (step + 20))
        for v, x, a, b, d, z in zip(V, g, M1, M2, decay, EMA):
            a.assign(0.9 * a + 0.1 * x)
            b.assign(0.99 * b + 0.01 * x * x)
            v.assign_sub(lr * (a / (1 - 0.9**step) / (tf.sqrt(b / (1 - 0.99**step)) + 1e-7) + d * v))
            z.assign(e * z + (1 - e) * v)

    def go(f):
        @tf.function(reduce_retracing=True, jit_compile=os.environ.get("XLA") == "1")
        def run(lr, *a):
            with tf.GradientTape() as t:
                l, more = f(*a)
            move(t.gradient(l, V), lr)
            return l, more

        return run

    plate, boxes, dishes, mixes = go(loss_plate), go(loss_box), go(loss_dish), go(loss_mix)
    PARENT = {
        "Orange (fruit)": ["Fruit"],
        "Sandwich": ["Hamburger", "Submarine sandwich", "Hot dog"],
        "Hamburger": ["Sandwich"],
        "Submarine sandwich": ["Sandwich"],
        "Zucchini": ["Vegetable", "Cucumber", "Squash (Plant)"],
        "Cucumber": ["Zucchini"],
        "Cake": ["Pastry", "Tart", "Muffin", "Doughnut"],
        "Pastry": ["Cake", "Croissant", "Tart", "Doughnut", "Muffin", "Cookie"],
        "Tart": ["Cake", "Pastry"],
        "Bread": ["Bagel", "Croissant", "Sandwich", "Hamburger", "Hot dog", "Pretzel"],
        "Bagel": ["Bread", "Doughnut"],
        "Squash (Plant)": ["Zucchini", "Pumpkin"],
        "Bowl": ["Plate", "Saucer", "Platter"],
        "Plate": ["Platter", "Saucer", "Bowl"],
        "Platter": ["Plate"],
        "Saucer": ["Plate"],
        "Cantaloupe": ["Watermelon"],
    }
    LOOSE = {
        "Fruit",
        "Vegetable",
        "Seafood",
        "Fish",
        "Chicken",
        "Turkey",
        "Juice",
        "Milk",
        "Tea",
        "Bottle",
        "Cream",
        "Honeycomb",
        "Salad",
        "Candy",
        "Pastry",
        "Cheese",
        "Bread",
    }
    gx = (np.arange(16) + 0.5) / 16
    GX, GY = np.meshgrid(gx, gx)
    GX, GY = GX.ravel(), GY.ravel()

    def oi_batch(p, i):
        B = len(i)
        n = len(FOOD)
        f32 = np.float32
        la = np.zeros((B, 256, n), f32)
        wa = np.full((B, 256, n), 0.3, f32)
        c = np.zeros((B, 256, n), f32)
        wc = np.full((B, 256, n), 0.3, f32)
        N = np.zeros((B, n), f32)
        wn = np.zeros((B, n), f32)
        lp = np.zeros((B, n), f32)
        wp = np.full((B, n), 0.5, f32)
        fo = np.zeros((B, 256), f32)
        fw = np.full((B, 256), 0.25, f32)
        for q in LOOSE:
            wa[:, :, at[q]] = 0.03
            wp[:, at[q]] = 0.1
            wc[:, :, at[q]] = 0.03
        for b, k in enumerate(i):
            group = set()
            for name, x0, y0, x1, y1, gr, ins, part in p.box[p.id[k][0]]:
                m = (GX > x0) & (GX < x1) & (GY > y0) & (GY < y1)
                if name in NOFOOD:
                    fw[b, m & (fo[b] == 0)] = 0
                    continue
                if name not in at:
                    continue
                f = at[name]
                hx, hy = max((x1 - x0) / 2, 0.032), max((y1 - y0) / 2, 0.032)
                dx, dy = np.abs(GX - (x0 + x1) / 2) / hx, np.abs(GY - (y0 + y1) / 2) / hy
                lp[b, f] = 1
                wp[b, f] = 1
                # The corners of a box are often next to the thing itself.
                m = m | ((dx < 1) & (dy < 1))
                core = m & (dx**2 + dy**2 < 0.8)
                edge = m & ~core
                if name not in DISHES:
                    fo[b, core] = 1
                    fw[b, core] = 1
                    fw[b, edge & (fo[b] == 0)] = 0
                wa[b, edge & (la[b, :, f] == 0), f] = 0
                la[b, core, f] = 1
                wa[b, core, f] = 1 / max(core.sum(), 1) ** 0.5 * 3
                for q in PARENT.get(name, []):
                    if q in at:
                        z = m & (la[b, :, at[q]] == 0)
                        wa[b, z, at[q]] = 0
                        wc[b, z, at[q]] = 0
                        wp[b, at[q]] *= float(lp[b, at[q]] > 0)
                if gr:
                    group.add(f)
                    wc[b, m, f] = 0
                else:
                    s = max(min(x1 - x0, y1 - y0) / 5, 0.035)
                    d2 = (GX - (x0 + x1) / 2) ** 2 + (GY - (y0 + y1) / 2) ** 2
                    h = np.exp(-d2 / (2 * s * s))
                    c[b, :, f] = np.maximum(c[b, :, f], np.where(h > 0.1, h, 0))
                    q = np.argmin(d2)
                    c[b, q, f] = 1
                    wc[b, q, f] = 1.5
                    N[b, f] += 1
                    wn[b, f] = 1
            for f in group:
                wn[b, f] = 0
        e = lambda x: np.concatenate([x, x[..., OC]], -1)
        return tuple(map(e, (la, wa, lp, wp, c, wc, N, wn))) + (fo, fw)

    def draw(k, B):
        o = []
        while len(o) < B:
            x = next(order[k], None)
            if x is None:
                order[k] = iter(rng.permutation(P[k].train)) if k not in ("dish", "mix") else iter(rng.choice(P["dish"].train, len(P["dish"].train), p=PD))
            else:
                o.append(x)
        return np.array(o)

    if "dish" in P:
        # Dishes with few pictures come by more often.
        p = P["dish"]
        c = np.bincount([x for k in p.train for l, _ in p.lab[k] for x in l], minlength=NA)
        PD = np.array([max(1 / np.sqrt(max(min(c[x] for x in l), 8)) * s for l, s in p.lab[k]) for k in p.train])
        PD /= PD.sum()
    from concurrent.futures import ThreadPoolExecutor

    def mix_batch(i):
        """A straight edge somewhere over the plate: on one side the first dish, on the other the second."""
        p = P["dish"]
        B = len(i) // 2
        r = np.random.default_rng(int(i.sum()) + n)
        tok, pool = p.take(i)
        tA, tB = tok[:B], tok[B:]
        way = r.uniform(0, 2 * np.pi, B)
        d = r.uniform(-0.2, 0.2, B)
        wave = r.uniform(0, 0.05, B)
        ph = r.uniform(0, 6.28, B)
        x, y = GX[None] - 0.5, GY[None] - 0.5
        c, s_ = np.cos(way)[:, None], np.sin(way)[:, None]
        R = x * c + y * s_ + wave[:, None] * np.sin(14 * (y * c - x * s_) + ph[:, None]) > d[:, None]
        nrm = lambda v: v / np.linalg.norm(v, axis=1, keepdims=True)
        a = np.clip(R.mean(1) + r.uniform(-0.4, 0.4, B), 0.1, 0.9)[:, None]
        q = nrm(a * nrm(pool[:B]) + (1 - a) * nrm(pool[B:])) * np.linalg.norm(pool[:B], axis=1, keepdims=True)
        yes = np.zeros((B, NA), np.float32)
        st = np.zeros((B, 8, NA), np.float32)
        ws = np.zeros((B, 8), np.float32)
        side = [np.zeros((B, NA), bool) for _ in "AB"]
        for b in range(B):
            for h in (0, 1):
                j = i[b + h * B]
                part = R[b].mean() if h == 0 else 1 - R[b].mean()
                for m, (l, c_) in enumerate(sorted(p.lab[j], key=lambda z: (-z[1], len(z[0])))[:4]):
                    yes[b, l] = 1
                    st[b, h * 4 + m, l] = 1
                    ws[b, h * 4 + m] = c_ * min(1, part / 0.3)
                    side[h][b, l] = 1
                side[h][b, np.argsort(-TEACH[j])[:3]] = True
                side[h][b] |= TEACH[j] > 0.3
        old = np.maximum(TEACH[i[:B]], TEACH[i[B:]]).astype(np.float32)
        like = np.where(R[:, :, None], side[0][:, None], side[1][:, None]).astype(np.float32)
        return np.where(R[:, :, None], tA, tB).astype(np.float32), q.astype(np.float32), yes, st, ws, old, like

    def make(k, i):
        if k == "mix":
            return k, mix_batch(i)
        p = P[k]
        tok, pool = p.take(i)
        if k == "oi":
            return k, (tok, pool) + oi_batch(p, i)
        if k == "dish":
            yes = np.zeros((len(i), NA), np.float32)
            st = np.zeros((len(i), 6, NA), np.float32)
            ws = np.zeros((len(i), 6), np.float32)
            for b, j in enumerate(i):
                for m, (l, c) in enumerate(sorted(p.lab[j], key=lambda x: (-x[1], len(x[0])))[:6]):
                    yes[b, l] = 1
                    st[b, m, l] = 1
                    ws[b, m] = c
            return k, (tok, pool, yes, st, ws, np.float32(min(1, max(0, (n - 300) / 400)) if not os.environ.get("FROM") else 1))
        cam = np.full(len(i), 4) if k == "over" else p.cam[i]
        a = p.A[i].astype(np.float32)
        a = a if k == "over" else a / a.mean()
        d = [p.dish[j] for j in i]
        return k, (
            tok,
            pool,
            a,
            np.stack([G[x] for x in d]).astype(np.float32),
            np.stack([TV[x] for x in d]).astype(np.float32),
            cam.astype(np.int32),
            p.M[i],
            np.nan_to_num(p.H[i], nan=-1).astype(np.float32),
        )

    if "mix" in PARTS:
        f = os.environ["TEACH"]
        keepf = f + ".dish.npy"
        if not os.path.exists(keepf):
            tn = restore(f)
            tq = queries(tn)
            say_ = tf.function(lambda a, b: tn(a, b, tq)["lp"][:, :NA], reduce_retracing=True)
            p = P["dish"]
            np.save(
                keepf,
                np.concatenate([say_(*map(tf.constant, p.take(np.arange(a, min(a + 128, len(p.id)))))).numpy() for a in range(0, len(p.id), 128)]).astype(
                    np.float32
                ),
            )
        TEACH = 1 / (1 + np.exp(-np.load(keepf)))
        print("teacher ready", TEACH.shape, TEACH.sum(1).mean(), flush=True)
    start = time.time()
    n = 0
    hist = {k: [] for k in PARTS}
    share = {"over": 0.27, "side": 0.12, "oi": 0.2, "dish": 0.16, "mix": 0.25}
    pr = np.array([share[k] for k in PARTS])
    pr /= pr.sum()
    order = {k: iter(()) for k in PARTS}
    ex = ThreadPoolExecutor(2)
    wait = []
    TOP = float(os.environ.get("LR", "1e-3"))
    every = int(os.environ.get("EVERY", "200"))
    while True:
        t = (time.time() - start) / 60 / minutes
        if t >= 1:
            break
        while len(wait) < 4:
            k = PARTS[rng.choice(len(PARTS), p=pr)]
            wait.append(ex.submit(make, k, draw(k, 24 if k == "oi" else 56 if k == "mix" else 32)))
        k, a = wait.pop(0).result()
        lr = TOP * min(1, (n + 1) / 150) * (0.5 * (1 + np.cos(np.pi * t)) * 0.98 + 0.02)
        l, more = {"oi": boxes, "dish": dishes, "mix": mixes}.get(k, plate)(tf.constant(lr, tf.float32), *map(tf.constant, a))
        hist[k].append([float(l)] + [float(m) for m in more])
        n += 1
        if n == 30:
            start += (time.time() - start) * 0.7
        if n % every == 0:
            print(
                n, round(t, 2), round((time.time() - start) / n, 2), {q: np.round(np.mean(h[-100:], 0), 3).tolist() for q, h in hist.items() if h}, flush=True
            )
    np.savez(out, **{f"v{i}": z.numpy() for i, z in enumerate(EMA)})
    print("ready", n, flush=True)
