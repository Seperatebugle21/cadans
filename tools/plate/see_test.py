"""What the open model sees in the test photos: outside grey as in the app, and mirrored."""

import os

os.environ["TF_CPP_MIN_LOG_LEVEL"] = "3"
import numpy as np, tensorflow as tf, vit

X = np.load("test/crops.npy")[:, :, :, ::-1].astype(np.float32) / 127.5 - 1
z = np.load("w/pca.npz")
i = tf.lite.Interpreter("out/eyes8.tflite", num_threads=1)
r = i.get_signature_runner("serving_default")
T = []
P = []
TF = []
PF = []
for x in X:
    o = r(image=x[None])
    T.append(o["tokens"][0])
    P.append(o["pool"][0])
    o = r(image=x[None, :, ::-1])
    TF.append(o["tokens"][0])
    PF.append(o["pool"][0])
np.savez(
    "test/feat.npz", t=np.stack(T).astype(np.float16), p=np.stack(P).astype(np.float32), tf=np.stack(TF).astype(np.float16), pf=np.stack(PF).astype(np.float32)
)
print("ready", len(T))
