#!/usr/bin/env python3
"""Catch the card glass silently not drawing.

The failure the owner reports is the glass going away until the app's cache is cleared, so a build
that looks flat must fail here rather than pass as a design choice. The app writes one line to
logcat under the AtmoGlass tag: either "backdrop off: ..." with the reasons, or "masked=N" when it
masked N card rects. Both are collected by the harness.

Rules:
  * with the backdrop switched on, no "backdrop off" line is allowed;
  * at least one "masked=" line must exist, and the highest count must be greater than zero.
"""

import re
import sys

LOG = "shots/glass.txt"

OFF = re.compile(r"backdrop off:(.*)")
MASKED = re.compile(r"masked=(\d+) registered=(\d+)")


def main() -> int:
    try:
        text = open(LOG, encoding="utf-8", errors="replace").read()
    except OSError as exc:
        print(f"glass check: cannot read {LOG}: {exc}")
        return 1

    off_lines = [m.group(1).strip() for m in OFF.finditer(text)]
    # The harness deliberately switches the glass off for one capture, and that shows up as
    # switchedOff=true. Any other reason means the app disabled it on its own.
    self_disabled = [line for line in off_lines if "switchedOff=true" not in line]
    masked = [(int(m.group(1)), int(m.group(2))) for m in MASKED.finditer(text)]

    print(f"glass check: {len(off_lines)} 'backdrop off' lines, {len(self_disabled)} of them not the harness switch")
    print(f"glass check: {len(masked)} 'masked=' lines, highest masked count {max((m[0] for m in masked), default=0)}")

    if self_disabled:
        print("glass check: FAILED. The app switched the backdrop off by itself:")
        for line in self_disabled[:5]:
            print(f"  {line}")
        return 1

    if not masked:
        print("glass check: FAILED. The backdrop never reported a masked frame, so it never drew.")
        return 1

    if max(m[0] for m in masked) <= 0:
        print("glass check: FAILED. The backdrop drew a frame that masked no card, which is invisible.")
        return 1

    print("glass check: passed, the backdrop drew and masked real cards")
    return 0


if __name__ == "__main__":
    sys.exit(main())
