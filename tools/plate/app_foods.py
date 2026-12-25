"""The foods of the app as text, and how the foods of the learning pictures belong to them. python app_foods.py -> w/app.npz"""

import os

CADANS = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
import os

os.environ["TF_CPP_MIN_LOG_LEVEL"] = "3"
import numpy as np, json, csv, sqlite3, open_model as vit, weighed as labels

rows = [l.rstrip("\n").split("\t") for l in open(CADANS + "/data/plate.tsv") if l.strip() and not l.startswith("#")]
t = vit.Text()
tp = ["a photo of {}, a type of food.", "{}", "a plate with {}"]
W = [(n, w) for n, r in enumerate(rows) for w in r[4].split(";")]
e = np.concatenate([sum(t([p.format(w) for _, w in W[i : i + 64]]) for p in tp) for i in range(0, len(W), 64)])
e /= np.linalg.norm(e, axis=1, keepdims=True)
T = np.stack([np.average(e[[k for k, (m, _) in enumerate(W) if m == n]], 0, [1.5] + [1] * (len(r[4].split(";")) - 1)) for n, r in enumerate(rows)])
T /= np.linalg.norm(T, axis=1, keepdims=True)
names, val, dish, test = labels.load()
low = [n.lower() for n in names]
M = np.full(len(names), -1)
O = {}
for n, r in enumerate(rows):
    for x in r[5].split(",") if len(r) > 5 and r[5] else []:
        # Some names have a comma in them, none of ours do.
        k, v = x.split(":", 1)
        if k == "n":
            if v in low:
                M[low.index(v)] = n
            else:
                print("no such ingredient", v)
        else:
            O.setdefault(v, []).append(n)
np.savez(
    "w/app.npz",
    T=T.astype(np.float32),
    M=M,
    dens=np.array([float(r[3]) for r in rows], np.float32),
    portion=np.array([float(r[1]) for r in rows], np.float32),
    piece=np.array([float(r[2]) for r in rows], np.float32),
    names=np.array([r[0] for r in rows]),
    box=json.dumps(O),
)
c = np.zeros(len(names))
for i, d in dish.items():
    c += d[1] > 0
print("ingredients without a food of the app:", [(names[k], int(c[k])) for k in np.argsort(-c) if M[k] < 0 and c[k] > 15])
print("ready", T.shape, (M >= 0).sum())
