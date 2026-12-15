#!/usr/bin/env python3
"""One round's comparison: a numbered list of differences, per screen, between the Arabic and the
English capture of the same state. Arabic and English draw the same map and the same cards; only the
words differ, so the image content of a map region must match and the card geometry must match.

Usage: compare.py <round-dir>   (prints a numbered list; exit 1 when anything differs)
"""
import sys, os, glob
import numpy as np
from PIL import Image

TOL_CONTENT = 6.0      # mean abs difference allowed inside a map region, 0..255
TOL_CORR = 0.97        # correlation required inside a map region


def load(p):
    return np.asarray(Image.open(p).convert('RGB'), dtype=float)


def map_region(a):
    """The largest photo-like band: rows whose pixel variance across the width is high."""
    g = a.mean(axis=2)
    rows = g.std(axis=1)
    idx = [i for i in range(120, min(2200, a.shape[0])) if rows[i] > 35]
    if not idx:
        return None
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
    t, b = best
    if b - t < 80:
        return None
    cols = g[t:b + 1].std(axis=0)
    cx = [j for j in range(a.shape[1]) if cols[j] > 35]
    if not cx:
        return None
    return (cx[0], t, cx[-1], b)


def best_align(a, ra, b, rb, span=160):
    """Compare two map regions, searching a small vertical/horizontal offset for the best match."""
    h = min(ra[3] - ra[1], rb[3] - rb[1], 500)
    w = min(ra[2] - ra[0], rb[2] - rb[0], 1000)
    best = None
    for dy in range(-span, span + 1, 4):
        for dx in range(-40, 41, 8):
            ya, yb = ra[1] + dy, rb[1]
            xa, xb = ra[0] + dx, rb[0]
            if ya < 0 or yb < 0 or xa < 0 or xb < 0:
                continue
            A = a[ya:ya + h, xa:xa + w]
            B = b[yb:yb + h, xb:xb + w]
            if A.shape != B.shape or A.size == 0:
                continue
            d = float(np.abs(A - B).mean())
            if best is None or d < best[0]:
                best = (d, dx, dy)
    if best is None:
        return None
    d, dx, dy = best
    A = a[ra[1] + dy:ra[1] + dy + h, ra[0] + dx:ra[0] + dx + w]
    B = b[rb[1]:rb[1] + h, rb[0]:rb[0] + w]
    c = float(np.corrcoef(A.ravel(), B.ravel())[0, 1]) if A.std() > 1 and B.std() > 1 else 0.0
    return d, c, dx, dy


def main():
    d = sys.argv[1]
    files = sorted(glob.glob(os.path.join(d, 'map-card-*.png'))) + sorted(glob.glob(os.path.join(d, 'map-full-*.png')))
    cases = {}
    for f in files:
        parts = os.path.basename(f)[:-4].split('-')  # map-<kind>-<lang>-<layer>
        if len(parts) < 4:
            continue
        kind, lang, layer = parts[1], parts[2], '-'.join(parts[3:])
        cases.setdefault((kind, layer), {})[lang] = f
    n = 0
    bad = 0
    for (kind, layer), pair in sorted(cases.items()):
        n += 1
        if 'ar' not in pair or 'en' not in pair:
            bad += 1
            print(f'{n}. {kind} {layer}: only one language captured ({",".join(sorted(pair))})')
            continue
        a, b = load(pair['ar']), load(pair['en'])
        ra, rb = map_region(a), map_region(b)
        if not ra or not rb:
            bad += 1
            print(f'{n}. {kind} {layer}: no map region found (ar={ra} en={rb})')
            continue
        r = best_align(a, ra, b, rb)
        if r is None:
            bad += 1
            print(f'{n}. {kind} {layer}: regions could not be aligned')
            continue
        diff, corr, dx, dy = r
        ok = diff <= TOL_CONTENT and corr >= TOL_CORR
        if not ok:
            bad += 1
        print(f'{n}. {kind} {layer}: mean diff {diff:.2f}, correlation {corr:.4f}, offset ({dx},{dy}) '
              f'{"OK" if ok else "DIFFERS"}')
    print(f'--- {n} cases, {bad} differ')
    sys.exit(1 if bad else 0)


if __name__ == '__main__':
    main()
