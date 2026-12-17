# The page's per-frame re-traversal: what was measured, and what it is not

Written 17 December 2026, after the owner reported that movement and navigation inside the app do
not feel like they reach a high frame rate. Everything below was measured, not reasoned about. If
someone picks this up later, start by re-running the instrument rather than re-reading the code.

## The instrument

`ci/measure_idle.sh` launches the seeded page (`--ez demo_snapshot true`, and `--ez demo_condition
rain` for weather that carries particles), leaves it alone for a moment, then drags it continuously
for fifteen seconds and prints two things:

- the page's own named section timers, which a debug build already carries (`PerfSections`): how
  many times each named part measured and what it cost, per dump of fifteen frames;
- `dumpsys gfxinfo <pkg> framestats`, split into phases by `ci/framestats.py`.

Both run in the `glass` workflow on the emulator, so every run leaves the numbers in its artifact
next to the frames. The script also keeps the focused window, a screenshot taken inside the window
and the whole logcat, because an empty measurement and an idle page look identical in numbers alone.

## What the numbers say

720x1280 at 2x, 2 GB, debug build, software rendering, fifteen-second continuous drag:

| | clear sky | rain (particles running) |
| --- | --- | --- |
| frames in the window | 120 | 120 |
| UI thread, median | 16.9 ms | 17.5 ms |
| traverse (measure, layout, draw recording) | 17.0 ms | 17.5 ms |
| renderer swap | 21.0 ms | 20.6 ms |
| whole frame | 113.3 ms | 112.3 ms |

Inside the UI thread, by named section: the header measures 2.77 ms median, 9.21 ms worst; the
page measures 0.16 ms median, 0.40 ms worst.

## What it is

The page's top inset follows the collapsing header's measured height, so the page re-measures about
1.6 times per frame while the header is collapsing. That is the re-traversal. It costs 0.16 ms.

## What it is not

The wind particle layer. The A/B above differs by half a millisecond on the UI thread, in the wrong
direction, on a device whose own noise is larger than that. The particle layer was the first
suspicion and it is exonerated; do not change it without a measurement that says otherwise.

The frame itself is dominated by the software renderer on this emulator: 21 ms of swap and 113 ms
per frame at eight frames a second. Any conclusion about how the app feels on a real phone cannot
come from this machine.

## Why it was not fixed

Removing the re-measure means one of two visible changes: fixing the inset at its expanded height,
which changes how the content moves under the collapsing header, or translating the content
instead, which leaves a gap at the end of the scroll. The owner's rule is that nothing visible
changes, so neither was shipped. If it is ever fixed, it needs a decision from him first, and the
before/after has to be taken on a device that is not renderer-bound.
