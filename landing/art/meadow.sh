#!/usr/bin/env bash
# Pack the feature films rendered by 3d/meadow.py. Usage: bash art/meadow.sh frames/
set -eu
out=$(cd "$(dirname "$0")/../img/cards" && pwd)
cd "$1"
for set in park cottages grove; do
  magick "$set-0.png" -quality 89 "$out/$set.webp"
done
magick montage signal-{0..11}.png -tile 4x3 -geometry +0+0 -background none -quality 88 "$out/turn.webp"
magick montage chime-{0..15}.png -tile 4x4 -geometry +0+0 -background none -quality 88 "$out/ring.webp"
magick montage lock-{0..17}.png -tile 6x3 -geometry +0+0 -background none -quality 86 "$out/latch.webp"
