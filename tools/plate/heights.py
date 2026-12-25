"""How high the food lies at every one of the 16 by 16 places of every crop from above, out of the depth camera. -> w/over.h.npy (cm, nan = not known)"""

import numpy as np, cv2, json, sys
from concurrent.futures import ProcessPoolExecutor

z = np.load("w/over.npz")
H = z["H"]
ids = json.load(open("w/over.json"))
V, U = np.mgrid[0:480, 0:640]


def read(i):
    d = cv2.imread(f"n5k/depth/{i}.png", cv2.IMREAD_UNCHANGED)
    if d is None or d.shape != (480, 640):
        return None
    d = d.astype(np.float32) / 100
    d[(d < 20) | (d > 50)] = np.nan
    return d


def ground(l):
    """The empty table under the camera: at every place the farthest that was measured there on the plates of the same days."""
    s = [x for x in map(read, l) if x is not None]
    s = np.stack([x[::4, ::4] for x in s])
    m = np.nanpercentile(s, 96, axis=0)
    m = cv2.inpaint(np.nan_to_num(m), (np.isnan(m)).astype(np.uint8), 3, cv2.INPAINT_NS) if np.isnan(m).any() else m
    return cv2.resize(cv2.medianBlur(m.astype(np.float32), 5), (640, 480))


def base(i):
    d = read(i)
    return None if d is None else (G[AT[i]] - d).astype(np.float32)


def work(a):
    i, js = a
    h = base(i)
    o = []
    if h is None:
        return [(j, None) for j in js], None
    good = np.isfinite(h).astype(np.float32)
    f = np.nan_to_num(h)
    for j in js:
        S = np.diag([0.25, 0.25, 1.0])
        M = H[j] @ np.array([[1 / 0.25 * 0.25, 0, 0], [0, 1, 0], [0, 0, 1.0]])
        k = 256
        x = cv2.warpPerspective(f, M, (k, k), flags=cv2.INTER_NEAREST | cv2.WARP_INVERSE_MAP)
        g = cv2.warpPerspective(good, M, (k, k), flags=cv2.INTER_NEAREST | cv2.WARP_INVERSE_MAP)
        x = x.reshape(16, 16, 16, 16).sum((1, 3))
        g = g.reshape(16, 16, 16, 16).sum((1, 3))
        o.append((j, np.where(g > 100, x / np.maximum(g, 1), np.nan).reshape(-1).astype(np.float16)))
    return o, (i, h[::8, ::8])


if __name__ == "__main__":
    by = {}
    for j, (i, k) in enumerate(ids):
        by.setdefault(i, []).append(j)
    items = list(by.items())
    R = np.full((len(ids), 256), np.nan, np.float16)
    n = 0
    show = []
    if len(sys.argv) > 1:
        items = items[: int(sys.argv[1])]
    A = sorted(by, key=lambda i: int(i.split("_")[1]))
    C = [A[k : k + 120] for k in range(0, len(A), 120)]
    with ProcessPoolExecutor(3) as ex:
        G = list(ex.map(ground, [c[::2] for c in C]))
    AT = {i: k for k, c in enumerate(C) for i in c}
    with ProcessPoolExecutor(3) as ex:
        for o, m in ex.map(work, items, chunksize=16):
            for j, x in o:
                if x is not None:
                    R[j] = x
            n += m is not None
            if m and len(show) < 24:
                show.append(m)
    np.save("w/over.h.npy", R)
    print("ready", n, "of", len(items), np.nanpercentile(R[: sum(len(b) for _, b in items)] if len(items) < len(by) else R, [1, 10, 50, 90, 99]))
    if show:
        np.save("w/hshow.npy", np.stack([m[1] for m in show]))
        json.dump([m[0] for m in show], open("w/hshow.json", "w"))
