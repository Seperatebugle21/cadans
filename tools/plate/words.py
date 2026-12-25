import os

os.environ["TF_CPP_MIN_LOG_LEVEL"] = "3"
import numpy as np, open_model as vit, weighed as labels

names, val, dish, test = labels.load()
t = vit.Text()
tp = ["a photo of {}, a type of food.", "{}", "a plate with {}"]


def emb(l):
    e = sum(t([p.format(x) for x in l]) for p in tp)
    return (e / np.linalg.norm(e, axis=1, keepdims=True)).astype(np.float32)


oi = [l.strip() for l in open("oi_foods.txt")]
np.savez(
    "w/words.npz",
    n5=emb([n.lower() for n in names]),
    oi=emb([n.lower().replace(" (fruit)", "").replace(" (plant)", "").replace("common ", "") for n in oi]),
    oin=np.array(oi),
)
print("ready")
