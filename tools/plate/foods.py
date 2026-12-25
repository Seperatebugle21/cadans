"""The foods of the app, and which places of the picture lie on the plate."""

import os

CADANS = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
import numpy as np
from math import exp, log

A = np.load("w/app.npz", allow_pickle=True)
NAMES = [str(x) for x in A["names"]]
IX = {n: i for i, n in enumerate(NAMES)}
PORTION, PIECE, DENS = [A[k].astype(float) for k in ("portion", "piece", "dens")]
N = len(NAMES)
rows = [l.rstrip("\n").split("\t") for l in open(CADANS + "/data/plate.tsv", encoding="utf-8") if l.strip() and not l.startswith("#")]
head = ["name", "portion", "piece", "dens", "look", "like", "kin", "mix"]
assert [r[0] for r in rows] == NAMES
KIN = [set(filter(None, (r + [""] * 8)[head.index("kin")].split(","))) for r in rows]
MIX = [(r + [""] * 8)[head.index("mix")] == "1" for r in rows]
ALIKE = np.array([[bool(KIN[a] & KIN[b]) for b in range(N)] for a in range(N)])
VAL = np.load("w/appval.npy")
K = dict(MAYBE=0.4, SURE=0.65, SAME=0.5, MOST=8)
s = lambda x: 1 / (1 + np.exp(-np.asarray(x, float)))
yy, xx = np.mgrid[0:16, 0:16]
px = (xx.ravel() + 0.5) / 16 - 0.5
py = (yy.ravel() + 0.5) / 16 - 0.5


def covers(flat):
    return np.hypot(py / flat, px) <= 0.44 * 1.06
