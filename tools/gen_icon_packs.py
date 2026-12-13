#!/usr/bin/env python3
"""Generates the glass and clay icon packs as vector drawables.

Both packs draw the same geometry; only the palette and the surface treatment
differ, so the shapes live here once and the styling is a parameter.
"""
import math
import os

OUT = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "res", "drawable")

GLASS = {
    "body": "#B8DCEEFF",
    "body2": "#8FB6D8FF",
    "light": "#E6FFFFFF",
    "accent": "#A9C6FF",
    "sun": "#FFE9A8",
    "drop": "#BFD9FF",
    "bolt": "#FFF0B8",
    "edge": "#66FFFFFF",
}
CLAY = {
    "body": "#E9E3F5",
    "body2": "#D6CCEB",
    "light": "#FFF7FF",
    "accent": "#8E7BC4",
    "sun": "#FFC65C",
    "drop": "#7FB4F5",
    "bolt": "#FFD166",
    "edge": "#00000000",
}


def circle(cx, cy, r):
    return (
        f"M{cx - r:.2f},{cy:.2f} a{r:.2f},{r:.2f} 0 1,0 {2 * r:.2f},0 "
        f"a{r:.2f},{r:.2f} 0 1,0 {-2 * r:.2f},0 z"
    )


def rounded(x, y, w, h, r):
    return (
        f"M{x + r:.2f},{y:.2f} h{w - 2 * r:.2f} a{r:.2f},{r:.2f} 0 0 1 {r:.2f},{r:.2f} "
        f"v{h - 2 * r:.2f} a{r:.2f},{r:.2f} 0 0 1 {-r:.2f},{r:.2f} h{-(w - 2 * r):.2f} "
        f"a{r:.2f},{r:.2f} 0 0 1 {-r:.2f},{-r:.2f} v{-(h - 2 * r):.2f} "
        f"a{r:.2f},{r:.2f} 0 0 1 {r:.2f},{-r:.2f} z"
    )


def drop(cx, cy, s=1.0):
    return (
        f"M{cx:.2f},{cy - 3.2 * s:.2f} c0,0 {1.9 * s:.2f},{2.6 * s:.2f} {1.9 * s:.2f},{3.9 * s:.2f} "
        f"a{1.9 * s:.2f},{1.9 * s:.2f} 0 0 1 {-3.8 * s:.2f},0 c0,{-1.3 * s:.2f} {1.9 * s:.2f},{-3.9 * s:.2f} {1.9 * s:.2f},{-3.9 * s:.2f} z"
    )


def cloud_parts(dx=0.0, dy=0.0, s=1.0):
    return [
        circle(8.2 * s + dx, 13.6 * s + dy, 3.1 * s),
        circle(12.0 * s + dx, 11.2 * s + dy, 4.3 * s),
        circle(16.0 * s + dx, 13.6 * s + dy, 2.9 * s),
        rounded(7.4 * s + dx, 13.2 * s + dy, 9.6 * s, 3.4 * s, 1.7 * s),
    ]


def sun_parts(cx=12.0, cy=12.0, r=4.4, rays=True, length=1.8):
    parts = [("fill", circle(cx, cy, r))]
    if rays:
        for i in range(8):
            a = math.radians(i * 45)
            x1 = cx + math.cos(a) * (r + 1.4)
            y1 = cy + math.sin(a) * (r + 1.4)
            x2 = cx + math.cos(a) * (r + 1.4 + length)
            y2 = cy + math.sin(a) * (r + 1.4 + length)
            parts.append(("stroke", f"M{x1:.2f},{y1:.2f} L{x2:.2f},{y2:.2f}"))
    return parts


def crescent(cx=12.0, cy=12.0, r=7.2, bite=6.2, ox=3.4, oy=-1.6):
    return (
        circle(cx, cy, r) + " " + circle(cx + ox, cy + oy, bite)
    )


def bolt():
    return "M12.8,3.6 L7.2,13.2 h3.4 L9.6,20.4 L16.8,10.4 h-3.6 z"


def flake(cx, cy, s=1.0):
    out = []
    for i in range(3):
        a = math.radians(i * 60)
        x1 = cx - math.cos(a) * 1.7 * s
        y1 = cy - math.sin(a) * 1.7 * s
        x2 = cx + math.cos(a) * 1.7 * s
        y2 = cy + math.sin(a) * 1.7 * s
        out.append(f"M{x1:.2f},{y1:.2f} L{x2:.2f},{y2:.2f}")
    return " ".join(out)


def shapes(slot):
    """Geometry for one slot, as (kind, path) pairs. kind is fill/stroke/accent."""
    if slot == "clear_day":
        return sun_parts()
    if slot == "clear_night":
        return [("fill", crescent())]
    if slot == "partly_cloudy_day":
        return sun_parts(cx=9.4, cy=9.0, r=3.6) + [("fill", p) for p in cloud_parts(dx=1.6, dy=2.6, s=0.92)]
    if slot == "partly_cloudy_night":
        return [("fill", crescent(cx=9.6, cy=9.0, r=4.6, bite=4.0, ox=2.4, oy=-1.2))] + [
            ("fill", p) for p in cloud_parts(dx=1.6, dy=2.6, s=0.92)
        ]
    if slot == "cloudy":
        return [("fill", p) for p in cloud_parts(dy=0.4)]
    if slot == "fog":
        return (
            [("fill", p) for p in cloud_parts(dy=-1.6, s=0.94)]
            + [("stroke", f"M6.4,17.6 L17.6,17.6"), ("stroke", f"M8.4,20.4 L15.6,20.4")]
        )
    if slot == "drizzle":
        return [("fill", p) for p in cloud_parts(dy=-1.4, s=0.94)] + [
            ("accent", drop(9.2, 19.0, 0.62)),
            ("accent", drop(13.6, 20.2, 0.62)),
        ]
    if slot == "rain":
        return [("fill", p) for p in cloud_parts(dy=-1.6, s=0.94)] + [
            ("accent", drop(8.4, 18.6, 0.66)),
            ("accent", drop(12.0, 20.0, 0.66)),
            ("accent", drop(15.6, 18.6, 0.66)),
        ]
    if slot == "heavy_rain":
        return [("fill", p) for p in cloud_parts(dy=-1.8, s=0.94)] + [
            ("accent", drop(7.6, 18.0, 0.62)),
            ("accent", drop(10.6, 20.4, 0.62)),
            ("accent", drop(13.6, 18.0, 0.62)),
            ("accent", drop(16.4, 20.4, 0.62)),
        ]
    if slot == "sleet":
        return [("fill", p) for p in cloud_parts(dy=-1.8, s=0.94)] + [
            ("accent", drop(9.0, 19.0, 0.6)),
            ("accent", flake(15.0, 19.4, 0.9)),
        ]
    if slot == "snow":
        return [("fill", p) for p in cloud_parts(dy=-1.8, s=0.94)] + [
            ("accent", flake(8.6, 19.4, 1.0)),
            ("accent", flake(12.4, 20.8, 1.0)),
            ("accent", flake(16.0, 19.4, 1.0)),
        ]
    if slot == "hail":
        return [("fill", p) for p in cloud_parts(dy=-1.8, s=0.94)] + [
            ("accent", circle(9.2, 19.4, 1.3)),
            ("accent", circle(14.8, 19.4, 1.3)),
        ]
    if slot == "thunderstorm":
        return [("fill", p) for p in cloud_parts(dy=-2.2, s=0.94)] + [("bolt", bolt())]
    raise SystemExit("unknown slot " + slot)


DETAIL = {
    "humidity": [("accent", drop(12, 12, 1.5))],
    "wind": [("stroke", "M4,9.6 L14.4,9.6"), ("stroke", "M4,13.2 L18.4,13.2"), ("stroke", "M4,16.8 L12.4,16.8")],
    "gusts": [("stroke", "M4,8.8 L15.2,8.8"), ("stroke", "M4,13 L18.6,13"), ("stroke", "M7.2,17.2 L15.2,17.2")],
    "rain_chance": [("accent", drop(9.6, 12.4, 1.2)), ("accent", drop(15.4, 12.4, 0.9))],
    "precipitation": [("accent", drop(8.8, 12, 1.0)), ("accent", drop(13.2, 14, 1.0)), ("accent", drop(17, 11, 0.8))],
    "uv": [("accent", circle(12, 12, 3.6))] + [("stroke", p) for k, p in sun_parts(r=3.6, length=1.6)[1:]],
    "temperature": [("stroke", "M12,5.2 a2.4,2.4 0 0 1 2.4,2.4 v7.6 a4.2,4.2 0 1 1 -4.8,0 v-7.6 a2.4,2.4 0 0 1 2.4,-2.4 z")],
    "pressure": [("stroke", circle(12, 12, 7.2)), ("stroke", "M12,12 L15.6,8.6")],
    "visibility": [
        ("stroke", "M3.6,12 C6.4,7.8 9.2,6.4 12,6.4 C14.8,6.4 17.6,7.8 20.4,12 C17.6,16.2 14.8,17.6 12,17.6 C9.2,17.6 6.4,16.2 3.6,12 z"),
        ("accent", circle(12, 12, 2.6)),
    ],
    "dew_point": [("accent", drop(12, 9.6, 1.1)), ("stroke", "M7,18.4 L17,18.4")],
    "cloud_cover": [("fill", p) for p in cloud_parts(dy=0.2, s=0.92)],
}


def render(slot_shapes, palette, style):
    out = []
    for kind, d in slot_shapes:
        if kind == "stroke":
            color = palette["accent"] if style == "clay" else palette["light"]
            out.append(
                f'  <path android:pathData="{d}" android:strokeColor="{color}" '
                f'android:strokeWidth="1.9" android:strokeLineCap="round" android:strokeLineJoin="round"/>'
            )
        elif kind == "bolt":
            out.append(f'  <path android:pathData="{d}" android:fillColor="{palette["bolt"]}"/>')
        elif kind == "accent":
            out.append(f'  <path android:pathData="{d}" android:fillColor="{palette["accent"] if style == "clay" else palette["drop"]}"/>')
        else:
            out.append(f'  <path android:pathData="{d}" android:fillColor="{palette["body"] if style == "glass" else palette["body"]}"/>')
    if style == "glass":
        # A highlight along the top of the body and a cool edge, so the shape reads as glass
        # rather than a flat silhouette.
        out.append('  <path android:pathData="M5.2,7.4 C8.4,4.4 15.6,4.4 18.8,7.4" '
                   'android:strokeColor="#8CFFFFFF" android:strokeWidth="1.5" android:strokeLineCap="round"/>')
    else:
        out.append('  <path android:pathData="M6.2,18.2 C10,19.6 14.4,19.6 17.8,18.2" '
                   'android:strokeColor="#33A08FC0" android:strokeWidth="1.6" android:strokeLineCap="round"/>')
    return (
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
        '    android:width="24dp"\n'
        '    android:height="24dp"\n'
        '    android:viewportWidth="24"\n'
        '    android:viewportHeight="24">\n'
        + "\n".join(out)
        + "\n</vector>\n"
    )


def write(name, slot_shapes, palette, style):
    path = os.path.join(OUT, name + ".xml")
    with open(path, "w") as f:
        f.write(render(slot_shapes, palette, style))
    return path


def main():
    written = []
    for slot in [
        "clear_day", "clear_night", "partly_cloudy_day", "partly_cloudy_night", "cloudy",
        "fog", "drizzle", "rain", "heavy_rain", "sleet", "snow", "hail", "thunderstorm",
    ]:
        written.append(write(f"glass_{slot}", shapes(slot), GLASS, "glass"))
        written.append(write(f"clay_{slot}", shapes(slot), CLAY, "clay"))
    for slot, geo in DETAIL.items():
        written.append(write(f"glass_d_{slot}", geo, GLASS, "glass"))
        written.append(write(f"clay_d_{slot}", geo, CLAY, "clay"))
    print(len(written), "files")


if __name__ == "__main__":
    main()
