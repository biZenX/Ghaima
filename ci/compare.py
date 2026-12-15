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


# The frames are the same size in both languages and the map sits at the same place, so the band is
# taken at a fixed place instead of being hunted for by variance. The bands also cut the strips where
# the two languages legitimately differ: the reading and the legend chip sit over the top of the card
# map, and the full-screen map carries the exit control at its top. Comparing words against words is
# how a difference list ends up full of things that are not differences.
CARD_BAND = (0, 360, 1080, 890)
FULL_BAND = (0, 240, 1080, 1980)


def band(a, kind):
    x1, y1, x2, y2 = CARD_BAND if kind == 'card' else FULL_BAND
    x2 = min(x2, a.shape[1])
    y2 = min(y2, a.shape[0])
    return a[y1:y2, x1:x2]


def best_offset(A, B, span=40, step=2):
    """The scroll position differs a little between captures; find the vertical offset that matches."""
    best = None
    h = A.shape[0] - 2 * span
    for dy in range(-span, span + 1, step):
        a = A[span + dy:span + dy + h]
        b = B[span:span + h]
        if a.shape != b.shape or a.size == 0:
            continue
        d = float(np.abs(a - b).mean())
        if best is None or d < best[0]:
            best = (d, dy)
    if best is None:
        return None
    d, dy = best
    a = A[span + dy:span + dy + h]
    b = B[span:span + h]
    c = float(np.corrcoef(a.ravel(), b.ravel())[0, 1]) if a.std() > 1 and b.std() > 1 else 0.0
    return d, c, dy


UPSTREAM_NAMES = {
    'CLOUDS': ('Clouds', 'السحب'),
    'RAIN': ('Rain', 'الأمطار'),
    'SATELLITE': ('Satellite', 'الأقمار'),
    'TEMPERATURE': ('Temperature', 'الحرارة'),
    'WIND': ('Wind', 'الرياح'),
}


def cross(our_dir, up_dir):
    """Our frame beside upstream's own, same layer. The two apps place the card differently on the
    screen, so the upstream frame is searched over a wide vertical range for the best match; a low
    score here means the two cards do not line up, which is itself an answer worth printing."""
    n = 0
    bad = 0
    for layer, names in sorted(UPSTREAM_NAMES.items()):
        ours = os.path.join(our_dir, f'map-card-en-{layer}.png')
        theirs = None
        for name in names:
            candidate = os.path.join(up_dir, f'upstream-card-{name}.png')
            if os.path.exists(candidate):
                theirs = candidate
                break
        n += 1
        if not os.path.exists(ours) or theirs is None:
            bad += 1
            print(f'{n}. {layer}: missing frame (ours={os.path.exists(ours)}, upstream={theirs is not None})')
            continue
        A = band(load(ours), 'card')
        B = load(theirs)
        best = None
        for y in range(150, B.shape[0] - A.shape[0] - 150, 4):
            b = B[y:y + A.shape[0], 0:min(A.shape[1], B.shape[1])]
            a = A[:, 0:b.shape[1]]
            if a.shape != b.shape:
                continue
            d = float(np.abs(a - b).mean())
            if best is None or d < best[0]:
                best = (d, y)
        if best is None:
            bad += 1
            print(f'{n}. {layer}: no place in the upstream frame matched the band')
            continue
        d, y = best
        a = A[:, 0:min(A.shape[1], B.shape[1])]
        b = B[y:y + A.shape[0], 0:a.shape[1]]
        c = float(np.corrcoef(a.ravel(), b.ravel())[0, 1]) if a.std() > 1 and b.std() > 1 else 0.0
        ok = d <= TOL_CONTENT and c >= TOL_CORR
        if not ok:
            bad += 1
        print(f'{n}. {layer}: {"matches" if ok else "DIFFERS"} (mean diff {d:.2f}/255, '
              f'correlation {c:.4f}, upstream band at y={y})')
    print(f'--- {n} cases, {bad} differ, {n - bad} matching')
    sys.exit(1 if bad else 0)


def main():
    if len(sys.argv) > 3 and sys.argv[1] == '--cross':
        cross(sys.argv[2], sys.argv[3])
        return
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
        A = band(load(pair['ar']), kind)
        B = band(load(pair['en']), kind)
        r = best_offset(A, B)
        if r is None:
            bad += 1
            print(f'{n}. {kind} {layer}: bands could not be aligned')
            continue
        diff, corr, dy = r
        ok = diff <= TOL_CONTENT and corr >= TOL_CORR
        if not ok:
            bad += 1
        # The scroll position is not identical between the two captures, so the band is aligned
        # before it is measured and the offset is reported rather than counted as a difference.
        print(f'{n}. {kind} {layer}: {"clean" if ok else "DIFFERS"} '
              f'(mean diff {diff:.2f}/255, correlation {corr:.4f}, scroll offset y={dy:+d}, '
              f'allowed diff <= {TOL_CONTENT}, correlation >= {TOL_CORR})')
    print(f'--- {n} cases, {bad} differ, {n - bad} clean')
    sys.exit(1 if bad else 0)


if __name__ == '__main__':
    main()
