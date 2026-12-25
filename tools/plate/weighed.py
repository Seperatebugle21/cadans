"""What was weighed on every plate of Nutrition5k, and the names of the ingredients as the open model reads them."""

import csv, json, numpy as np


def load():
    ing = [r for r in csv.reader(open("n5k/ingredients_metadata.csv"))][1:]
    names = [r[0] for r in ing]
    at = {n: i for i, n in enumerate(names)}
    val = np.array([[float(v or 0) for v in r[2:6]] for r in ing], np.float32)  # kcal, fat, carb, protein in a gram
    dish = {}
    for f in ("n5k/dish_metadata_cafe1.csv", "n5k/dish_metadata_cafe2.csv"):
        for r in csv.reader(open(f)):
            g = np.zeros(len(names), np.float32)
            for k in range(6, len(r) - 6, 7):
                n = r[k + 1]
                if n in at:
                    g[at[n]] += float(r[k + 2])
            dish[r[0]] = (np.array([float(v) for v in r[1:6]], np.float32), g)
    test = set(open("n5k/rgb_test_ids.txt").read().split())
    return names, val, dish, test


if __name__ == "__main__":
    names, val, dish, test = load()
    print(len(names), len(dish), len(test))
    G = np.stack([d[1] for d in dish.values()])
    T = np.stack([d[0] for d in dish.values()])
    n = (G > 0).sum(0)
    print("used", (n > 0).sum(), (n >= 10).sum())
    o = np.argsort(-n)
    print([(names[i], int(n[i]), round(float(G[:, i].sum() / max(n[i], 1))), round(float(val[i, 0]), 2)) for i in o[:70]])
    print("sum check", np.abs(G.sum(1) - T[:, 1]).max(), np.percentile(T[:, 0], [5, 50, 95, 99, 100]), np.percentile(T[:, 1], [5, 50, 95, 99, 100]))
    k = G @ val[:, 0]
    print("kcal check", np.percentile(np.abs(k - T[:, 0]) / np.maximum(T[:, 0], 1), [50, 90, 99]))
    kc = (G * val[:, 0]).sum(0)
    o = np.argsort(-kc)
    print([(names[i], round(float(kc[i] / kc.sum() * 100), 1)) for i in o[:40]])
