#!/usr/bin/env python3
"""Generates the two icon packs as vector drawables.

One geometry, two solid treatments. The frost was dropped: at 24dp in the hourly strip a
frosted body reads as a smudge, so both packs are flat, fully opaque glyphs with the stroke
weight carrying the shape. The two packs differ only in palette - a cool set and a warm set -
and every silhouette stays a single closed path so it reads instantly at small sizes.
"""
import math
import os

OUT = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "res", "drawable")

# The classic cloud silhouette: one closed path, x 0..24, y 4..20.
CLOUD = (
    "M19.35,10.04C18.67,6.59 15.64,4 12,4 9.11,4 6.6,5.64 5.35,8.04 "
    "2.34,8.36 0,10.91 0,14c0,3.31 2.69,6 6,6h13c2.76,0 5,-2.24 5,-5 "
    "0,-2.64 -2.05,-4.78 -4.65,-4.96z"
)

# The cool pack. Every value is fully opaque: a translucent glyph picks up whatever is behind
# it, which is what made the old frosted set look like a smudge at strip size.
# Liquid glass, drawn so it survives at 24dp: the body is a saturated colour with a vertical
# gradient rather than a neutral frost, because a neutral translucent body disappears on a light
# card and turns to mush on a dark one. A bright rim hugs the top contour, a deep edge closes the
# bottom, and one broad sheen sits over the upper third. No grain: at 24dp it is noise.
GLASS = {
    # Tuned against the hard case: 24dp on a white card. The body is deep enough to hold its own
    # shape there, and the same values still read on the dark page at 48dp, so one set covers both
    # sizes rather than the small size being a faded copy of the large one.
    "body_top": "#A9C6E4",
    "body_bottom": "#4F7099",
    "rim_light": "#FFFFFF",
    "rim_deep": "#0E2233",
    "sun_top": "#FFDE96",
    "sun_bottom": "#E08A1E",
    "drop_top": "#A6D2FF",
    "drop_bottom": "#2F6FBE",
    "bolt_top": "#FFD98A",
    "bolt_bottom": "#DB8615",
    "line": "#A8BFD8",
}
CLAY = {
    "body": "#DCD3F0",
    "rim": "#BCA9E0",
    "shadow": "#3A4B3E7A",
    "sun": "#FFC65C",
    "drop": "#7FB4F5",
    "bolt": "#FFD166",
    "line": "#8E7BC4",
}

BODY_ROLES = {
    "cloud", "cloud_up", "cloud_small", "cloud_low",
    "crescent", "crescent_small", "sun_body",
}
COLOUR_ROLES = ("sun", "drop", "bolt")


def _gradient(kind, stops, indent, **geo):
    """A vector gradient fill, written the way a drawable expects it."""
    coords = " ".join(f'android:{k}="{v}"' for k, v in geo.items())
    items = "".join(
        f'\n{indent}      <item android:offset="{o}" android:color="{c}"/>' for o, c in stops
    )
    return (
        f'{indent}<aapt:attr name="android:fillColor">\n'
        f'{indent}  <gradient android:type="{kind}" {coords}>{items}\n'
        f'{indent}  </gradient>\n'
        f'{indent}</aapt:attr>'
    )


def solid_body_xml(d, indent="  ", top=None, bottom=None):
    """A glass body: vertical gradient, a lit rim along the top, a deep edge, one broad sheen."""
    top = top or GLASS["body_top"]
    bottom = bottom or GLASS["body_bottom"]
    return "\n".join(
        [
            f'{indent}<path android:pathData="{d}">\n'
            + _gradient("linear", [(0, top), (1, bottom)], indent + "  ", startX="10", startY="2", endX="14", endY="22")
            + f'\n{indent}</path>',
            f'{indent}<path android:pathData="{d}">\n'
            + _gradient("radial", [(0, "#47FFFFFF"), (1, "#00FFFFFF")], indent + "  ",
                        centerX="9", centerY="4", gradientRadius="12")
            + f'\n{indent}</path>',
            f'{indent}<path android:pathData="{d}" android:strokeColor="{GLASS["rim_light"]}" '
            f'android:strokeWidth="1.6" android:strokeLineJoin="round" android:strokeAlpha="0.9"/>',
            f'{indent}<path android:pathData="{d}" android:strokeColor="{GLASS["rim_deep"]}" '
            f'android:strokeWidth="1.0" android:strokeLineJoin="round" android:strokeAlpha="0.62"/>',
        ]
    )


def solid_colour_xml(d, role, indent="  "):
    """The sun, a drop or a bolt in glass: its own gradient with the same lit rim and deep edge."""
    return solid_body_xml(d, indent, GLASS.get(role + "_top"), GLASS.get(role + "_bottom"))


def circle(cx, cy, r):
    return (
        f"M{cx - r:.2f},{cy:.2f} a{r:.2f},{r:.2f} 0 1,0 {2 * r:.2f},0 "
        f"a{r:.2f},{r:.2f} 0 1,0 {-2 * r:.2f},0 z"
    )


def drop(cx, cy, s=1.0):
    return (
        f"M{cx:.2f},{cy - 3.4 * s:.2f} c0,0 {2.0 * s:.2f},{2.9 * s:.2f} {2.0 * s:.2f},{4.2 * s:.2f} "
        f"a{2.0 * s:.2f},{2.0 * s:.2f} 0 0 1 {-4.0 * s:.2f},0 "
        f"c0,{-1.3 * s:.2f} {2.0 * s:.2f},{-4.2 * s:.2f} {2.0 * s:.2f},{-4.2 * s:.2f} z"
    )


def rays(cx, cy, inner, outer, count=8):
    out = []
    for i in range(count):
        a = math.radians(i * (360.0 / count))
        x1 = cx + math.cos(a) * inner
        y1 = cy + math.sin(a) * inner
        x2 = cx + math.cos(a) * outer
        y2 = cy + math.sin(a) * outer
        out.append((f"M{x1:.2f},{y1:.2f} L{x2:.2f},{y2:.2f}", "line"))
    return out


def flake(cx, cy, s=1.0):
    out = []
    for i in range(3):
        a = math.radians(i * 60)
        x1 = cx - math.cos(a) * 2.0 * s
        y1 = cy - math.sin(a) * 2.0 * s
        x2 = cx + math.cos(a) * 2.0 * s
        y2 = cy + math.sin(a) * 2.0 * s
        out.append((f"M{x1:.2f},{y1:.2f} L{x2:.2f},{y2:.2f}", "line"))
    return out


BOLT = "M13.4,3.2 L6.4,13.8 h3.8 L9.6,20.8 L17.6,10.0 h-3.9 z"

# A cloud lifted and shrunk so precipitation fits underneath it.
CLOUD_UP = (0.86, 1.7, -2.0)


def scaled(d, sx, tx, ty):
    """Wrap a path in a group transform instead of recomputing its coordinates."""
    return (sx, tx, ty)


def crescent_path(cx, cy, r, bx, by, br):
    """One closed contour: the outer circle's far arc, then the bite's arc back.

    Two overlapping circles filled evenOdd leave the bite's outside lobe filled as
    well, which reads as two circles rather than a moon. A single contour has no
    second lobe, and it keeps the outer edge a true circle with the bite a second
    circle offset along one axis.
    """
    dx, dy = bx - cx, by - cy
    d = math.hypot(dx, dy)
    a = (d * d + r * r - br * br) / (2 * d)
    h = math.sqrt(max(r * r - a * a, 0.0))
    mx, my = cx + a * dx / d, cy + a * dy / d
    px, py = -dy / d, dx / d
    p1 = (mx + h * px, my + h * py)
    p2 = (mx - h * px, my - h * py)
    t1 = math.atan2(p1[1] - cy, p1[0] - cx)
    t2 = math.atan2(p2[1] - cy, p2[0] - cx)

    def pick(cx2, cy2, r2, ta, tb, want_inside):
        best = None
        for sweep_flag, direction in ((1, 1), (0, -1)):
            span = ((tb - ta) * direction) % (2 * math.pi)
            mid = ta + direction * span / 2
            point = (cx2 + r2 * math.cos(mid), cy2 + r2 * math.sin(mid))
            inside = math.hypot(point[0] - cx, point[1] - cy) < r - 1e-6
            score = 1 if inside == want_inside else 0
            if best is None or score > best[0]:
                best = (score, span, sweep_flag)
        _, span, sweep_flag = best
        return (1 if span > math.pi else 0), sweep_flag

    l1, s1 = pick(cx, cy, r, t1, t2, False)
    l2, s2 = pick(bx, by, br, t2, t1, True)
    return (f"M{p1[0]:.2f},{p1[1]:.2f} A{r:.2f},{r:.2f} 0 {l1},{s1} "
            f"{p2[0]:.2f},{p2[1]:.2f} A{br:.2f},{br:.2f} 0 {l2},{s2} "
            f"{p1[0]:.2f},{p1[1]:.2f} Z")


def crescent(cx, cy, r, bx, by, br, role):
    return [(crescent_path(cx, cy, r, bx, by, br), role)]


def slot_shapes(slot):
    """Returns a list of (pathData, role)."""
    sun = [(circle(12, 12, 5.0), "sun")] + rays(12, 12, 6.6, 9.2)
    if slot == "clear_day":
        # No cloud to frost here, so the disc itself is the frosted object and the
        # warmth blooms through its own milk.
        return [(circle(12, 12, 5.0), "sun_body")] + rays(12, 12, 6.6, 9.2)
    if slot == "clear_night":
        return crescent(11.4, 12, 8.4, 16.4, 11.4, 6.8, "crescent")
    if slot == "partly_cloudy_day":
        return (
            [(circle(8.4, 8.4, 3.5), "sun")]
            + rays(8.4, 8.4, 4.7, 6.3)
            + [(CLOUD, "cloud_small")]
        )
    if slot == "partly_cloudy_night":
        return (
            crescent(7.8, 6.9, 4.7, 10.6, 6.6, 3.8, "crescent_small")
            + [(CLOUD, "cloud_low")]
        )
    if slot == "cloudy":
        return [(CLOUD, "cloud")]
    if slot == "fog":
        return (
            [(CLOUD, "cloud_up")]
            + [(f"M5.6,18.6 L18.4,18.6", "line"), (f"M7.6,21.2 L16.4,21.2", "line")]
        )
    if slot == "drizzle":
        return [(CLOUD, "cloud_up")] + [(drop(9.6, 20.0, 0.62), "drop"), (drop(14.4, 20.6, 0.62), "drop")]
    if slot == "rain":
        return (
            [(CLOUD, "cloud_up")]
            + [(drop(8.0, 19.6, 0.66), "drop"), (drop(12.0, 21.0, 0.66), "drop"), (drop(16.0, 19.6, 0.66), "drop")]
        )
    if slot == "heavy_rain":
        return (
            [(CLOUD, "cloud_up")]
            + [
                (drop(7.2, 19.2, 0.6), "drop"),
                (drop(10.4, 21.2, 0.6), "drop"),
                (drop(13.6, 19.2, 0.6), "drop"),
                (drop(16.8, 21.2, 0.6), "drop"),
            ]
        )
    if slot == "sleet":
        return [(CLOUD, "cloud_up")] + [(drop(9.2, 20.0, 0.62), "drop")] + flake(15.0, 20.2, 0.9)
    if slot == "snow":
        return (
            [(CLOUD, "cloud_up")]
            + [(circle(8.2, 20.4, 1.3), "drop"), (circle(12.2, 21.8, 1.3), "drop"), (circle(16.2, 20.4, 1.3), "drop")]
        )
    if slot == "hail":
        return [(CLOUD, "cloud_up")] + [(circle(9.4, 20.4, 1.5), "drop"), (circle(14.8, 20.4, 1.5), "drop")]
    if slot == "thunderstorm":
        return [(CLOUD, "cloud_up"), (BOLT, "bolt")]
    raise SystemExit("unknown slot " + slot)


DETAIL = {
    "humidity": [(drop(12, 12.4, 1.6), "drop")],
    "wind": [
        ("M4,9.4 L14.2,9.4", "line"),
        ("M4,13.2 L18.6,13.2", "line"),
        ("M4,17.0 L12.2,17.0", "line"),
    ],
    "gusts": [
        ("M4,8.6 L15.4,8.6", "line"),
        ("M4,13.0 L19.0,13.0", "line"),
        ("M7.4,17.4 L15.4,17.4", "line"),
    ],
    "rain_chance": [(drop(9.4, 12.6, 1.25), "drop"), (drop(15.6, 13.6, 0.95), "drop")],
    "precipitation": [(drop(8.4, 11.4, 1.0), "drop"), (drop(12.6, 14.4, 1.0), "drop"), (drop(16.6, 10.6, 0.8), "drop")],
    "uv": [(circle(12, 14.0, 3.1), "sun")]
    + rays(12, 14.0, 4.2, 5.4, count=8)
    + [("M12,22.0 L12,3.4", "line"), ("M9.4,6.0 L12,3.4 L14.6,6.0", "line")],
    "temperature": [("M12,5.0 a2.4,2.4 0 0 1 2.4,2.4 v7.8 a4.3,4.3 0 1 1 -4.8,0 v-7.8 a2.4,2.4 0 0 1 2.4,-2.4 z", "line")],
    # A barometer: a dial open at the bottom with a needle that stops short of the rim and
    # a hub at the pivot. A closed circle with a bar through it reads as "prohibited".
    "pressure": [
        ("M5.59,15.30 A7.40,7.40 0 1,1 18.41,15.30", "line"),
        ("M12,11.60 L15.20,8.60", "line"),
        (circle(12, 11.60, 1.05), "ink"),
    ],
    "visibility": [
        ("M3.4,12 C6.3,7.6 9.1,6.2 12,6.2 C14.9,6.2 17.7,7.6 20.6,12 C17.7,16.4 14.9,17.8 12,17.8 C9.1,17.8 6.3,16.4 3.4,12 z", "line"),
        (circle(12, 12, 2.7), "sun"),
    ],
    "dew_point": [(drop(12, 9.8, 1.2), "drop"), ("M6.6,18.6 L17.4,18.6", "line")],
    "cloud_cover": [(CLOUD, "cloud")],
}

CLOUD_GROUPS = {
    "cloud": (1.0, 0.0, 0.0),
    "cloud_up": (0.86, 1.7, -2.0),
    "cloud_small": (0.74, 4.0, 5.2),
    "cloud_low": (0.70, 4.6, 7.4),
}


def body_path(d, palette, style, indent="    ", warm=False):
    if style == "glass":
        return solid_body_xml(d, indent)
    return f'{indent}<path android:pathData="{d}" android:fillColor="{CLAY["body"]}"/>'


def shape_xml(d, role, palette, style):
    if role == "sun_body":
        if style == "glass":
            return solid_body_xml(d, "  ", GLASS["sun_top"], GLASS["sun_bottom"])
        return f'  <path android:pathData="{d}" android:fillColor="{CLAY["sun"]}"/>' 
    if role in ("cloud", "cloud_up", "cloud_small", "cloud_low"):
        sx, tx, ty = CLOUD_GROUPS[role]
        inner = body_path(d, palette, style, "      ")
        if style == "clay":
            shadow = f'      <path android:pathData="{d}" android:fillColor="{CLAY["shadow"]}"/>'
            return (
                f'  <group android:scaleX="{sx}" android:scaleY="{sx}" android:translateX="{tx}" android:translateY="{ty}">\n'
                f'    <group android:translateY="0.9">\n{shadow}\n    </group>\n{inner}\n  </group>'
            )
        return (
            f'  <group android:scaleX="{sx}" android:scaleY="{sx}" android:translateX="{tx}" android:translateY="{ty}">\n'
            f'{inner}\n  </group>'
        )
    if role in ("crescent", "crescent_small"):
        if style == "glass":
            return solid_body_xml(d)
        # No offset shadow here: shifted down it pokes past the crescent's tips and reads as a
        # blunt cut. The rim keeps the tips sharp and the moon legible on both surfaces.
        return (
            f'  <path android:pathData="{d}" android:fillColor="{CLAY["body"]}" '
            f'android:strokeColor="{CLAY["rim"]}" android:strokeWidth="0.9" android:strokeLineJoin="round"/>'
        )
    if role == "line":
        color = GLASS["line"] if style == "glass" else CLAY["line"]
        width = "1.9" if style == "glass" else "2.1"
        return (
            f'  <path android:pathData="{d}" android:strokeColor="{color}" android:strokeWidth="{width}" '
            f'android:strokeLineCap="round" android:strokeLineJoin="round"/>'
        )
    if role == "ink":
        color = GLASS["line"] if style == "glass" else CLAY["line"]
        return f'  <path android:pathData="{d}" android:fillColor="{color}"/>'
    if style == "glass":
        return solid_colour_xml(d, role)
    color = {
        "sun": CLAY["sun"],
        "drop": CLAY["drop"],
        "bolt": CLAY["bolt"],
    }[role]
    return f'  <path android:pathData="{d}" android:fillColor="{color}"/>'


# The body is opaque now, so anything that has to show must be drawn after it: a sun peeking
# from behind a cloud stays at 0, while drops, bolts and strokes sit above the body.
GLASS_ORDER = {"sun": 0, "cloud": 1, "cloud_up": 1, "cloud_small": 1,
               "cloud_low": 1, "crescent": 1, "crescent_small": 1, "sun_body": 1,
               "drop": 2, "bolt": 2, "line": 3, "ink": 3}


def render(shapes, palette, style):
    ordered = sorted(shapes, key=lambda sh: GLASS_ORDER.get(sh[1], 1)) if style == "glass" else shapes
    parts = [shape_xml(d, role, palette, style) for d, role in ordered]
    return (
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
        '    xmlns:aapt="http://schemas.android.com/aapt"\n'

        '    android:width="24dp"\n'
        '    android:height="24dp"\n'
        '    android:viewportWidth="24"\n'
        '    android:viewportHeight="24">\n'
        + "\n".join(parts)
        + "\n</vector>\n"
    )


def write(name, shapes, palette, style):
    with open(os.path.join(OUT, name + ".xml"), "w") as f:
        f.write(render(shapes, palette, style))


def main():
    slots = [
        "clear_day", "clear_night", "partly_cloudy_day", "partly_cloudy_night", "cloudy",
        "fog", "drizzle", "rain", "heavy_rain", "sleet", "snow", "hail", "thunderstorm",
    ]
    count = 0
    for slot in slots:
        write(f"glass_{slot}", slot_shapes(slot), GLASS, "glass")
        write(f"clay_{slot}", slot_shapes(slot), CLAY, "clay")
        count += 2
    for slot, geo in DETAIL.items():
        write(f"glass_d_{slot}", geo, GLASS, "glass")
        write(f"clay_d_{slot}", geo, CLAY, "clay")
        count += 2
    print(count, "files")


if __name__ == "__main__":
    main()
