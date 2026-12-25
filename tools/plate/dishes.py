"""Chooses internet pictures of dishes by their labels (only out of the training part, the others are for the test) and fetches them. python dish_get.py <most per food>"""

import json, collections, random, os, sys, time, urllib.request, numpy as np, cv2
from concurrent.futures import ThreadPoolExecutor

cv2.setNumThreads(1)
random.seed(5)
J = json.load(open("dish/classes.json"))
K = {v["id"]: k for k, v in J.items()}
top = int(sys.argv[1])
have = collections.defaultdict(dict)
for f, least in (("mach", 0.7), ("train", 0.5)):
    for l in open(f"dish/{f}.csv"):
        a = l.strip().split(",")
        if len(a) == 3 and a[1] in K and J[K[a[1]]]["foods"] and float(a[2]) >= least:
            have[a[0]][K[a[1]]] = float(a[2])
by = collections.defaultdict(list)
for i, c in have.items():
    for k, s in c.items():
        # A class that stands for one food says more than one that stands for three.
        for x in J[k]["foods"]:
            by[x].append(
                (-(s + random.random() * 0.35 - 0.12 * len(J[k]["foods"]) - (0.25 if len(c) == 1 and k in ("Leaf vegetable", "Bread", "Muffin") else 0)), i)
            )
pick = set()
for x, l in sorted(by.items(), key=lambda q: len(q[1])):
    l = sorted(set(l))
    n = sum(i in pick for _, i in l)
    for _, i in l:
        if n >= top:
            break
        if i not in pick:
            pick.add(i)
            n += 1
pick = sorted(pick)[::-1]
print(len(pick), "pictures", len(by), "foods", flush=True)
os.makedirs("dish/pic", exist_ok=True)


def one(i):
    out = f"dish/pic/{i}.jpg"
    if os.path.exists(out):
        return i
    for k in range(4):
        try:
            b = urllib.request.urlopen(f"https://open-images-dataset.s3.amazonaws.com/train/{i}.jpg", timeout=60).read()
            break
        except Exception:
            if k == 3:
                return None
            time.sleep(1 + k)
    im = cv2.imdecode(np.frombuffer(b, np.uint8), cv2.IMREAD_COLOR)
    if im is None:
        return None
    h, w = im.shape[:2]
    q = 416 / min(h, w)
    if q < 1:
        im = cv2.resize(im, None, fx=q, fy=q, interpolation=cv2.INTER_AREA)
    cv2.imwrite(out, im, [cv2.IMWRITE_JPEG_QUALITY, 90])
    return i


t = time.time()
got = []
with ThreadPoolExecutor(64) as ex:
    for n, i in enumerate(ex.map(one, pick)):
        if i:
            got.append(i)
        if n % 2000 == 0:
            print(n, round(time.time() - t), flush=True)
json.dump({i: have[i] for i in got}, open("dish/labels2.json", "w"))
print("ready", len(got), flush=True)
