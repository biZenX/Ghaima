#!/usr/bin/env python3
"""Print the y of the top of the map image in a screenshot, or 900 when the frame holds no map.

A map is a wide, tall region: it spans most of the card's width and it is at least 420 px tall. The
chart is wide but its busy band is only about 80 px tall, which is what let it pass as a map before
and stopped the capture on the wrong card.
"""
import sys
import numpy as np
from PIL import Image

a = np.asarray(Image.open(sys.argv[1]).convert('RGB'), dtype=float)
g = a.mean(axis=2)
rows = g.std(axis=1)
idx = [i for i in range(120, a.shape[0]) if rows[i] > 35]
best, cur = (0, 0), None
for i in idx:
    if cur is None:
        cur = [i, i]
    elif i == cur[1] + 1:
        cur[1] = i
    else:
        if cur[1] - cur[0] > best[1] - best[0]:
            best = tuple(cur)
        cur = [i, i]
if cur and cur[1] - cur[0] > best[1] - best[0]:
    best = tuple(cur)
top, bottom = best
if bottom - top < 420:
    print(900)
    sys.exit(0)
band = g[top:bottom + 1]
cols = band.std(axis=0)
busy = [j for j in range(a.shape[1]) if cols[j] > 35]
if not busy or (busy[-1] - busy[0]) < 0.8 * a.shape[1]:
    print(900)
    sys.exit(0)
print(top)
