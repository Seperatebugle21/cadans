"""How likely a food is on the plate, out of four numbers. Fitted on half A of my own photos."""

import sys, json

f0 = sys.argv[1]
import numpy as np
from full import say
from foods import *

Z = np.load("test/feat.npz")
T = json.load(open("test/truth.json"))
o = say(f0, Z["t"], Z["p"])
np.savez("test/say.npz", **{k: v.astype(np.float32) for k, v in o.items()})


def feats(o, j=None):
    zt = np.sort(o["zt"], 1)[:, -12:].mean(1)
    zg = o["zg"]
    top = np.sort(zg, 1)[:, -1:]
    return np.stack([zg, zt, np.clip(o["lp"], -12, 6), zg - top], -1)


if __name__ == "__main__":
    X = feats(o)
    Y = np.zeros(X.shape[:2])
    W = np.ones(X.shape[:2])
    for j, t in enumerate(T):
        for f in t["food"]:
            ids = [IX[a] for a in f["names"]]
            b = max(ids, key=lambda a: X[j, a, 0] + X[j, a, 1])
            Y[j, b] = 1
            for a in range(N):
                if a != b and (a in ids or ALIKE[a, b]):
                    W[j, a] = 0

    def logit(X, Y, W, l=1.0, cols=None):
        x = X.reshape(-1, X.shape[-1])[:, cols]
        mu, sd = x.mean(0), x.std(0)
        x = np.c_[(x - mu) / sd, np.ones(len(x))]
        y = Y.ravel()
        w = W.ravel()
        b = np.zeros(x.shape[1])
        for _ in range(40):
            p = 1 / (1 + np.exp(-x @ b))
            H = (x * (w * p * (1 - p))[:, None]).T @ x + l * np.eye(len(b))
            b = b + np.linalg.solve(H, x.T @ (w * (y - p)) - l * b)
        return np.r_[b[:-1] / sd, b[-1] - (b[:-1] * mu / sd).sum()]

    def judge(b, cols, js):
        l = X[js][:, :, cols] @ b[:-1] + b[-1]
        y, w = Y[js], W[js] > 0
        p = 1 / (1 + np.exp(-l))
        o_ = np.argsort(-l[w])
        yy = y[w][o_]
        pr = np.cumsum(yy) / np.arange(1, len(yy) + 1)
        return round((pr * yy).sum() / yy.sum(), 3), round(-(np.log(np.where(y[w] > 0, p[w], 1 - p[w]) + 1e-9)).sum() / len(js), 2)

    a = np.arange(0, len(T), 2)
    c = np.arange(1, len(T), 2)
    for n, cols in (
        ("open", [0]),
        ("places", [1]),
        ("trained", [2]),
        ("open+places", [0, 1]),
        ("open+margin", [0, 3]),
        ("open+places+trained", [0, 1, 2]),
        ("start", [0, 1, 3]),
        ("all", [0, 1, 2, 3]),
    ):
        b = logit(X[a], Y[a], W[a], cols=cols)
        np.save("w/start.npy", b) if n == "start" else None
        print(n.ljust(22), "fitted on A, seen on B:", judge(b, cols, c), "on A", judge(b, cols, a), b.round(2))
