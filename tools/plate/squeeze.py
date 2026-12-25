import numpy as np

r = np.random.default_rng(0)
X = []
for f, k in (("w/mid.tokens.npy", 12), ("w/f101.tokens.npy", 12)):
    T = np.load(f, mmap_mode="r")
    for i in range(0, len(T)):
        p = r.choice(256, k, replace=False)
        X.append(np.array(T[i][np.sort(p)], np.float32))
X = np.concatenate(X)
m = X.mean(0)
C = np.cov((X - m).T)
w, v = np.linalg.eigh(C)
o = np.argsort(-w)
w, v = w[o], v[:, o]
print("kept", {d: round(float(w[:d].sum() / w.sum()), 4) for d in (128, 256, 384, 512)})
d = 384
np.savez("w/pca.npz", m=m.astype(np.float32), v=(v[:, :d] / np.sqrt(w[:d] * 0.7 + w[:d].mean() * 0.3)).astype(np.float32), w=w)
