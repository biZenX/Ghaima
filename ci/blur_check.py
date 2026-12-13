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
MIN_PIXELS_CHANGED = 0.004  # 0.4% of the frame
MIN_CHANNEL_DELTA = 6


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
    for pixel in diff.getdata():
        if max(pixel) >= MIN_CHANNEL_DELTA:
            changed += 1
    share = changed / float(on.size[0] * on.size[1])

    print(f"blur check: {changed} pixels differ by {MIN_CHANNEL_DELTA}+ levels, {share:.4%} of the frame")

    if share < MIN_PIXELS_CHANGED:
        print(
            "blur check: FAILED. The page with the backdrop on is the same as the page with it off, "
            "so the glass drew nothing. This is the silent-transparent failure."
        )
        return 1

    print("blur check: passed, the backdrop is changing pixels inside the cards")
    return 0


if __name__ == "__main__":
    sys.exit(main())
