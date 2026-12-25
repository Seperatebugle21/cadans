"""What every single place says about the open model's words, as a straight line from the 384 numbers. And the words of all foods."""

import os

os.environ["TF_CPP_MIN_LOG_LEVEL"] = "3"
import numpy as np, tensorflow as tf, vit, labels, csv, json

z = np.load("w/pca.npz")
PM, PV = z["m"], z["v"]
r = np.random.default_rng(1)
X = []
im = vit.Image()
o = im.m
q = tf.constant(im.P["MAPHead_0/probe"])
f = tf.function(lambda x: im.pool(x))
S = []
for n in ("over", "oi"):
    if not os.path.exists(f"w/{n}.tok.npy"):
        continue
    K = np.load(f"w/{n}.tok.npy", mmap_mode="r")
    N = 19572 if n == "over" else 0
    if N:
        i = np.sort(r.choice(N, 600, False))
        S.append(K[i][:, r.choice(256, 48, False)].reshape(-1, 384).astype(np.float32) / 24)
T = np.load("w/mid.tokens.npy", mmap_mode="r")
F = np.load("w/f101.tokens.npy", mmap_mode="r")
full = np.concatenate(
    [np.asarray(T[r.choice(len(T), 300, False)][:, ::7]).reshape(-1, 768), np.asarray(F[r.choice(len(F), 900, False)][:, ::7]).reshape(-1, 768)]
).astype(np.float32)
X = (full - PM) @ PV
back = X @ np.linalg.pinv(PV) + PM
print("kept of the numbers", 1 - ((back - full) ** 2).sum() / ((full - full.mean(0)) ** 2).sum())
E = np.concatenate([f(tf.constant(full[i : i + 512][:, None])).numpy() for i in range(0, len(full), 512)])
E /= np.linalg.norm(E, axis=1, keepdims=True)
A = np.concatenate([X, np.ones((len(X), 1), np.float32)], 1)
n = len(A) * 9 // 10
w = np.linalg.solve(A[:n].T @ A[:n] + 10 * np.eye(385), A[:n].T @ E[:n])
p = A[n:] @ w
p /= np.linalg.norm(p, axis=1, keepdims=True)
print("same direction", (p * E[n:]).sum(1).mean())
np.savez("w/align.npz", w=w[:384], b=w[384])
print("ready")
