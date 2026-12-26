"""Third way of reading. Every place has a weight of its own; what is on the plate divides it. This is what the app does."""

import numpy as np
from math import exp, log
from foods import NAMES, IX, PORTION, PIECE, DENS, N, MIX, ALIKE, VAL, covers, s

K3 = dict(
    MAYBE=0.35, SURE=0.6, SAME=0.5, MOST=7, EMPTY=0.3, CAL=(1.2, 0.45), RICH=0.5, ANGLE=0.78, PIECES=0.33, LAST=0.15, MANY=1.9, BYSIZE=0.5, CLEAR=0.6, OVER=0.95
)


def read(o, j, cm, flat, k=K3, inside=None, fixed=None, area=None):
    """o: what the model says, j: which photo. inside: the part of each place that is on the photo."""
    F = o["fd"][j] * (1 if inside is None else inside)
    ch = s(o["lp"][j] * k["CAL"][0] + k["CAL"][1])
    if area is None:
        C = covers(flat)
        a = np.full(C.sum(), (cm / 0.88 / 16) ** 2 / flat ** k["ANGLE"])
    else:
        C = area > 0
        a = area[C]
    F = F[C]
    H = o["here"][j][C]
    D = o["dens"][j][C]
    M = o["mass"][j][C]
    R = o["rich"][j][C]
    mid = s(o["lc"][j][C])
    heat = np.where(F[:, None] > k["EMPTY"], s(H), 0)
    cov = heat.sum(0) + 1e-6
    wi = lambda x, y: np.minimum(heat[:, x], heat[:, y]).sum() / cov[x]
    if fixed is not None:
        kept = list(fixed)
    else:
        kept = []
        for x in sorted([n for n in range(N) if ch[n] > k["MAYBE"]], key=lambda n: -ch[n]):
            if len(kept) == k["MOST"]:
                break
            if not any(
                (ALIKE[x, b] or MIX[x] or MIX[b])
                and max(wi(x, b), wi(b, x) if ALIKE[x, b] else 0) > (k["SAME"] if ALIKE[x, b] or ch[x] < k["CLEAR"] else k["OVER"])
                for b in kept
            ):
                kept.append(x)
        # Better one doubtful food than nothing.
        if not kept and ch.max() > k["LAST"]:
            kept = [int(ch.argmax())]
    if not kept:
        return []
    L = H[:, kept]
    W = np.exp(L - L.max(1, keepdims=True))
    W /= W.sum(1, keepdims=True)
    X = W * D[:, kept]
    G = (a * F * M)[:, None] * X / np.maximum(X.sum(1, keepdims=True), 1e-6)
    g = G.sum(0)
    K0 = (g * VAL[kept, 0]).sum()
    K1 = (a * F * R).sum()
    g = g * (K1 / max(K0, 1e-6)) ** k["RICH"]
    out = []
    for z, x in enumerate(kept):
        w = g[z]
        p = 0
        if w < max(min(6, PORTION[x] / 15), 1.5):
            continue
        if PIECE[x] > 0:
            m = (mid[:, x] * (W[:, z] > 0.3)).sum() / k["MANY"]
            bw = w / PIECE[x]
            c = bw if m < 0.25 else exp((1 - k["BYSIZE"]) * log(m) + k["BYSIZE"] * log(max(bw, 0.25)))
            p = 0 if c > 24 else max(1, round(c))
            if p:
                w = exp((1 - k["PIECES"]) * log(max(w, 1)) + k["PIECES"] * log(p * PIECE[x]))
        oth = sorted([n for n in range(N) if n not in kept and ALIKE[x, n]], key=lambda n: -ch[n])[:4]
        out.append(dict(i=x, name=NAMES[x], g=w, p=p, ch=ch[x], sure=ch[x] > k["SURE"], oth=[NAMES[n] for n in oth], mid=mid[:, x].sum()))
    return out


def kcal(r):
    return sum(x["g"] * VAL[x["i"], 0] for x in r)
