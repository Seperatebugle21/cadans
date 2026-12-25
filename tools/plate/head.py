"""The part that is trained, third version. It starts with everything that the open model knows. At every place that is food, the foods share that place, so each place counts once."""

import os

os.environ["TF_CPP_MIN_LOG_LEVEL"] = "3"
import numpy as np, tensorflow as tf


def sg(x):
    return tf.stop_gradient(x)


class Head(tf.Module):
    def __init__(s, own=285, layers=2, D=256, drop=0.1, seed=0, align=None, cams=6, start=(0.9, 0.3, 0.7, -3.6)):
        super().__init__()
        r = np.random.default_rng(seed)
        s.drop = drop
        s.D = D
        s.L = layers
        s.own = own

        def W(a, b, k=1.0):
            return tf.Variable((r.normal(0, k / np.sqrt(a), (a, b))).astype(np.float32), name="w")

        def B(n, v=0.0):
            return tf.Variable(np.full(n, v, np.float32), name="b")

        s.i = (W(384, D), B(D))
        s.g = (W(768, D), B(D))
        s.pos = tf.Variable(r.normal(0, 0.02, (1, 256, D)).astype(np.float32), name="b")
        s.bl = [
            dict(
                q=(W(D, D), B(D)),
                k=(W(D, D), B(D)),
                v=(W(D, D), B(D)),
                o=(W(D, D, 0.3), B(D)),
                a=(W(D, 2 * D), B(2 * D)),
                b=(W(2 * D, D, 0.3), B(D)),
                n1=(B(D, 1.0), B(D)),
                n2=(B(D, 1.0), B(D)),
            )
            for _ in range(layers)
        ]
        s.n = (B(D, 1.0), B(D))
        s.al = (tf.constant(align[0].astype(np.float32)), tf.constant(align[1].astype(np.float32)))
        s.t1 = (W(768, 512, 3.0), B(512))
        s.ta = (W(512, D, 0.1), B(D))
        s.td = (W(512, D, 0.1), B(D))
        s.tc = (W(512, D, 0.3), B(D))
        s.tb = (W(512, 4, 0.05), B(4))
        s.oa = tf.Variable(np.zeros((own, D + 1), np.float32), name="o")
        s.od = tf.Variable(np.zeros((own, D + 1), np.float32), name="o")
        s.sc = tf.Variable(np.array([1.0, -2.0, start[0], start[1], start[2], start[3], 0.1], np.float32), name="b")
        s.h = (W(D, 1, 0.1), B(1, 0.5))
        s.u = (W(D, 1, 0.1), B(1))
        s.hu = tf.Variable(np.float32(0.7), name="b")
        s.fd = (W(D, 1, 0.1), B(1))
        s.mt = (W(D, 2, 0.1), B(2))
        s.b_c = tf.Variable(np.float32(-4.0), name="b")
        s.cam = tf.Variable(np.zeros(cams, np.float32), name="b")

    def places(s, tok, pool, train=False):
        D = s.D
        d = lambda x, k: tf.reshape(tf.reshape(x, [-1, x.shape[-1]]) @ k[0] + k[1], [-1, 256, k[0].shape[1]])
        ln = lambda x, k: (x - tf.reduce_mean(x, -1, keepdims=True)) * tf.math.rsqrt(tf.math.reduce_variance(x, -1, keepdims=True) + 1e-5) * k[0] + k[1]
        dr = lambda x: tf.nn.dropout(x, s.drop) if train else x
        x = d(tok, s.i) + (tf.matmul(pool, s.g[0]) + s.g[1])[:, None] + s.pos
        for b in s.bl:
            y = ln(x, b["n1"])
            f = lambda k: tf.transpose(tf.reshape(d(y, b[k]), [-1, 256, 8, D // 8]), [0, 2, 1, 3])
            a = tf.nn.softmax(tf.matmul(f("q"), f("k"), transpose_b=True) / np.sqrt(D / 8).astype(np.float32))
            v = tf.matmul(a, f("v"))
            x = x + dr(d(tf.reshape(tf.transpose(v, [0, 2, 1, 3]), [-1, 256, D]), b["o"]))
            x = x + dr(d(tf.nn.gelu(d(ln(x, b["n2"]), b["a"])), b["b"]))
        return ln(x, s.n), tf.math.l2_normalize(d(tok, s.al), -1)

    def foods(s, text, mean, dens, stat, own=0, weighed=None):
        """text: foods by 768 of length one, the first `own` are those of the app. stat: usual comparison and spread with the whole picture and with its places."""
        t = text - mean
        h = tf.nn.gelu(t @ s.t1[0] + s.t1[1])
        f = lambda k: h @ k[0] + k[1]
        a, d, c, b = f(s.ta), f(s.td), f(s.tc), f(s.tb)
        n = t.shape[0]
        pad = lambda o: tf.concat([o[:own], tf.zeros([n - own, s.D + 1])], 0)
        A, O = pad(s.oa), pad(s.od)
        w = tf.ones([n]) if weighed is None else tf.constant(weighed, tf.float32)
        return dict(
            a=a + A[:, : s.D],
            d=(d + O[:, : s.D]) * w[:, None],
            c=c,
            ba=b[:, 0] + A[:, s.D],
            bp=b[:, 1],
            off=(b[:, 2] + O[:, s.D]) * w,
            ld=tf.math.log(tf.constant(dens, tf.float32)),
            bc=b[:, 3],
            t=t,
            stat=tf.constant(stat, tf.float32),
        )

    def __call__(s, tok, pool, q, train=False, app=None):
        F, E = s.places(tok, pool, train)
        k = np.float32(1 / np.sqrt(s.D))
        m = lambda w: tf.matmul(F, w, transpose_b=True) * k
        one = lambda w: tf.reshape(tf.reshape(F, [-1, s.D]) @ w[0] + w[1], [-1, 256, w[0].shape[1]])
        st = q["stat"]
        app = app or s.own
        z = (tf.matmul(E, q["t"], transpose_b=True) - st[2]) / st[3]
        g = (tf.math.l2_normalize(pool, -1) @ tf.transpose(q["t"]) - st[0]) / st[1]
        la = s.sc[0] * z + m(q["a"]) + (s.sc[1] + q["ba"])[None, None]
        zt = tf.reduce_mean(tf.math.top_k(tf.transpose(z, [0, 2, 1]), 12).values, -1)
        most = tf.reduce_max(g[:, :app], 1, keepdims=True)
        l0 = s.sc[2] * g + s.sc[3] * zt + s.sc[4] * (g - most) + s.sc[5]
        top = tf.reduce_logsumexp(la * 1.5, 1) / 1.5 - np.float32(np.log(8))
        lp = l0 + s.sc[6] * top + q["bp"][None]
        high = tf.nn.softplus(one(s.h))
        u = one(s.u) + s.hu * tf.math.log(high / 1.5 + 0.2)
        fd = one(s.fd)[:, :, 0]
        dens = tf.exp(tf.clip_by_value(0.6 * tf.tanh(m(q["d"])) + u + (q["off"] + q["ld"])[None, None], -7.0, 2.3))
        lc = m(q["c"]) + s.b_c + q["bc"][None, None] + 0.5 * la
        return dict(zt=zt, la=la, lp=lp, l0=l0, dens=dens, lc=lc, h=high[:, :, 0], u=u[:, :, 0], fd=fd, mt=tf.exp(tf.clip_by_value(one(s.mt), -7.0, 3.0)), g=g)

    def share(s, r):
        return tf.nn.softmax(r["la"] + 0.5 * tf.clip_by_value(r["lp"], -8.0, 8.0)[:, None], -1)
