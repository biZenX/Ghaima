"""Measure the hero reading in a frame: cap height and stroke ratio.

The location chip, the condition word and the cards all carry bright pixels, so a plain
threshold over a band picks them up and silently inflates the cap height (that is how the
first two rounds of numbers went wrong). This finds the digit band from the row profile
instead: rows whose bright pixel count is above 4% of the frame width, grouped, and the
tallest contiguous group that is at least 8% of the frame height is the reading.
"""
import sys

import numpy as np
from PIL import Image


def hero(path, thr=200):
    a = np.asarray(Image.open(path).convert("L")).astype(int)
    h, w = a.shape
    m = a > thr
    rows = np.where(m.sum(1) >= w * 0.04)[0]
    if not len(rows):
        return None
    groups = []
    start = prev = rows[0]
    for y in rows[1:]:
        if y - prev > 6:
            groups.append((start, prev))
            start = y
        prev = y
    groups.append((start, prev))
    # The reading is the tallest band that is still a band, not the whole screen.
    cand = [g for g in groups if (g[1] - g[0]) >= h * 0.06]
    if not cand:
        return None
    g = max(cand, key=lambda g: g[1] - g[0])
    band = m[g[0]:g[1] + 1]
    runs = []
    for r in band:
        c = 0
        for v in r:
            if v:
                c += 1
            elif c:
                runs.append(c)
                c = 0
        if c:
            runs.append(c)
    runs = [r for r in runs if r >= 2]
    cap = g[1] - g[0] + 1
    stroke = float(np.median(runs)) if runs else 0.0
    return {
        "path": path,
        "frame": f"{w}x{h}",
        "top": int(g[0]),
        "cap": int(cap),
        "cap884": round(cap * 884 / w),
        "stroke": stroke,
        "ratio": round(stroke / cap, 3),
        "bands": len(groups),
    }


if __name__ == "__main__":
    for p in sys.argv[1:]:
        print(hero(p))
