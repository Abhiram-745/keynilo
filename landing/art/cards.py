"""Turns the takes that art/3d/cards.py renders into the cards' pictures in img/cards/: python art/cards.py folder/"""
import sys
from pathlib import Path
from PIL import Image
SRC, OUT = Path(sys.argv[1]), Path(__file__).parent.parent / 'img' / 'cards'; OUT.mkdir(exist_ok=True)
load = lambda name: Image.open(SRC / f'{name}.png').convert('RGBA')
def save(name, a, q):
    a.save(OUT / f'{name}.webp', quality=q, method=6, alpha_quality=88); print(name, a.size, (OUT / f'{name}.webp').stat().st_size // 1024, 'KB')
COLS = 4
for name, first, count, width in (('post', 23, 26, 640), ('houses', 8, 24, 640), ('diary', 13, 28, 1000)):
    a = load(f'{name}-{first}'); save(f'{name}-still', a, 82); size = width, round(width * a.height / a.width)
    sheet = Image.new('RGBA', (size[0] * COLS, size[1] * -(-count // COLS)))
    for i in range(count): sheet.paste(load(f'{name}-{i}').resize(size, Image.LANCZOS), (i % COLS * size[0], i // COLS * size[1]))
    save(name, sheet, 68)
save('phone', load('phone-0'), 86); s = load('slab-0'); save('slab', s.crop(s.getbbox()), 80)
m = load('marks-0'); w = m.width // 3
for i, name in enumerate(('', 'spark-cream', 'spark-yellow')):
    if not name: continue
    p = m.crop((i * w, 0, (i + 1) * w, m.height)); save(name, p.crop(p.getbbox()), 86)
