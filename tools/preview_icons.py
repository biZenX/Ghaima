#!/usr/bin/env python3
"""Renders the two packs to an HTML grid and screenshots it, so a shape can be judged
at 24dp without spending a CI run. Same geometry and palette as the Android vectors.
"""
import os
import subprocess
import sys

sys.path.insert(0, os.path.dirname(__file__))
import gen_icon_packs as g  # noqa: E402

SLOTS = [
    "clear_day", "clear_night", "partly_cloudy_day", "partly_cloudy_night", "cloudy",
    "fog", "drizzle", "rain", "heavy_rain", "sleet", "snow", "hail", "thunderstorm",
]


def css(argb):
    """Android colours are #AARRGGBB; CSS wants #RRGGBBAA or rgba(). Convert, so the preview
    shows the same colours the device does."""
    if not isinstance(argb, str) or not argb.startswith("#") or len(argb) != 9:
        return argb
    a = int(argb[1:3], 16)
    return f"rgba({int(argb[3:5], 16)},{int(argb[5:7], 16)},{int(argb[7:9], 16)},{a / 255:.3f})"


def svg_for(shapes, style):
    pal = g.GLASS if style == "glass" else g.CLAY
    body = "url(#glass)" if style == "glass" else css(pal["body"])
    rim = f' stroke="{css(g.GLASS["rim"])}" stroke-width="0.7"' if style == "glass" else ""
    out = []
    for d, role in shapes:
        if role in g.CLOUD_GROUPS:
            sx, tx, ty = g.CLOUD_GROUPS[role]
            inner = f'<path d="{d}" fill="{body}"{rim}/>'
            if style == "clay":
                out.append(
                    f'<g transform="translate({tx},{ty}) scale({sx})">'
                    f'<g transform="translate(0,0.9)"><path d="{d}" fill="{css(g.CLAY["shadow"])}"/></g>'
                    f'{inner}</g>'
                )
            else:
                out.append(f'<g transform="translate({tx},{ty}) scale({sx})">{inner}</g>')
        elif role == "crescent_rim":
            if style == "glass":
                out.append(
                    f'<path d="{d}" fill="none" stroke="{css(g.GLASS["rim"])}" stroke-width="0.7" '
                    f'stroke-linecap="round"/>'
                )
        elif role in ("crescent", "crescent_small"):
            if style == "clay":
                out.append(
                    f'<g transform="translate(0,0.9)"><path d="{d}" fill-rule="evenodd" fill="{css(g.CLAY["shadow"])}"/></g>'
                    f'<path d="{d}" fill-rule="evenodd" fill="{css(g.CLAY["body"])}"/>'
                )
            else:
                out.append(f'<path d="{d}" fill-rule="evenodd" fill="{body}"{rim}/>')
        elif role == "line":
            color = css(g.GLASS["line"]) if style == "glass" else css(g.CLAY["line"])
            out.append(
                f'<path d="{d}" fill="none" stroke="{color}" stroke-width="{1.9 if style == "glass" else 2.1}" '
                f'stroke-linecap="round" stroke-linejoin="round"/>'
            )
        else:
            out.append(f'<path d="{d}" fill="{css(pal[role])}"/>')
    return "".join(out)


def cell(inner, size):
    return f'<span class="cell" style="width:{size}px;height:{size}px">{inner}</span>'


def grid(size, surface_class):
    rows = []
    for style in ("glass", "clay"):
        items = "".join(
            cell(f'<svg viewBox="0 0 24 24" width="{size}" height="{size}">{svg_for(g.slot_shapes(s), style)}</svg>', size)
            for s in SLOTS
        )
        rows.append(f'<div class="row"><b>{style}</b>{items}</div>')
        items = "".join(
            cell(f'<svg viewBox="0 0 24 24" width="{size}" height="{size}">{svg_for(geo, style)}</svg>', size)
            for geo in g.DETAIL.values()
        )
        rows.append(f'<div class="row"><i></i>{items}</div>')
    return f'<section class="{surface_class}"><h3>{size}px</h3>{"".join(rows)}</section>'


HTML = f"""<!doctype html><meta charset="utf-8"><style>
body{{margin:0;font:13px system-ui}}
section{{padding:10px 14px}}
.dark{{background:#0B1220;color:#fff}}
.light{{background:#F4F1FA;color:#191428}}
.row{{display:flex;align-items:center;gap:6px;margin:4px 0}}
.row b{{width:44px;font-weight:600}}
.row i{{width:44px}}
.cell{{display:inline-flex;align-items:center;justify-content:center}}
</style>
<svg width="0" height="0"><defs>
<linearGradient id="glass" x1="0" y1="0" x2="0" y2="1">
<stop offset="0" stop-color="{g.GLASS['top']}"/>
<stop offset="1" stop-color="{g.GLASS['bottom']}"/>
</linearGradient></defs></svg>
{grid(24, "dark")}{grid(24, "light")}{grid(48, "dark")}{grid(48, "light")}
"""

path = "/tmp/icons.html"
with open(path, "w") as f:
    f.write(HTML)
out = "/tmp/icons_preview.png"
subprocess.run(
    ["google-chrome", "--headless=new", "--disable-gpu", "--hide-scrollbars",
     "--force-device-scale-factor=1", "--window-size=1000,1180",
     f"--screenshot={out}", f"file://{path}"],
    check=True, capture_output=True,
)
print(out)
