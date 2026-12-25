import os

os.environ["TF_CPP_MIN_LOG_LEVEL"] = "3"
import tensorflow as tf, openvino as ov, vit

V = vit.Image()


class M(tf.Module):
    @tf.function(input_signature=[tf.TensorSpec([None, 256, 256, 3], name="x")])
    def go(self, x):
        k = V.tokens(x)
        return {"tokens": k, "pool": V.pool(k)}


m = M()
tf.saved_model.save(m, "w/saved", signatures={"serving_default": m.go})
o = ov.convert_model("w/saved")
print(o.outputs)
ov.save_model(o, "w/vit.xml", compress_to_fp16=False)
