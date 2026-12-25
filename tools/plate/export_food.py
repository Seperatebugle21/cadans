"""The trained part for the phones. python export_food.py <head> <how much heavier the weighed foods are> <and the others>"""

import sys, os

f0, cw, cn = sys.argv[1], float(sys.argv[2]), float(sys.argv[3])
sys.argv = sys.argv[:1]
os.environ["PARTS"] = "none"
import numpy as np, tensorflow as tf
from say import say, T3, VQ, WE

net = T3.restore(f0)
N = T3.NA
Q = {k: np.asarray(v, np.float32) for k, v in T3.queries(net).items()}
C = np.where(WE, cw, cn).astype(np.float32)
R = VQ.astype(np.float32)


class M(tf.Module):
    @tf.function(input_signature=[tf.TensorSpec([1, 256, 384], tf.float32, name="tokens"), tf.TensorSpec([1, 768], tf.float32, name="pool")])
    def go(self, tokens, pool):
        r = net(tokens, pool, {k: tf.constant(v) for k, v in Q.items()})
        full = r["la"] + 0.5 * tf.clip_by_value(r["lp"], -8.0, 8.0)[:, None]
        D = r["dens"] * C
        m = tf.nn.softmax(full, -1) * D
        f = lambda x: tf.reshape(x[:, :, :N], [1, 256, N])
        return dict(
            present=tf.reshape(r["lp"][:, :N], [1, N]),
            here=f(full),
            weight=f(D),
            middle=f(r["lc"]),
            food=tf.reshape(r["fd"], [1, 256]),
            mass=tf.reshape(tf.reduce_sum(m, -1), [1, 256]),
            rich=tf.reshape(tf.reduce_sum(m * R, -1), [1, 256]),
        )


def save(d):
    m = M()
    m.net = net
    tf.saved_model.save(m, d, signatures={"serving_default": m.go})
    return d


if __name__ == "__main__":
    c = tf.lite.TFLiteConverter.from_saved_model(save("out/food_saved"), signature_keys=["serving_default"])
    c.optimizations = [tf.lite.Optimize.DEFAULT]
    c.target_spec.supported_types = [tf.float16]
    b = c.convert()
    open("out/food.tflite", "wb").write(b)
    print("size", len(b) / 1e6)
    Z = np.load("test/feat.npz")
    t, p = Z["t"][:4].astype(np.float32), Z["p"][:4]
    o = say(net, t, p, cw=cw, cn=cn)
    i = tf.lite.Interpreter("out/food.tflite")
    r = i.get_signature_runner("serving_default")
    for j in range(4):
        a = r(tokens=t[j : j + 1], pool=p[j : j + 1])
        print(
            {
                k: round(float(np.abs(a[k][0] - o[l][j]).max()), 4)
                for k, l in (("present", "lp"), ("here", "here"), ("weight", "dens"), ("middle", "lc"), ("mass", "mass"), ("rich", "rich"))
            },
            "food",
            round(float(np.abs(1 / (1 + np.exp(-a["food"][0])) - o["fd"][j]).max()), 4),
        )
    # Core ML knows the error function, but not the other half of it, which TensorFlow uses.
    tf.nn.gelu = lambda x, approximate=False: x * 0.5 * (1 + tf.math.erf(x * np.float32(1 / np.sqrt(2))))
    save("out/food_core")
