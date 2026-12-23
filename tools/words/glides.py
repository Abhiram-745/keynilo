#!/usr/bin/env python3
"""Turns recordings of real glides into the short lines that GlideTest reads.

    python3 glides.py dev.jsonl swipe-2/swipe2.jsonl > glides.txt
    cd ../../android && ./gradlew :app:testDebugUnitTest --tests '*GlideTest' -Dsafety.glides=/path/glides.txt -i

The recordings are from volunteers at swipe.futo.org (MIT licence): https://huggingface.co/datasets/futo-org/swipe.futo.org
They are only for tuning and testing. Nothing of them is in the app, apart from the weights in Glide.kt.

One glide a line, with tabs between: the word, the word before it (a "." at the start of a sentence), how high a row of keys is, and the
points as x,y. The unit is a hundredth of the width of a key, and 0,0 is the top left corner of the letters.
"""
import json
import re
import sys


def letters(word):
    return re.sub(r"^[^A-Za-z]+|[^A-Za-z]+$", '', word.replace('’', "'"))


def pack(line):
    d = json.loads(line)
    points, words, at = d['data'], d['sentence'].split(' '), d['word_idx']
    word = letters(d['word'])
    # "distance" says how far the path is from the word. Beyond this it was mostly another word, or a slip.
    if d['distance'] > 110 or len(points) < 4 or not d['orientation'].startswith('portrait') or at >= len(words):
        return None
    if not re.fullmatch(r"[A-Za-z']+", word) or len(set(word.lower().replace("'", ''))) < 2:
        return None
    before = '.' if at == 0 or words[at - 1][-1:] in '.!?' else letters(words[at - 1]).lower() or '-'
    high = 1000 * d['canvas_height'] / d['canvas_width']
    path = []
    for p in points:
        spot = '%d,%d' % (round(p['x'] * 1000), round(p['y'] * high))
        if not path or path[-1] != spot:
            path.append(spot)
    return '\t'.join([word, before, '%d' % round(high / 3), ' '.join(path)]) if len(path) > 3 else None


if __name__ == '__main__':
    for name in sys.argv[1:]:
        with open(name, encoding='utf-8') as f:
            for one in filter(None, map(pack, f)):
                print(one)
