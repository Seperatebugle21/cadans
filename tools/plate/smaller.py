"""Stores the weights in 8 bits and calculates with whole numbers of 32 bits. small.py <in> <out>"""

import sys
from ai_edge_quantizer import quantizer, qtyping, recipe

q = quantizer.Quantizer(sys.argv[1])
C = qtyping
for n in (C.TFLOperationName.FULLY_CONNECTED,):
    q.update_quantization_recipe(
        regex=".*",
        operation_name=n,
        op_config=C.OpQuantizationConfig(
            weight_tensor_config=C.TensorQuantizationConfig(num_bits=8, symmetric=True, granularity=C.QuantGranularity.CHANNELWISE),
            compute_precision=C.ComputePrecision.FLOAT,
            explicit_dequantize=True,
        ),
    )
from ai_edge_quantizer import algorithm_manager as am

q.update_quantization_recipe(regex="PartitionedCall", operation_name=C.TFLOperationName.FULLY_CONNECTED, algorithm_key=am.AlgorithmName.NO_QUANTIZE)
r = q.quantize()
open(sys.argv[2], "wb").write(bytes(r.quantized_model))
print("small", len(r.quantized_model) / 1e6)
