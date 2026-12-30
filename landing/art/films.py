"""Turns the takes of art/3d/films.py, lock.py and flight.py into the films on the feature cards, img/cards/: python art/films.py folder/ [name ...]
   Each film is a small mp4 on the wall of its card (the page fades its upper edge into the card) and a still picture without a wall, shown until it plays."""
import subprocess, sys, tempfile
from pathlib import Path
from PIL import Image
SRC, OUT = Path(sys.argv[1]), Path(__file__).parent.parent / 'img' / 'cards'; asked = sys.argv[2:]
load = lambda name: Image.open(SRC / f'{name}.png').convert('RGBA')
# name: takes, takes a second, size, the card's wall and how high the card is for one wide, the take for the still picture
FILMS = {'dog': (90, 15, 860, 'yellow', 1.517, 58), 'houses': (96, 15, 860, 'pink', 1.517, 45), 'lock': (96, 15, 1160, 'lilac', .5, 62), 'plane': (96, 24, 1000, 'forest', .602, 8)}
for name, (count, fps, wide, wall, tall, still) in FILMS.items():
    if asked and name not in asked: continue
    first = load(f'{name}-0'); size = wide, round(wide * first.height / first.width / 2) * 2
    back = Image.open(OUT.parent / 'clay' / f'field-{wall}.webp').convert('RGB'); k = max(wide / back.width, wide * tall / back.height); back = back.resize((round(back.width * k), round(back.height * k)), Image.LANCZOS)
    low = (back.height + wide * tall) / 2; left = (back.width - wide) // 2; back = back.crop((left, round(low) - size[1], left + wide, round(low))).convert('RGBA')
    with tempfile.TemporaryDirectory() as box:
        for i in range(count): a = back.copy(); a.alpha_composite(load(f'{name}-{i}').resize(size, Image.LANCZOS)); a.convert('RGB').save(f'{box}/{i:03}.png', compress_level=1)
        subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-framerate', str(fps), '-i', f'{box}/%03d.png', '-vf', 'scale=out_color_matrix=bt709:out_range=tv,format=yuv420p', '-c:v', 'libx264', '-preset', 'veryslow', '-crf', '27' if name == 'plane' else '23', '-g', str(count),
                        '-colorspace', 'bt709', '-color_primaries', 'bt709', '-color_trc', 'bt709', '-movflags', '+faststart', '-an', str(OUT / f'{name}.mp4')], check=True)
    load(f'{name}-{still}').resize(size, Image.LANCZOS).save(OUT / f'{name}.webp', quality=80, method=6, alpha_quality=88); print(name, size, (OUT / f'{name}.mp4').stat().st_size // 1024, 'KB film', (OUT / f'{name}.webp').stat().st_size // 1024, 'KB still')
if not asked or 'clock' in asked:
    n = 320; sheet = Image.new('RGBA', (n * 8, n * 8))
    for i in range(64): sheet.paste(load(f'clock-{i}').resize((n, n), Image.LANCZOS), (i % 8 * n, i // 8 * n))
    sheet.save(OUT / 'clock.webp', quality=78, method=6, alpha_quality=88); print('clock', (OUT / 'clock.webp').stat().st_size // 1024, 'KB')
if not asked or 'bluehills' in asked: load('bluehills-0').save(OUT / 'bluehills.webp', quality=82, method=6, alpha_quality=88)
