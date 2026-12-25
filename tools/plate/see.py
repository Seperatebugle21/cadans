"""Crops of plates with a known (or per camera constant) scale, and what the open model sees in them. python see.py over|side|oi <out>"""

import sys, os, time, json, numpy as np, cv2

os.environ["TF_CPP_MIN_LOG_LEVEL"] = "3"
import openvino as ov
from concurrent.futures import ThreadPoolExecutor

cv2.setNumThreads(1)
kind, out = sys.argv[1:3]
z = np.load("w/pca.npz")
PM, PV = z["m"], z["v"]
CM = 0.0772


def jitter(x, r):
    x = x.astype(np.float32) / 255
    x = x ** r.uniform(0.75, 1.35) * r.uniform(0.75, 1.2)
    x *= 1 + r.uniform(-0.14, 0.14, 3)
    g = x.mean(2, keepdims=True)
    x = g + (x - g) * r.uniform(0.7, 1.3)
    if r.random() < 0.25:
        x = cv2.GaussianBlur(x, (0, 0), r.uniform(0.4, 1.2))
    if r.random() < 0.3:
        x = x + r.normal(0, r.uniform(0.005, 0.03), x.shape)
    return np.clip(x, 0, 1)


def warp(im, H, r):
    S = np.diag([0.5, 0.5, 1.0])
    y = cv2.warpPerspective(im, H @ S, (512, 512), flags=cv2.INTER_LINEAR | cv2.WARP_INVERSE_MAP, borderMode=cv2.BORDER_REFLECT_101)
    return cv2.resize(y, (256, 256), interpolation=cv2.INTER_AREA)


def tilted(center, width, rot, tilt, way, focal=1.35):
    """From a place on the 256 picture to a place on the table (pixels of the overhead picture), for a camera that leans."""
    f = focal * 256
    d = focal * width  # distance so that `width` fills the picture
    a = np.array([np.cos(way), np.sin(way), 0])
    K = np.array([[0, -a[2], a[1]], [a[2], 0, -a[0]], [-a[1], a[0], 0]])
    R = np.eye(3) + np.sin(tilt) * K + (1 - np.cos(tilt)) * K @ K
    z = np.array([[np.cos(rot), -np.sin(rot), 0], [np.sin(rot), np.cos(rot), 0], [0, 0, 1]])
    R = R @ z
    # table point (X,Y,0) -> camera R@(X,Y,0)+(0,0,d)
    P = np.array([[f, 0, 128], [0, f, 128], [0, 0, 1.0]]) @ np.stack([R[:, 0], R[:, 1], np.array([0, 0, d])], 1)
    H = np.linalg.inv(P)
    T = np.array([[1, 0, center[0]], [0, 1, center[1]], [0, 0, 1.0]])
    return T @ H


def area(H):
    """Square pixels of the table under every one of the 16 by 16 places."""
    c = np.arange(16) * 16 + 8.0
    u, v = np.meshgrid(c, c)
    w = H[2, 0] * u + H[2, 1] * v + H[2, 2]
    return (abs(np.linalg.det(H)) / np.abs(w) ** 3 * 256).astype(np.float32)


items = []
if kind == "over":
    ids = sorted(f[:-4] for f in os.listdir("n5k/over"))
    for k in range(6):
        for n, i in enumerate(ids):
            items.append((i, k, n * 10 + k))
elif kind == "side":
    for n, f in enumerate(sorted(os.listdir("n5k/side"))):
        items.append((f[:-4], 0, n))
elif kind == "dish":
    for n, i in enumerate(sorted(json.load(open("dish/labels.json")))):
        items.append((i, 0, n))
else:
    items = [(l, 0, n) for n, l in enumerate(json.load(open("oi/pick.json")))]
r = np.random.default_rng(5)
r.shuffle(items) if kind != "oi" else None


def one(it):
    i, k, seed = it
    r = np.random.default_rng(seed)
    if kind == "over":
        im = cv2.imread(f"n5k/over/{i}.png")[:, :, ::-1]
        if k == 0:
            H = np.array([[480 / 256, 0, 80], [0, 480 / 256, 0], [0, 0, 1.0]])
            x = warp(im, H, r).astype(np.float32) / 255  # exactly the middle, nothing changed
        else:
            w = r.uniform(24, 46) / CM
            H = tilted((320 + r.uniform(-25, 25), 240 + r.uniform(-25, 25)), w, r.uniform(0, 6.28), r.uniform(0, 0.9), r.uniform(0, 6.28))
            x = jitter(warp(im, H, r), r)
        return x, area(H) * CM**2, H
    if kind == "side":
        im = cv2.imread(f"n5k/side/{i}.jpg")[:, :, ::-1]
        w = r.uniform(640, 854)
        h = r.uniform(430, 480)
        cx = r.uniform(w / 2, 854 - w / 2)
        cy = r.uniform(h / 2, 480 - h / 2)
        q = r.integers(4) * np.pi / 2 + r.uniform(-0.2, 0.2)
        fl = r.choice([-1, 1])
        A = np.array([[w / 256, 0, 0], [0, h / 256, 0], [0, 0, 1.0]])
        R = np.array([[np.cos(q) * fl, -np.sin(q), 0], [np.sin(q) * fl, np.cos(q), 0], [0, 0, 1.0]])
        H = np.array([[1, 0, cx], [0, 1, cy], [0, 0, 1.0]]) @ A @ R @ np.array([[1, 0, -128], [0, 1, -128], [0, 0, 1.0]])
        return jitter(warp(im, H, r), r), area(H), H
    if kind == "dish":
        im = cv2.imread(f"dish/pic/{i}.jpg")[:, :, ::-1]
        h, w = im.shape[:2]
        s = min(h, w) * r.uniform(0.82, 1.0)
        cx = r.uniform(s / 2, w - s / 2) if r.random() < 0.3 else w / 2
        cy = r.uniform(s / 2, h - s / 2) if r.random() < 0.3 else h / 2
        q = r.uniform(-0.25, 0.25)
        fl = r.choice([-1, 1])
        R = np.array([[np.cos(q) * fl, -np.sin(q), 0], [np.sin(q) * fl, np.cos(q), 0], [0, 0, 1.0]])
        H = (
            np.array([[s / 256, 0, min(max(cx, s / 2), w - s / 2)], [0, s / 256, min(max(cy, s / 2), h - s / 2)], [0, 0, 1.0]])
            @ R
            @ np.array([[1, 0, -128], [0, 1, -128], [0, 0, 1.0]])
        )
        return jitter(warp(im, H, r), r), area(H), H
    im = cv2.imread("oi/pic/" + i["id"] + ".jpg")[:, :, ::-1]
    h, w = im.shape[:2]
    a = i["crop"]
    H = np.array([[(a[2] - a[0]) * w / 256, 0, a[0] * w], [0, (a[3] - a[1]) * h / 256, a[1] * h], [0, 0, 1.0]])
    if (a[2] - a[0]) * w > 1024:
        s = 1024 / ((a[2] - a[0]) * w)
        im = cv2.resize(im, None, fx=s, fy=s, interpolation=cv2.INTER_AREA)
        H = np.diag([s, s, 1.0]) @ H
    x = warp(im, H, r)
    return (jitter(x, r) if r.random() < 0.5 else x.astype(np.float32) / 255), area(H), H


def safe(it):
    try:
        return one(it)
    except Exception as e:
        print(it if kind != "oi" else it[0]["id"], repr(e), flush=True)
        return np.zeros((256, 256, 3), np.float32), np.zeros((16, 16), np.float32), np.eye(3)


if __name__ == "__main__":
    if len(sys.argv) > 3:  # look at some
        s = [safe(items[j])[0] for j in range(24)]
        g = np.concatenate([np.concatenate(s[a : a + 8], 1) for a in (0, 8, 16)])
        cv2.imwrite(sys.argv[3], (g[:, :, ::-1] * 255).astype(np.uint8))
        sys.exit()
    c = ov.Core().compile_model("w/vit.xml", "CPU", {"INFERENCE_PRECISION_HINT": "bf16", "PERFORMANCE_HINT": "THROUGHPUT"})
    N = len(items)
    t = time.time()
    B = 16
    K = np.lib.format.open_memmap(out + ".tok.npy", "w+", np.int8, (N, 256, 384))
    P = np.zeros((N, 768), np.float16)
    A = np.zeros((N, 256), np.float32)
    Hs = np.zeros((N, 3, 3))
    json.dump([(i if kind != "oi" else i["id"], k) for i, k, _ in items], open(out + ".json", "w"))
    with ThreadPoolExecutor(2) as pool:
        for i in range(0, N, B):
            q = list(pool.map(safe, items[i : i + B]))
            x = np.stack([a[0] for a in q]) * 2 - 1
            r = c(x.astype(np.float32))
            n = len(q)
            K[i : i + n] = np.clip(np.rint((r["tokens"].reshape(-1, 768) - PM) @ PV * 24), -127, 127).reshape(n, 256, 384)
            P[i : i + n] = r["pool"]
            A[i : i + n] = np.stack([a[1].reshape(-1) for a in q])
            Hs[i : i + n] = np.stack([a[2] for a in q])
            if i // B % 60 == 1:
                print(i + n, N, round((time.time() - t) / (i + n), 3), flush=True)
    np.savez(out + ".npz", pool=P, area=A, H=Hs)
    print("ready", N, round(time.time() - t), flush=True)
