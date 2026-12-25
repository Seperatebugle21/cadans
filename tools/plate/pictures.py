"""Chooses internet pictures of food, cuts out the part with the food, and keeps the boxes around everything on it."""

import csv, json, os, sys, random, collections, time, urllib.request, numpy as np, cv2
from concurrent.futures import ThreadPoolExecutor

cv2.setNumThreads(1)
random.seed(3)
names = {r[0]: r[1] for r in csv.reader(open("oi_oidv7-class-descriptions.csv"))}
SKIP = {
    "Bottle",
    "Wine",
    "Wine glass",
    "Beer",
    "Coffee cup",
    "Cocktail",
    "Juice",
    "Coffee (drink)",
    "Mug",
    "Tea",
    "Milk",
    "Food",
    "Tableware",
    "Snack",
    "Dessert",
    "Fruit",
    "Fast food",
    "Fish",
    "Baked goods",
    "Vegetable",
    "Seafood",
    "Knife",
    "Fork",
    "Spoon",
    "Chopsticks",
    "Cake stand",
    "Serving tray",
    "Mixing bowl",
    "Wok",
    "Frying pan",
    "Cutting board",
    "Saucer",
    "Platter",
    "Plate",
    "Bowl",
    "Cream",
    "Honeycomb",
    "Pumpkin",
    "Squid",
    "Turkey",
    "Lobster",
}
DISH = {"Plate", "Bowl", "Platter"}
boxes = collections.defaultdict(list)
f = csv.reader(open("oi/train.csv"))
next(f)
for r in f:
    if r[11] == "1":
        continue
    boxes[r[0]].append((names[r[2]], float(r[4]), float(r[6]), float(r[5]), float(r[7]), r[10] == "1", r[12] == "1"))
by = collections.defaultdict(list)
for i, b in boxes.items():
    k = {c for c, *_ in b if c not in SKIP}
    food = [x for x in b if x[0] not in SKIP]
    if not food:
        continue
    # A tiny thing in a big picture says little.
    if max((x[3] - x[1]) * (x[4] - x[2]) for x in food) < 0.01:
        continue
    for c in k:
        by[c].append((-(any(x[0] in DISH for x in b) * 2 + min(len(k), 3) + random.random() * 2), i))
pick = set()
for c, l in sorted(by.items(), key=lambda x: len(x[1])):
    l.sort()
    have = sum(i in pick for _, i in l)
    for _, i in l:
        if have >= int(sys.argv[1]):
            break
        if i not in pick:
            pick.add(i)
            have += 1
pick = sorted(pick)
print(len(pick), flush=True)
os.makedirs("oi/pic", exist_ok=True)


def one(i):
    out = f"oi/pic/{i}.jpg"
    r = random.Random(i)
    for k in range(4):
        try:
            b = urllib.request.urlopen(f"https://open-images-dataset.s3.amazonaws.com/train/{i}.jpg", timeout=60).read()
            break
        except Exception as e:
            if k == 3:
                return None
            time.sleep(1 + k)
    im = cv2.imdecode(np.frombuffer(b, np.uint8), cv2.IMREAD_COLOR)
    if im is None:
        return None
    h, w = im.shape[:2]
    B = boxes[i]
    use = [x for x in B if x[0] not in SKIP or x[0] in DISH]
    x0 = min(x[1] for x in use) * w
    x1 = max(x[3] for x in use) * w
    y0 = min(x[2] for x in use) * h
    y1 = max(x[4] for x in use) * h
    s = max(x1 - x0, y1 - y0) * r.uniform(1.02, 1.35)
    cx = (x0 + x1) / 2
    cy = (y0 + y1) / 2
    sw = min(s, w)
    sh = min(s, h)
    a = min(max(cx - sw / 2, 0), w - sw)
    b0 = min(max(cy - sh / 2, 0), h - sh)
    # The app always gives a square, so a long picture is cut and not squeezed.
    if sw > 1.25 * sh:
        d = sw - 1.25 * sh
        a += r.uniform(0, d)
        sw = 1.25 * sh
    if sh > 1.25 * sw:
        d = sh - 1.25 * sw
        b0 += r.uniform(0, d)
        sh = 1.25 * sw
    a, b0, sw, sh = map(int, (a, b0, sw, sh))
    c = im[b0 : b0 + sh, a : a + sw]
    q = 448 / max(sw, sh)
    if q < 1:
        c = cv2.resize(c, None, fx=q, fy=q, interpolation=cv2.INTER_AREA)
    cv2.imwrite(out, c, [cv2.IMWRITE_JPEG_QUALITY, 92])
    keep = []
    for n, X0, Y0, X1, Y1, g, ins in B:
        o = [(X0 * w - a) / sw, (Y0 * h - b0) / sh, (X1 * w - a) / sw, (Y1 * h - b0) / sh]
        full = (o[2] - o[0]) * (o[3] - o[1])
        o = [min(max(v, 0), 1) for v in o]
        part = (o[2] - o[0]) * (o[3] - o[1])
        if part > 0.3 * full and part > 0:
            keep.append([n, *[round(v, 4) for v in o], int(g), int(ins), round(part / full, 2)])
    return i, keep


t = time.time()
res = {}
with ThreadPoolExecutor(20) as ex:
    for n, r in enumerate(ex.map(one, pick)):
        if r:
            res[r[0]] = r[1]
        if n % 2000 == 1999:
            print(n + 1, len(res), round(time.time() - t), flush=True)
json.dump(res, open("oi/boxes.json", "w"))
json.dump([{"id": i, "crop": [0, 0, 1, 1]} for i in sorted(res)], open("oi/pick.json", "w"))
print("done", len(res), round(time.time() - t))
