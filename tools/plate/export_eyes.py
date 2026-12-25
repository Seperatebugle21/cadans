"""The open model for Android: pictures to 256 places of 384 numbers and one of 768. python export_eyes.py <how much of the scale goes to the weights>
With numbers of 8 bits, one channel that is much bigger than the others spoils those. So every channel is divided by its usual size first, and the weights after it are multiplied by the same: the outcome stays the same."""

import os

os.environ["TF_CPP_MIN_LOG_LEVEL"] = "3"
import numpy as np, tensorflow as tf, vit, sys, cv2
from vit import ln, dense, attend, gelu

al = float(sys.argv[1]) if len(sys.argv) > 1 else 0.5
z = np.load("w/pca.npz")
PM, PV = z["m"].astype(np.float32), z["v"].astype(np.float32)


def pic(f):
    im = cv2.imread(f)[:, :, ::-1]
    h, w = im.shape[:2]
    s = min(h, w)
    im = im[(h - s) // 2 : (h + s) // 2, (w - s) // 2 : (w + s) // 2]
    return cv2.resize(im, (256, 256), interpolation=cv2.INTER_AREA).astype(np.float32) / 127.5 - 1


I = vit.Image()
X = np.stack([pic("dish/pic/" + f) for f in sorted(os.listdir("dish/pic"))[::700][:20]])
mx = lambda t: np.sqrt((t.numpy().reshape(-1, t.shape[-1]) ** 2).mean(0) + 1e-6)
be = float(sys.argv[2]) if len(sys.argv) > 2 else 0


def S(x, *w):
    a = np.maximum(mx(x), 1e-3)
    b = np.maximum(np.max([np.sqrt((k**2).mean(1)) for k in w], 0), 1e-4)
    s = a**al / b**be
    return (s / np.exp(np.log(s).mean())).astype(np.float32)


def smooth(o, x, cross=None):
    """Changes the weights of one block, and gives what comes out of it."""
    k = lambda n: o[n][0]
    y = ln(x, *o["n0"]) if cross is None else None
    if cross is None:
        s = S(y, k("query"), k("key"), k("value"))
        q, v = y, y
        a = attend(dense(y, *o["query"]), dense(y, *o["key"]), dense(y, *o["value"]))
        t = S(a, k("out"))
        y2 = dense(a, *o["out"])
        x = x + y2
        o["n0"] = (o["n0"][0] / s, o["n0"][1] / s)
        for n in ("query", "key", "value"):
            o[n] = (s[:, None] * k(n), o[n][1])
        w = "n1"
    else:
        P = cross
        s = S(x, k("key"), k("value"))
        qq = tf.tile(tf.constant(P), [x.shape[0], 1, 1])
        a = attend(dense(qq, *o["query"]), dense(x, *o["key"]), dense(x, *o["value"]))
        t = S(a, k("out"))
        x = dense(a, *o["out"])
        o["sx"] = 1 / s
        for n in ("key", "value"):
            o[n] = (s[:, None] * k(n), o[n][1])
        w = "n0"
    o["value"] = (k("value") / t, o["value"][1] / t)
    o["out"] = (t[:, None] * k("out"), o["out"][1])
    y = ln(x, *o[w])
    s = S(y, k("Dense_0"))
    h = gelu(dense(y, *o["Dense_0"]))
    u = S(h, k("Dense_1"))
    r = x + dense(h, *o["Dense_1"])
    o[w] = (o[w][0] / s, o[w][1] / s)
    o["Dense_0"] = (s[:, None] * k("Dense_0"), o["Dense_0"][1])
    o["Dense_1"] = (u[:, None] * k("Dense_1"), o["Dense_1"][1])
    o["s1"] = 1 / u
    return r


x = tf.nn.conv2d(X, I.P["embedding/kernel"], 16, "VALID") + I.P["embedding/bias"]
x = tf.reshape(x, [-1, 256, 768]) + I.P["pos_embedding"]
for o in I.b:
    x = smooth(o, x)
EN = (I.P["Transformer/encoder_norm/scale"], I.P["Transformer/encoder_norm/bias"])
t = ln(x, *EN)
sp = S(t - PM, PV)
pool = smooth(I.m, t, I.P["MAPHead_0/probe"])
PV2 = sp[:, None] * PV
QQ = vit.dense(tf.constant(I.P["MAPHead_0/probe"]), *I.m["query"]).numpy()


class M(tf.Module):
    @tf.function(input_signature=[tf.TensorSpec([1, 256, 256, 3], tf.float32, name="image")])
    def go(self, image):
        # Always 1, but the converter cannot know that. Otherwise it moves the scales into the weights, which then get rounded badly.
        one = tf.minimum(1.0, tf.reduce_max(image) + 9.0)
        ln = lambda x, a, b: vit.ln(x, a * one, b * one)
        x = tf.nn.conv2d(image, I.P["embedding/kernel"], 16, "VALID") + I.P["embedding/bias"]
        x = tf.reshape(x, [1, 256, 768]) + I.P["pos_embedding"]
        for o in I.b:
            y = ln(x, *o["n0"])
            x = x + dense(attend(dense(y, *o["query"]), dense(y, *o["key"]), dense(y, *o["value"])), *o["out"])
            y = ln(x, *o["n1"])
            x = x + dense(gelu(dense(y, *o["Dense_0"])) * (o["s1"] * one), *o["Dense_1"])
        t = ln(x, *EN)
        o = I.m
        k = t * (o["sx"] * one)
        q = tf.constant(QQ)
        y = dense(attend(q, dense(k, *o["key"]), dense(k, *o["value"])), *o["out"])
        w = ln(y, *o["n0"])
        p = y + dense(gelu(dense(w, *o["Dense_0"])) * (o["s1"] * one), *o["Dense_1"])
        return dict(tokens=tf.reshape(tf.matmul(tf.reshape((t - PM * one) * (one / sp), [256, 768]), PV2), [1, 256, 384]), pool=tf.reshape(p, [1, 768]))


if __name__ == "__main__":
    m = M()
    d = "out/eyes_saved"
    tf.saved_model.save(m, d, signatures={"serving_default": m.go})
    c = tf.lite.TFLiteConverter.from_saved_model(d, signature_keys=["serving_default"])
    b = c.convert()
    open("out/eyes32.tflite", "wb").write(b)
    print("size", len(b) / 1e6)
