"""Averages the weights of models that were trained from the same base. The average keeps more of what each is good at.

    python blend.py out-f16.gguf first.gguf second.gguf [...]     then shrink it: llama-quantize --allow-requantize out-f16.gguf out.gguf Q4_K_M

Needs numpy, and llama-quantize (see CMakeLists.txt) as LLAMA_QUANTIZE or on the PATH."""
import os
import subprocess
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parents[2] / "android/llama.cpp/gguf-py"))
from gguf import GGUFReader  # noqa: E402
from gguf.quants import dequantize  # noqa: E402


def main():
    if len(sys.argv) < 4:
        raise SystemExit(__doc__)
    out, *models = sys.argv[1:]
    # The first model in full size gives the file its shape. Then every weight in it is replaced.
    subprocess.run([os.environ.get("LLAMA_QUANTIZE", "llama-quantize"), "--allow-requantize", models[0], out, "F16"], check=True)
    parts = [{t.name: t for t in GGUFReader(m).tensors} for m in models]
    blend = GGUFReader(out, "r+")
    for t in blend.tensors:
        weights = [dequantize(p[t.name].data, p[t.name].tensor_type).astype(np.float32) for p in parts]
        t.data[...] = (sum(weights) / len(weights)).reshape(t.data.shape).astype(t.data.dtype)
    blend.data.flush()


if __name__ == "__main__":
    main()
