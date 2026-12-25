"""SigLIP 2 B/16 at 256 pixels, written out in plain TensorFlow, so that it can be converted for both phones."""

import numpy as np, tensorflow as tf

W = "w/siglip2_b16_256.npz"


def load(part):
    z = np.load(f"w/{part}.npz")
    return {k: z[k] for k in z.files}


def ln(x, s, b):
    m = tf.reduce_mean(x, -1, keepdims=True)
    v = tf.reduce_mean(tf.math.squared_difference(x, m), -1, keepdims=True)
    return (x - m) * tf.math.rsqrt(v + 1e-6) * s + b


def gelu(x):
    return tf.nn.gelu(x, approximate=True)


def attend(q, k, v, h=12):
    d = q.shape[-1] // h
    f = lambda t: tf.transpose(tf.reshape(t, [-1, t.shape[1], h, d]), [0, 2, 1, 3])
    q, k, v = f(q), f(k), f(v)
    a = tf.nn.softmax(tf.matmul(q, k, transpose_b=True) * (d**-0.5), -1)
    r = tf.transpose(tf.matmul(a, v), [0, 2, 1, 3])
    return tf.reshape(r, [-1, r.shape[1], h * d])


def dense(x, k, b):
    return tf.linalg.matmul(x, k) + b if len(x.shape) == 2 else tf.reshape(tf.matmul(tf.reshape(x, [-1, x.shape[-1]]), k), [-1, x.shape[1], k.shape[1]]) + b


def flat(P, pre, i=None):
    g = lambda n: P[pre + n] if i is None else P[pre + n][i]
    o = {}
    for n in ("query", "key", "value"):
        o[n] = (g(f"MultiHeadDotProductAttention_0/{n}/kernel").reshape(768, 768), g(f"MultiHeadDotProductAttention_0/{n}/bias").reshape(768))
    o["out"] = (g("MultiHeadDotProductAttention_0/out/kernel").reshape(768, 768), g("MultiHeadDotProductAttention_0/out/bias"))
    for n in ("Dense_0", "Dense_1"):
        o[n] = (g(f"MlpBlock_0/{n}/kernel"), g(f"MlpBlock_0/{n}/bias"))
    o["n0"] = (g("LayerNorm_0/scale"), g("LayerNorm_0/bias"))
    if pre + "LayerNorm_1/scale" in P:
        o["n1"] = (g("LayerNorm_1/scale"), g("LayerNorm_1/bias"))
    return o


def block(x, o):
    y = ln(x, *o["n0"])
    x = x + dense(attend(dense(y, *o["query"]), dense(y, *o["key"]), dense(y, *o["value"])), *o["out"])
    y = ln(x, *o["n1"])
    return x + dense(gelu(dense(y, *o["Dense_0"])), *o["Dense_1"])


class Image:
    def __init__(s, P=None, layers=12):
        P = P or load("img")
        s.P = P
        s.b = [flat(P, "Transformer/encoderblock/", i) for i in range(layers)]
        s.m = flat(P, "MAPHead_0/")

    def tokens(s, x):
        """x: pictures from -1 to 1, 256 by 256. The 256 places of 16 pixels, each with 768 numbers."""
        x = tf.nn.conv2d(x, s.P["embedding/kernel"], 16, "VALID") + s.P["embedding/bias"]
        x = tf.reshape(x, [-1, 256, 768]) + s.P["pos_embedding"]
        for o in s.b:
            x = block(x, o)
        return ln(x, s.P["Transformer/encoder_norm/scale"], s.P["Transformer/encoder_norm/bias"])

    def pool(s, x):
        o = s.m
        q = tf.tile(tf.constant(s.P["MAPHead_0/probe"]), [tf.shape(x)[0], 1, 1])
        y = dense(attend(dense(q, *o["query"]), dense(x, *o["key"]), dense(x, *o["value"])), *o["out"])
        z = ln(y, *o["n0"])
        return (y + dense(gelu(dense(z, *o["Dense_0"])), *o["Dense_1"]))[:, 0]


class Text:
    def __init__(s):
        import sentencepiece as sp

        P = load("txt")
        s.P = P
        s.e = np.load("w/embed.npy", mmap_mode="r")
        s.b = [flat(P, "Encoder_0/encoderblock/", i) for i in range(12)]
        s.t = sp.SentencePieceProcessor(model_file="w/gemma_tokenizer.model")
        s.run = tf.function(s.go, input_signature=[tf.TensorSpec([None, 64, 768], tf.float32)])

    def go(s, x):
        x = x + s.P["pos_embedding"]
        for o in s.b:
            x = block(x, o)
        x = ln(x, s.P["Encoder_0/encoder_norm/scale"], s.P["Encoder_0/encoder_norm/bias"])
        return dense(x[:, -1], s.P["head/kernel"], s.P["head/bias"])

    def __call__(s, texts, bs=64):
        ids = []
        for t in texts:
            i = s.t.encode(t.lower())[:63] + [1]
            ids.append(i + [0] * (64 - len(i)))
        ids = np.array(ids, np.int32)
        r = np.concatenate([s.run(tf.constant(s.e[ids[k : k + bs]].astype(np.float32))).numpy() for k in range(0, len(ids), bs)])
        return r / np.linalg.norm(r, axis=1, keepdims=True)


def picture(im):
    from PIL import Image as I

    return np.asarray(im.convert("RGB").resize((256, 256), I.BILINEAR, reducing_gap=None), np.float32) / 127.5 - 1
