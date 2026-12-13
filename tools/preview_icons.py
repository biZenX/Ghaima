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


_UID = 0


def svg_for(shapes, style):
    """Same layers the drawable gets, so the preview cannot flatter the pack."""
    pal = g.GLASS if style == "glass" else g.CLAY
    defs = []
    body = []

    def gradient(kind, stops, geo):
        # SVG ids are document-wide: two cells reusing g0 would both paint the first cell's
        # gradient, which is how a warm sun gradient turned every cloud beige in the preview.
        global _UID
        _UID += 1
        gid = f"g{_UID}"
        if kind == "linear":
            attrs = f'x1="{geo[0]}" y1="{geo[1]}" x2="{geo[2]}" y2="{geo[3]}"'
            defs.append(
                f'<linearGradient id="{gid}" gradientUnits="userSpaceOnUse" {attrs}>'
                + "".join(f'<stop offset="{o}" stop-color="{css(c)}"/>' for o, c in stops)
                + "</linearGradient>"
            )
        else:
            attrs = f'cx="{geo[0]}" cy="{geo[1]}" r="{geo[2]}"'
            defs.append(
                f'<radialGradient id="{gid}" gradientUnits="userSpaceOnUse" {attrs}>'
                + "".join(f'<stop offset="{o}" stop-color="{css(c)}"/>' for o, c in stops)
                + "</radialGradient>"
            )
        return f"url(#{gid})"

    def frosted(d, warm):
        f = g.FROST
        top = f["top_warm"] if warm else f["top"]
        bottom = f["bottom_warm"] if warm else f["bottom"]
        base = gradient("linear", [(0, top), (1, bottom)], (7, 2, 17, 22))
        hi = gradient("radial", [(0, f["hi"]), (1, "#00FFFFFF")], (10, 5, 14))
        lo = gradient("linear", [(0.45, "#0016233A"), (1, f["lo"])], (12, 12, 12, 23))
        body.append(
            f'<path d="{d}" fill="none" stroke="{css(f["edge"])}" stroke-width="2.2" stroke-linejoin="round"/>'
            f'<path d="{d}" fill="{base}"/>'
            f'<path d="{d}" fill="{hi}"/>'
            f'<path d="{d}" fill="{lo}"/>'
            f'<path d="{d}" fill="none" stroke="{css(f["rim_soft"])}" stroke-width="1.9" stroke-linejoin="round"/>'
            f'<path d="{d}" fill="none" stroke="{css(f["rim"])}" stroke-width="0.55" stroke-linejoin="round"/>'
        )
        global _UID
        _UID += 1
        cid = f"c{_UID}"
        defs.append(f'<clipPath id="{cid}"><path d="{d}"/></clipPath>')
        body.append(
            f'<g clip-path="url(#{cid})"><path d="{g.grain_path()}" fill="#14FFFFFF"/></g>'
        )

    def behind(d, colour):
        body.append(
            f'<path d="{d}" fill="{css(colour)}" stroke="{css(g.with_alpha(colour, 0x4D))}" '
            f'stroke-width="1.7" stroke-linejoin="round"/>'
        )

    ordered = sorted(shapes, key=lambda sh: g.GLASS_ORDER.get(sh[1], 1)) if style == "glass" else shapes
    for d, role in ordered:
        if style == "glass":
            if role == "sun_body":
                frosted(d, True)
            elif role in g.BODY_ROLES:
                sx, tx, ty = g.CLOUD_GROUPS.get(role, (1.0, 0.0, 0.0))
                inner = len(body)
                frosted(d, False)
                if (sx, tx, ty) != (1.0, 0.0, 0.0):
                    moved = body[inner:]
                    del body[inner:]
                    body.append(f'<g transform="translate({tx},{ty}) scale({sx})">{"".join(moved)}</g>')
            elif role in g.COLOUR_ROLES:
                behind(d, g.GLASS[role])
            elif role == "ink":
                body.append(f'<path d="{d}" fill="{css(g.GLASS["line"])}"/>')
            elif role == "line":
                body.append(
                    f'<path d="{d}" fill="none" stroke="{css(g.GLASS["line"])}" stroke-width="1.9" '
                    f'stroke-linecap="round" stroke-linejoin="round"/>'
                )
            continue
        # clay, unchanged
        if role in g.CLOUD_GROUPS:
            sx, tx, ty = g.CLOUD_GROUPS[role]
            body.append(
                f'<g transform="translate({tx},{ty}) scale({sx})">'
                f'<g transform="translate(0,0.9)"><path d="{d}" fill="{css(g.CLAY["shadow"])}"/></g>'
                f'<path d="{d}" fill="{css(g.CLAY["body"])}"/></g>'
            )
        elif role in ("crescent", "crescent_small"):
            body.append(
                f'<path d="{d}" fill="{css(g.CLAY["body"])}" stroke="{css(g.CLAY["rim"])}" '
                f'stroke-width="0.9" stroke-linejoin="round"/>'
            )
        elif role == "ink":
            body.append(f'<path d="{d}" fill="{css(g.CLAY["line"])}"/>')
        elif role == "line":
            body.append(
                f'<path d="{d}" fill="none" stroke="{css(g.CLAY["line"])}" stroke-width="2.1" '
                f'stroke-linecap="round" stroke-linejoin="round"/>'
            )
        elif role == "sun_body":
            body.append(f'<path d="{d}" fill="{css(g.CLAY["sun"])}"/>')
        else:
            body.append(f'<path d="{d}" fill="{css(g.CLAY[role])}"/>')
    return f'<defs>{"".join(defs)}</defs>{"".join(body)}'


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
