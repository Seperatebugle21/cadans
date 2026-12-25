"""Everything the model gives to the app, version 3: also how heavy and how rich each place is, over all foods together."""

import sys, os

os.environ["PARTS"] = "none"
import numpy as np, tensorflow as tf
from foods import N, VAL

_a = sys.argv
sys.argv = sys.argv[:1]
import train as T3

sys.argv = _a
VQ = T3.VQ[:, 0].copy()
VQ[:N] = np.where(T3.weighed[:N], VQ[:N], VAL[:, 0])
WE = T3.weighed.copy()


def say(f, t, p, batch=32, cw=1.0, cn=1.0):
    """cw, cn: how much heavier the foods are that were weighed, and the ones that never were."""
    net = T3.restore(f) if isinstance(f, str) else f
    q = T3.queries(net)
    out = {k: [] for k in ("lp", "here", "dens", "lc", "fd", "h", "l0", "g", "mass", "rich")}
    c = np.where(WE, cw, cn).astype(np.float32)
    for i in range(0, len(t), batch):
        r = net(tf.constant(t[i : i + batch].astype(np.float32)), tf.constant(p[i : i + batch]), q)
        S = net.share(r)
        D = r["dens"] * c
        m = S * D
        for k, v in dict(
            lp=r["lp"][:, :N],
            here=(r["la"] + 0.5 * tf.clip_by_value(r["lp"], -8.0, 8.0)[:, None])[:, :, :N],
            dens=D[:, :, :N],
            lc=r["lc"][:, :, :N],
            fd=tf.sigmoid(r["fd"]),
            h=r["h"],
            l0=r["l0"][:, :N],
            g=r["g"][:, :N],
            mass=tf.reduce_sum(m, -1),
            rich=tf.reduce_sum(m * VQ.astype(np.float32), -1),
        ).items():
            out[k].append(v.numpy())
    return {k: np.concatenate(v) for k, v in out.items()}
