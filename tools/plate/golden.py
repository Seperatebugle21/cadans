"""The photo for the tests on both phones, and what has to be seen in it. python golden.py <head> <id> <cw> <cn>"""

import os

CADANS = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
import sys, os, json

f, pid, cw, cn = sys.argv[1], sys.argv[2], float(sys.argv[3]), float(sys.argv[4])
sys.argv = sys.argv[:1]
import numpy as np, cv2, tensorflow as tf
from say import say
from foods import *
import reader as R3

sys.argv = ["zoom", "A", "0", "1"]
from zoom import big

O = CADANS + "/androidApp/src/androidTest/assets/"
L = {l.split("|")[0]: l.split("|")[1] for n in ("truth", "truthc") for l in open(f"test/{n}.txt", encoding="utf-8")}
cv2.imwrite(O + "plate.jpg", big(pid, L[pid], 768), [cv2.IMWRITE_JPEG_QUALITY, 88])
im = cv2.imread(O + "plate.jpg")
x = cv2.resize(im, (256, 256), interpolation=cv2.INTER_AREA)[:, :, ::-1].astype(np.float32) / 127.5 - 1
i = tf.lite.Interpreter("out/eyes8.tflite", num_threads=1)
r = i.get_signature_runner("serving_default")(image=x[None])
o = say(f, r["tokens"], r["pool"], cw=cw, cn=cn)
p = s(o["lp"][0])
q = R3.read(o, 0, 27.0, 1.0)
open(O + "plate.txt", "w").write(
    "What the models say about plate.jpg, where they were measured: how likely each food is, and what is on the plate in grams.\n"
    + "".join(f"chance|{n}|{v:.3f}\n" for n, v in zip(NAMES, p))
    + "".join(f"plate|{a['name']}|{a['g']:.0f}\n" for a in q)
)
print([(a["name"], round(a["g"]), a["p"], round(a["ch"], 2)) for a in q])
