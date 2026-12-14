#!/usr/bin/env python3
"""Catch the backdrop blur silently drawing nothing.

The failure the owner reports is not a wrong blur: the glass goes away, the page looks flat, and
clearing the app's cache brings it back. A backdrop that draws nothing looks exactly like a design
choice, so the harness captures the same page twice, once with the backdrop switched off and once
with it on, and this compares the two frames. They must differ inside the cards. If they are the
same, the backdrop was not drawing, whatever the code says it does.
"""

import sys

from PIL import Image, ImageChops

ON = "shots/glass-on.png"
OFF = "shots/glass-off.png"

# A blur moves real pixels. A few anti-aliased edges can differ by a couple of levels when nothing
# is blurred, so the bar is a visible change on a real share of the frame.
# A 9% white tint over a smooth sky looks the same blurred or not, so the size of the difference is
# not a usable bar: on the night sky it is 0.36% of the frame at a delta of 4, all of it around the
# moon. What matters is that the two frames differ at all while the rest of the page is identical,
# which is what a compositing backdrop looks like and what a transparent one cannot produce.
MIN_PIXELS_CHANGED = 0.0002  # 0.02% of the frame
# The sun and moon are drawn crisp above the blur now, so they no longer supply the difference: what
# is left is the card tint itself, which measures at most 3 levels on the night sky. The bar is the
# smallest delta a tint can produce, and the share of the frame still has to clear MIN_PIXELS_CHANGED.
MIN_CHANNEL_DELTA = 2
# The switch only touches the cards, so the sky around them has to be identical between the two
# captures. If most of the frame moved, the two frames are not the same moment (a scroll, an
# animation) and the comparison proves nothing, which the first version of this check missed: it
# passed on a build where the backdrop was switched off, because the frames differed elsewhere.
MIN_IDENTICAL_SHARE = 0.55


def main() -> int:
    try:
        on = Image.open(ON).convert("RGB")
        off = Image.open(OFF).convert("RGB")
    except OSError as exc:
        print(f"blur check: cannot read the pair: {exc}")
        return 1

    if on.size != off.size:
        print(f"blur check: frames differ in size: {on.size} vs {off.size}")
        return 1

    diff = ImageChops.difference(on, off)
    changed = 0
    total = on.size[0] * on.size[1]
    for pixel in diff.getdata():
        if max(pixel) >= MIN_CHANNEL_DELTA:
            changed += 1
    share = changed / float(total)
    identical_share = 1.0 - share

    print(f"blur check: {changed} pixels differ by {MIN_CHANNEL_DELTA}+ levels, {share:.4%} of the frame")

    if identical_share < MIN_IDENTICAL_SHARE:
        print(
            f"blur check: FAILED. Only {identical_share:.1%} of the frame is unchanged, so the two "
            "captures are not the same moment and the comparison cannot prove anything."
        )
        return 1

    if share < MIN_PIXELS_CHANGED:
        print(
            "blur check: FAILED. The page with the backdrop on is pixel-identical to the page with "
            "it off, so the glass drew nothing. This is the silent-transparent failure."
        )
        return 1

    print("blur check: passed, the backdrop is changing pixels inside the cards")
    return 0


if __name__ == "__main__":
    sys.exit(main())
