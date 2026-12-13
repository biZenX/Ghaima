"""Read the platform's own frame statistics and report the distribution, not an average.

`adb shell dumpsys gfxinfo <pkg>` prints, after a reset and a scripted scroll, the frames rendered,
how many were janky, and the percentiles of frame time. An average hides the stutter that matters, so
this reports the percentiles and the jank count, and prints the histogram so the shape is visible.
"""
import re
import sys


def parse(path):
    text = open(path, encoding="utf-8", errors="replace").read()
    out = {}

    def grab(pattern, cast=int):
        m = re.search(pattern, text)
        return cast(m.group(1)) if m else None

    out["total_frames"] = grab(r"Total frames rendered:\s*(\d+)")
    out["janky_frames"] = grab(r"Janky frames:\s*(\d+)")
    m = re.search(r"Janky frames:\s*\d+\s*\(([\d.]+)%\)", text)
    out["janky_percent"] = float(m.group(1)) if m else None
    for pct in (50, 90, 95, 99):
        out[f"p{pct}"] = grab(rf"{pct}th percentile:\s*(\d+)ms")
    out["slow_ui"] = grab(r"Number Slow UI thread:\s*(\d+)")
    out["slow_draw"] = grab(r"Number Slow issue draw commands:\s*(\d+)")
    out["slow_bitmap"] = grab(r"Number Slow bitmap uploads:\s*(\d+)")
    hist = re.findall(r"^(\d+)ms:\s*(\d+)$", text, re.M)
    out["histogram"] = [(int(a), int(b)) for a, b in hist]
    return out


def main():
    path = sys.argv[1] if len(sys.argv) > 1 else "shots/framestats.txt"
    s = parse(path)
    print(f"frames rendered     {s['total_frames']}")
    print(f"janky               {s['janky_frames']} ({s['janky_percent']}%)")
    print(f"frame time p50/90/95/99  {s['p50']}/{s['p90']}/{s['p95']}/{s['p99']} ms")
    print(f"slow ui thread      {s['slow_ui']}")
    print(f"slow draw commands  {s['slow_draw']}")
    print(f"slow bitmap upload  {s['slow_bitmap']}")
    if s["p50"]:
        print(f"implied rate at p50 {1000 / s['p50']:.1f} fps")
    if s["histogram"]:
        print("histogram (ms: frames)")
        for ms, n in s["histogram"]:
            if n:
                print(f"  {ms:>4}ms {n}")


if __name__ == "__main__":
    main()
