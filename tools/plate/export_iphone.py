"""Both models for the iPhone, with 32 bits as on Android. With 16 bits the amounts were wrong on some of them. python export_iphone.py eyes|food"""

import os, sys, shutil

os.environ["TF_CPP_MIN_LOG_LEVEL"] = "3"
import numpy as np, coremltools as ct, coremltools.optimize.coreml as co

kind = sys.argv[1]
name = {"eyes": "PlateEyes", "food": "PlateFood"}[kind]
# TensorFlow gives them in the order of the alphabet.
OUT = {"eyes": ["pool", "tokens"], "food": ["food", "here", "mass", "middle", "present", "rich", "weight"]}[kind]
inp = (
    [ct.TensorType(name="image", shape=(1, 256, 256, 3), dtype=np.float32)]
    if kind == "eyes"
    else [ct.TensorType(name="tokens", shape=(1, 256, 384), dtype=np.float32), ct.TensorType(name="pool", shape=(1, 768), dtype=np.float32)]
)
m = ct.convert(
    {"eyes": "out/eyes_ios", "food": "out/food_core"}[kind],
    source="tensorflow",
    convert_to="mlprogram",
    minimum_deployment_target=ct.target.iOS17,
    compute_precision=ct.precision.FLOAT32,
    inputs=inp,
    outputs=[ct.TensorType(name="Identity" + (f"_{n}" if n else ""), dtype=np.float32) for n in range(len(OUT))],
)
spec = m.get_spec()
for n, o in enumerate(OUT):
    ct.utils.rename_feature(spec, "Identity" + (f"_{n}" if n else ""), o)
m = ct.models.MLModel(spec, weights_dir=m.weights_dir, skip_model_load=True)
if kind == "eyes":
    m = co.linear_quantize_weights(
        m,
        co.OptimizationConfig(
            global_config=co.OpLinearQuantizerConfig(mode="linear_symmetric", dtype="int8", granularity="per_channel", weight_threshold=4096)
        ),
    )
print(
    [(o.name, list(o.type.multiArrayType.shape), o.type.multiArrayType.dataType) for o in m.get_spec().description.output],
    [(i.name, list(i.type.multiArrayType.shape)) for i in m.get_spec().description.input],
)
p = f"out/{name}.mlpackage"
shutil.rmtree(p, ignore_errors=True)
m.save(p)
print("size", sum(os.path.getsize(os.path.join(d, f)) for d, _, g in os.walk(p) for f in g) / 1e6)
