#!/usr/bin/env python3
"""Print the y of the top of the map image in a screenshot, so the layer chips above it can be tapped."""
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
print(best[0] if best[1] - best[0] > 80 else 900)
