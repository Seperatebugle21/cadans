"""The square around the plate, for every test photo, and the truth that belongs to it."""

import json, cv2, numpy as np

A = np.load("w/app.npz", allow_pickle=True)
names = [str(x) for x in A["names"]]
k = json.load(open("test/order.json"))
pl = [x for x in json.load(open("test/plate.json")) if x["flat"] > 0.5]
out = []
X = []
for l in open("test/truth.txt", encoding="utf-8"):
    v = l.rstrip("\n").split("|")
    i, c, cm = v[:3]
    f = v[-1]
    T = []
    for x in f.split(";"):
        n, g = x.rsplit("=", 1)
        g, _, m = g.partition("x")
        alt = n.split("/")
        for a in alt:
            assert a in names, (i, a)
        T.append(dict(names=alt, g=float(g), n=int(m) if m else 0))
    if i[0] == "m":
        im = cv2.imread(f"test/pic/{k[int(i[1:])]}.jpg")
        h, w = im.shape[:2]
        S = max(h, w)
        cx, cy, r = [float(v) * S for v in c.split()]
        side = 2 * r / 0.88
        s = 512 / side
        q = cv2.warpAffine(
            im,
            np.array([[s, 0, 256 - cx * s], [0, s, 256 - cy * s]], np.float32),
            (512, 512),
            flags=cv2.INTER_AREA if s < 1 else cv2.INTER_LINEAR,
            borderMode=cv2.BORDER_CONSTANT,
            borderValue=(128, 128, 128),
        )
    else:
        q = cv2.imread(f"test/plate/{pl[int(i[1:])]['id']}.jpg")
    out.append(dict(id=i, cm=float(cm), food=T, flat=float(v[3])))
    X.append(cv2.resize(q, (256, 256), interpolation=cv2.INTER_AREA))
json.dump(out, open("test/truth.json", "w"))
np.save("test/crops.npy", np.stack(X))
print(len(out), sum(len(o["food"]) for o in out), sum(1 for o in out for f in o["food"] if f["n"]))
