"""Counts a converted Core ML model after on this computer, step by step, with the 16 bits that the file asks for. python check_iphone.py"""

import os

CADANS = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
import os

os.environ["TF_CPP_MIN_LOG_LEVEL"] = "3"
import numpy as np, coremltools as ct
from coremltools.converters.mil.frontend.milproto.load import load
from scipy.special import erf, softmax


def program(n):
    p = f"out/{n}.mlpackage"
    m = ct.models.MLModel(p, skip_model_load=True)
    return load(m.get_spec(), m.get_spec().specificationVersion, m.weights_dir)


def run(P, feed, wide=False, trace=None):
    f = list(P.functions.values())[0]
    V = {}
    for k, v in f.inputs.items():
        V[v.name] = np.asarray(feed[k], np.float32)
    F = lambda x: x.astype(np.float32) if wide and x.dtype == np.float16 else x

    def get(x):
        if x is None:
            return None
        if isinstance(x, (list, tuple)):
            return [get(y) for y in x]
        if x.name in V:
            return V[x.name]
        return F(np.asarray(x.val))

    for o in f.operations:
        t = o.op_type
        if t == "const":
            continue
        g = lambda n: get(o.inputs[n]) if n in o.inputs and o.inputs[n] is not None else None
        W = lambda x: x.astype(np.float32)  # counted wide inside one step, rounded at the end of it
        x = g("x")
        if t == "constexpr_affine_dequantize":
            q, s, z = [np.asarray(o.inputs[n].val if hasattr(o.inputs[n], "val") else o.inputs[n]) for n in ("quantized_data", "scale", "zero_point")]
            ax = int(o.inputs["axis"].val)
            sh = [1] * q.ndim
            sh[ax] = -1
            r = (q.astype(np.float32) - (z.astype(np.float32).reshape(sh) if z.ndim else z)) * (s.astype(np.float32).reshape(sh) if s.ndim else s)
            dt = np.float16
        elif t == "cast":
            d = str(g("dtype"))
            r = x.astype({"fp16": np.float16, "fp32": np.float32, "int32": np.int32, "bool": bool}[d])
            r = F(r)
            V[o.outputs[0].name] = r
            continue
        elif t in ("add", "mul", "sub", "maximum", "minimum"):
            y = g("y")
            r = dict(add=np.add, mul=np.multiply, sub=np.subtract, maximum=np.maximum, minimum=np.minimum)[t](W(x), W(y))
        elif t == "square":
            r = W(x) ** 2
        elif t == "pow":
            r = W(x) ** W(g("y"))
        elif t == "not_equal":
            r = x != g("y")
        elif t == "select":
            r = np.where(g("cond"), g("a"), g("b"))
        elif t == "reshape":
            r = x.reshape(tuple(int(i) for i in g("shape")))
        elif t == "expand_dims":
            r = np.expand_dims(x, tuple(int(i) for i in np.atleast_1d(g("axes"))))
        elif t == "transpose":
            r = np.transpose(x, tuple(int(i) for i in g("perm")))
        elif t == "linear":
            r = W(x) @ W(g("weight")).T + (W(g("bias")) if g("bias") is not None else 0)
        elif t == "matmul":
            y = W(g("y"))
            a = W(x)
            a = a.swapaxes(-1, -2) if g("transpose_x") else a
            y = y.swapaxes(-1, -2) if g("transpose_y") else y
            r = a @ y
        elif t in ("reduce_mean", "reduce_sum", "reduce_max"):
            r = dict(reduce_mean=np.mean, reduce_sum=np.sum, reduce_max=np.max)[t](
                W(x), axis=tuple(int(i) for i in np.atleast_1d(g("axes"))), keepdims=bool(g("keep_dims"))
            )
        elif t == "rsqrt":
            r = 1 / np.sqrt(W(x) + float(g("epsilon")))
        elif t == "softmax":
            r = softmax(W(x), axis=int(g("axis")))
        elif t == "gelu":
            w = W(x)
            r = 0.5 * w * (1 + (erf(w / np.sqrt(2)) if str(g("mode")) == "EXACT" else np.tanh(np.sqrt(2 / np.pi) * (w + 0.044715 * w**3))))
        elif t == "tanh":
            r = np.tanh(W(x))
        elif t == "softplus":
            r = np.logaddexp(0, W(x))
        elif t == "exp":
            r = np.exp(W(x))
        elif t == "log":
            r = np.log(W(x) + float(g("epsilon")))
        elif t == "slice_by_index":
            b, e, s, bm, em, sm = [g(n) for n in ("begin", "end", "stride", "begin_mask", "end_mask", "squeeze_mask")]
            ix = []
            for i in range(x.ndim):
                if sm is not None and sm[i]:
                    ix.append(int(b[i]))
                    continue
                ix.append(
                    slice(None if bm is not None and bm[i] else int(b[i]), None if em is not None and em[i] else int(e[i]), int(s[i]) if s is not None else 1)
                )
            r = x[tuple(ix)]
        elif t == "topk":
            ax = int(g("axis"))
            k = int(g("k"))
            a = -x if not g("ascending") else x
            i = np.argsort(a, axis=ax, kind="stable").take(range(k), axis=ax)
            V[o.outputs[0].name] = np.take_along_axis(x, i, ax)
            V[o.outputs[1].name] = i.astype(np.int32)
            continue
        elif t == "conv":
            w = W(g("weight"))
            s = int(g("strides")[0])
            n, c, h, l = x.shape
            assert str(g("pad_type")) == "valid"
            a = W(x).reshape(n, c, h // s, s, l // s, s).transpose(0, 2, 4, 1, 3, 5).reshape(n, h // s, l // s, -1)
            r = (a @ w.reshape(w.shape[0], -1).T).transpose(0, 3, 1, 2)
            r = r + W(g("bias")).reshape(1, -1, 1, 1) if g("bias") is not None else r
        elif t == "layer_norm":
            a = tuple(int(i) for i in np.atleast_1d(g("axes")))
            w = W(x)
            q = w - w.mean(a, keepdims=True)
            r = q / np.sqrt((q**2).mean(a, keepdims=True) + float(g("epsilon")))
            r = r * (W(g("gamma")) if g("gamma") is not None else 1) + (W(g("beta")) if g("beta") is not None else 0)
        else:
            raise Exception(t)
        out = o.outputs[0]
        k = out.dtype.__name__ if hasattr(out.dtype, "__name__") else str(out.dtype)
        if "fp16" in k and not wide:
            r = np.asarray(r).astype(np.float16)
        elif "fp" in k:
            r = np.asarray(r).astype(np.float32)
        if trace is not None and np.asarray(r).dtype.kind == "f":
            bad = ~np.isfinite(r)
            if bad.any():
                trace.append((t, out.name, int(bad.sum())))
        V[out.name] = np.asarray(r)
    return {x.name: V[x.name] for x in f.outputs}


if __name__ == "__main__":
    import cv2

    E = program("PlateEyes")
    D = program("PlateFood")
    im = cv2.imread(CADANS + "/androidApp/src/androidTest/assets/plate.jpg")[:, :, ::-1]
    x = (cv2.resize(im, (256, 256), interpolation=cv2.INTER_AREA).astype(np.float32) / 127.5 - 1)[None]
    z = lambda a: "%.3f" % np.linalg.norm(a.astype(np.float64))
    R = {}
    for w in (True, False):
        T = []
        s = run(E, {"image": x}, w, T)
        d = run(D, {"tokens": s["tokens"], "pool": s["pool"]}, w, T)
        R[w] = {**s, **d}
        print("32 bits" if w else "16 bits", "pixels", z(x), *[f"{k} {z(v)}" for k, v in {**s, **d}.items()], "broken", T[:5], flush=True)
    np.savez("out/mil.npz", **{f"{k}{int(w)}": v for w in R for k, v in R[w].items()})
