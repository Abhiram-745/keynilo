"""Real-ESRGAN general x4 (a small plain network) with numpy only. python sr.py in.png out.png"""
import io, pickle, sys, zipfile
import numpy as np
from PIL import Image
z = zipfile.ZipFile('/tmp/s/fr/dl/sr.pth'); root = z.namelist()[0].split('/')[0]
class Safe(pickle.Unpickler):
    def find_class(self, m, n):
        if (m, n) == ('collections', 'OrderedDict'):
            from collections import OrderedDict; return OrderedDict
        if n == '_rebuild_tensor_v2': return lambda st, off, size, stride, *a: np.lib.stride_tricks.as_strided(st[off:], size, [s * st.itemsize for s in stride]).copy()
        if n in ('FloatStorage', 'HalfStorage'): return n
        raise pickle.UnpicklingError(f'{m}.{n}')
    def persistent_load(self, pid): _, kind, key, *_ = pid; return np.frombuffer(z.read(f'{root}/data/{key}'), np.float32 if kind == 'FloatStorage' else np.float16)
d = Safe(io.BytesIO(z.read(f'{root}/data.pkl'))).load(); d = d.get('params', d); names = list(d)
W = [np.asarray(d[k], np.float32) for k in names]
def conv(x, w, b):
    h, l, c = x.shape; p = np.pad(x, ((1, 1), (1, 1), (0, 0))); out = np.empty((h, l, w.shape[0]), np.float32); m = w.transpose(2, 3, 1, 0).reshape(-1, w.shape[0])
    for y in range(0, h, 64):
        n = min(64, h - y); v = np.concatenate([p[y + i:y + i + n, j:j + l] for i in range(3) for j in range(3)], -1); out[y:y + n] = (v.reshape(-1, 9 * c) @ m).reshape(n, l, -1) + b
    return out
def big(rgb):
    x = f = rgb.astype(np.float32); i = 0
    while i < len(W):
        f = conv(f, W[i], W[i + 1]); i += 2
        if i < len(W) and W[i].ndim == 1: s = W[i]; f = np.where(f > 0, f, f * s); i += 1
    h, l, _ = f.shape; f = f.reshape(h, l, 3, 4, 4).transpose(0, 3, 1, 4, 2).reshape(h * 4, l * 4, 3); return np.clip(f + x.repeat(4, 0).repeat(4, 1), 0, 1)
if __name__ == '__main__':
    a = np.asarray(Image.open(sys.argv[1]).convert('RGB')) / 255.; Image.fromarray((big(a) * 255 + .5).astype(np.uint8)).save(sys.argv[2])
