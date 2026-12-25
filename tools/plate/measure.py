"""The internet photos and the weighed plates, read by the third way. python measure.py <head> [A|B|all|C] [show] [plates]"""

import sys, json

ar = sys.argv[1:]
import numpy as np
from say import say, T3
from foods import *
import reader as R3


def load(c=""):
    T = json.load(open(f"test/truth{c}.json"))
    X = np.load(f"test/crops{c}.npy").astype(int)
    Z = np.load(f"test/feat{c}.npz")
    return T, Z, 1 - (np.abs(X - 128).max(-1) < 3).reshape(-1, 16, 16, 16, 16).mean((2, 4)).reshape(-1, 256)


def run(T, o, inside, js, k=R3.K3, show=False, fixed=False):
    hit = alt = n = said = good = 0
    G = []
    Kc = []
    Cn = []
    for j in js:
        t = T[j]
        fx = [max((IX[a] for a in f["names"]), key=lambda a: o["lp"][j, a]) for f in t["food"]] if fixed else None
        r = R3.read(o, j, t["cm"], t["flat"], k, inside[j], fx)
        used = set()
        line = []
        tk = 0
        for f in t["food"]:
            ids = [IX[a] for a in f["names"]]
            n += 1
            m = next((x for x in r if x["i"] in ids and x["i"] not in used), None)
            tk += f["g"] * VAL[m["i"] if m else ids[0], 0]
            if m:
                hit += 1
                alt += 1
                used.add(m["i"])
                G.append((m["g"], f["g"]))
                line.append(f"{m['name']} {f['g']:.0f}:{m['g']:.0f}" + (f" x{f['n']}:{m['p']}" if f["n"] else ""))
                Cn += [(m["p"], f["n"])] if f["n"] else []
            else:
                m = next((x for x in r if x["i"] not in used and any(NAMES[a] in x["oth"] for a in ids)), None)
                if m:
                    alt += 1
                    used.add(m["i"])
                    line.append(f"({f['names'][0]} as {m['name']} {f['g']:.0f}:{m['g']:.0f})")
                else:
                    line.append(f"-- {f['names'][0]} {f['g']:.0f}")
        x = [y for y in r if y["i"] not in used]
        said += len(r)
        good += len(used)
        Kc.append((R3.kcal(r), tk))
        if show:
            print(t["id"], f"kcal {tk:.0f}:{R3.kcal(r):.0f}", "; ".join(line), "| EXTRA", ", ".join(f"{y['name']} {y['g']:.0f} ({y['ch']:.2f})" for y in x))
    Kc = np.array(Kc)
    G = np.array(G)
    Cn = np.array(Cn)
    q = np.log(np.maximum(Kc[:, 0], 20) / Kc[:, 1])
    return dict(
        found=hit / n,
        choice=alt / n,
        right=good / max(said, 1),
        per=said / len(js),
        kcal=np.abs(Kc[:, 0] - Kc[:, 1]).sum() / Kc[:, 1].sum(),
        kmed=np.median(np.abs(Kc[:, 0] / Kc[:, 1] - 1)),
        kratio=np.median(Kc[:, 0] / Kc[:, 1]),
        third=(np.abs(q) < 0.4).mean(),
        spread=np.std(q),
        gmed=np.median(np.abs(G[:, 0] / G[:, 1] - 1)),
        gratio=np.median(G[:, 0] / G[:, 1]),
        cnt=(Cn[:, 0] == Cn[:, 1]).mean(),
        near=(np.abs(Cn[:, 0] - Cn[:, 1]) <= np.maximum(1, Cn[:, 1] * 0.25)).mean(),
    )


def line(d):
    return " ".join(f"{k} {v:.2f}" for k, v in d.items())


def plates(f, k=R3.K3, p=None, o=None, **c):
    p = p or T3.Part("over")
    h = p.hold
    if o is None:
        o = say(f, *p.take(h), **c)
    R = []
    L = []
    for j in range(len(h)):
        r = R3.read(o, j, 0, 0, k, area=p.A[h[j]])
        g = T3.G[p.dish[h[j]]][:N]
        tv = T3.TV[p.dish[h[j]]]
        R.append((sum(x["g"] for x in r), R3.kcal(r), tv[0], tv[1]))
        y = set(np.nonzero(g > 5)[0])
        L.append((len(r), len(y), sum(x["i"] in y for x in r), sum(any(a == x["i"] or ALIKE[a, x["i"]] for x in r) for a in y)))
    R = np.array(R)
    L = np.array(L)
    return f"{len(h)} weighed plates: mass off {np.abs(R[:, 0] - R[:, 2]).sum() / R[:, 2].sum() * 100:.1f} % (bias {(R[:, 0].sum() / R[:, 2].sum() - 1) * 100:.0f}), kcal off {np.abs(R[:, 1] - R[:, 3]).sum() / R[:, 3].sum() * 100:.1f} % (bias {(R[:, 1].sum() / R[:, 3].sum() - 1) * 100:.0f}, median {np.median(np.abs(R[:, 1] - R[:, 3]) / np.maximum(R[:, 3], 20)) * 100:.0f}), right {L[:, 2].sum() / L[:, 0].sum():.2f}, found or alike {L[:, 3].sum() / L[:, 1].sum():.2f}, says {L[:, 0].mean():.1f} of {L[:, 1].mean():.1f}"


def part(T, a):
    return [j for j in range(len(T)) if a in ("all", "C", "D") or (j % 2 == 0) == (a == "A")]


if __name__ == "__main__":
    a = next((a for a in ar[1:] if a in ("A", "B", "all", "C", "D")), "A")
    T, Z, ins = load(a.lower() if a in "CD" else "")
    c = dict(cw=float(ar[-2]), cn=float(ar[-1])) if ar[-1].replace(".", "").isdigit() else {}
    o = say(ar[0], Z["t"], Z["p"], **c)
    js = part(T, a)
    print(a, line(run(T, o, ins, js, show="show" in ar)))
    print("told what is there:", line(run(T, o, ins, js, fixed=True)))
    if "plates" in ar:
        print(plates(ar[0], **c))
