"""The part that looks, for the iPhone. It counts with 16 bits there, and nothing above 65504 fits. So what is squared is made
smaller first, and the curve between the layers stops where it is flat. The outcome is the same. python export_eyes_iphone.py [check]"""

import os

CADANS = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
import sys

check = "check" in sys.argv
sys.argv = sys.argv[:1]
import numpy as np, tensorflow as tf, cv2

if check:
    from say import say
import export_eyes as E, open_model as vit
from export_eyes import I, EN, QQ, PM, PV2, sp

F = lambda x: x  # every step goes through this, so that a check can round it to 16 bits
SMALL = 16.0


def ln(x, a, b, small=SMALL):
    y = F(x / small)
    d = F(y - F(tf.reduce_mean(y, -1, keepdims=True)))
    v = F(tf.reduce_mean(F(d * d), -1, keepdims=True))
    return F(F(F(d * F(tf.math.rsqrt(F(v + 1e-6 / small**2)))) * F(a)) + F(b))


def gelu(x):
    c = F(tf.clip_by_value(x, -8.0, 8.0))
    return F(F(x * 0.5) * F(1.0 + F(tf.tanh(F(F(c + F(0.044715 * F(F(c * c) * c))) * 0.7978845608)))))


def gelu_old(x):
    return F(F(x * 0.5) * F(1.0 + F(tf.tanh(F(F(x + F(0.044715 * F(x**3))) * 0.7978845608)))))


def dense(x, k, b):
    return F(F(vit.dense(x, W(k), 0 * b)) + F(b))


W = lambda k: k


def attend(q, k, v, h=12):
    f = lambda t: tf.transpose(tf.reshape(t, [1, -1, h, 64]), [0, 2, 1, 3])
    a = F(tf.nn.softmax(F(F(tf.matmul(f(q), f(k), transpose_b=True)) * 0.125)))
    return tf.reshape(tf.transpose(F(tf.matmul(a, f(v))), [0, 2, 1, 3]), [1, -1, h * 64])


def go(image, ln=ln, gelu=gelu):
    x = F(F(tf.nn.conv2d(image, W(I.P["embedding/kernel"]), 16, "VALID")) + F(I.P["embedding/bias"]))
    x = F(tf.reshape(x, [1, 256, 768]) + F(I.P["pos_embedding"]))
    for o in I.b:
        y = ln(x, *o["n0"])
        x = F(x + dense(attend(dense(y, *o["query"]), dense(y, *o["key"]), dense(y, *o["value"])), *o["out"]))
        y = ln(x, *o["n1"])
        x = F(x + dense(F(gelu(dense(y, *o["Dense_0"])) * F(o["s1"])), *o["Dense_1"]))
    t = ln(x, *EN)
    o = I.m
    k = F(t * F(o["sx"]))
    q = tf.constant(QQ)
    y = dense(attend(q, dense(k, *o["key"]), dense(k, *o["value"])), *o["out"])
    w = ln(y, *o["n0"])
    p = F(y + dense(F(gelu(dense(w, *o["Dense_0"])) * F(o["s1"])), *o["Dense_1"]))
    return dict(tokens=tf.reshape(F(tf.matmul(tf.reshape(F(F(t - F(PM)) * F(1 / sp)), [256, 768]), W(PV2))), [1, 256, 384]), pool=tf.reshape(p, [1, 768]))


class M(tf.Module):
    @tf.function(input_signature=[tf.TensorSpec([1, 256, 256, 3], tf.float32, name="image")])
    def go(self, image):
        return go(image)


if check:
    from foods import *
    import reader as R3

    im = cv2.imread(CADANS + "/androidApp/src/androidTest/assets/plate.jpg")[:, :, ::-1]
    x = (cv2.resize(im, (256, 256), interpolation=cv2.INTER_AREA).astype(np.float32) / 127.5 - 1)[None]
    i = tf.lite.Interpreter("out/eyes32.tflite", num_threads=4)
    ref = i.get_signature_runner("serving_default")(image=x)

    def tell(n, o):
        t, p = np.array(o["tokens"]), np.array(o["pool"])
        q = R3.read(say("w/final1.npz", t, p, cw=1.05, cn=0.92), 0, 27.0, 1.0)
        print(
            f"{n:34s} tokens off {np.linalg.norm(t - ref['tokens']) / np.linalg.norm(ref['tokens']):.4f} pool off {np.linalg.norm(p - ref['pool']) / np.linalg.norm(ref['pool']):.4f}",
            [(z["name"], round(z["g"]), round(float(z["ch"]), 2)) for z in q],
            flush=True,
        )

    half = lambda x: tf.cast(tf.cast(x, tf.float16), tf.float32)

    def int8(k):
        k = np.asarray(k)
        ax = 0 if k.ndim == 2 else (0, 1, 2)
        s = np.abs(k).max(axis=ax, keepdims=True) / 127
        return (np.round(k / s) * s).astype(np.float32)

    tell("32 bits", ref)
    tell("new, 32 bits", go(x))
    W = int8
    tell("new, 32 bits, weights 8", go(x))
    F = half
    tell("new, 16 bits, weights 8", go(x))
    tell("as it was, 16 bits, weights 8", go(x, lambda x, a, b: ln(x, a, b, 1.0), gelu_old))
    sys.exit()
if __name__ == "__main__":
    m = M()
    tf.saved_model.save(m, "out/eyes_ios", signatures={"serving_default": m.go})
    print("ready")
