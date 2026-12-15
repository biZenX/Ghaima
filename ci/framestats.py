#!/usr/bin/env python3
"""Splits frame time into what the UI thread spent and what the renderer spent.

`dumpsys gfxinfo <pkg> framestats` gives one row per frame with a nanosecond timestamp at each stage.
Frame time alone cannot say whether the app is slow or the machine's renderer is, so this prints the
median of each stage over the frames in the buffer. Reads the text on stdin.
"""
import sys
import statistics

# The header row in the dump names the columns; it is read rather than assumed, because a hardcoded
# order silently produced negative durations and whole-frame medians of forty seconds.


def main():
    text = sys.stdin.read()
    if "---PROFILEDATA---" not in text:
        print("framestats: no profiledata section (needs a debuggable build and at least one frame)")
        return 1
    blocks = text.split("---PROFILEDATA---")
    rows = []
    header = None
    for block in blocks[1:]:
        lines = block.strip().splitlines()
        for line in lines:
            parts = [p.strip() for p in line.split(",")]
            if parts and parts[0] == "Flags":
                header = parts
                break
        if header:
            break
    if not header:
        print("framestats: no header row in the dump")
        return 1
    for block in blocks[1:]:
        for line in block.strip().splitlines():
            parts = [p.strip() for p in line.split(",")]
            if not parts or parts[0] in ("Flags", "") or len(parts) < len(header):
                continue
            try:
                int(parts[1])
            except (ValueError, IndexError):
                continue
            rows.append(dict(zip(header, parts)))
    if not rows:
        print("framestats: no frames in the buffer")
        return 1

    def ms(a, b):
        values = []
        for r in rows:
            try:
                values.append((int(r[b]) - int(r[a])) / 1e6)
            except (ValueError, KeyError):
                pass
        return statistics.median(values) if values else float("nan")

    def med(name):
        values = []
        for r in rows:
            try:
                values.append(int(r[name]) / 1e6)
            except (ValueError, KeyError):
                pass
        return statistics.median(values) if values else float("nan")

    ui = ms("PerformTraversalsStart", "IssueDrawCommandsStart")
    sync = ms("SyncQueued", "SyncStart")
    issue = ms("SyncStart", "IssueDrawCommandsStart")
    swap = ms("SwapBuffers", "FrameCompleted")
    total = ms("IntendedVsync", "FrameCompleted")
    print(f"framestats frames={len(rows)}")
    print(f"  ui-thread (traverse..draw commands) median {ui:.1f} ms")
    print(f"  sync (queued..start)                median {sync:.1f} ms")
    print(f"  draw commands issued                median {issue:.1f} ms")
    print(f"  swap to complete (renderer)         median {swap:.1f} ms")
    print(f"  whole frame (intended vsync..done)  median {total:.1f} ms")
    return 0


if __name__ == "__main__":
    sys.exit(main())
