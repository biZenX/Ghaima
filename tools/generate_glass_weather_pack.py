"""Generate Ghaima's approved v6 crisp 24-icon Liquid Glass weather & detail icon pack.

Outputs:
- app/src/main/res/drawable-nodpi/glass_*.webp (256x256 transparent WebP)
- Optional 512x512 PNG export when --export-dir is provided.
"""

from pathlib import Path
import argparse
import math
from PIL import Image, ImageDraw, ImageFilter, ImageChops

ROOT = Path(__file__).resolve().parent.parent
RES_NODPI = ROOT / "app" / "src" / "main" / "res" / "drawable-nodpi"
RES_DRAWABLE = ROOT / "app" / "src" / "main" / "res" / "drawable"

SIZE = 512


def lerp(a, b, t):
    return a + (b - a) * t


def vgrad3(size: int, y0: float, y1: float, c0, c1, c2) -> Image.Image:
    strip = Image.new("RGBA", (1, size))
    spx = strip.load()
    span = max(1.0, y1 - y0)
    for y in range(size):
        t = min(1.0, max(0.0, (y - y0) / span))
        if t < 0.5:
            u = t * 2.0
            c = tuple(int(lerp(c0[i], c1[i], u)) for i in range(4))
        else:
            u = (t - 0.5) * 2.0
            c = tuple(int(lerp(c1[i], c2[i], u)) for i in range(4))
        spx[0, y] = c
    return strip.resize((size, size), Image.NEAREST)


def dgrad2(size: int, c0, c1) -> Image.Image:
    half = 128
    img = Image.new("RGBA", (half, half))
    px = img.load()
    for y in range(half):
        ty = y / (half - 1)
        for x in range(half):
            tx = x / (half - 1)
            t = 0.45 * tx + 0.55 * ty
            px[x, y] = tuple(int(lerp(c0[i], c1[i], t)) for i in range(4))
    return img.resize((size, size), Image.BICUBIC)


def draw_thick_polyline(draw: ImageDraw.ImageDraw, pts, width: int, fill=255):
    """Draw a smooth round-capped, round-joined thick polyline on an L mask."""
    r = width / 2.0
    for i in range(len(pts) - 1):
        draw.line([pts[i], pts[i + 1]], fill=fill, width=width)
    for x, y in pts:
        draw.ellipse([x - r, y - r, x + r, y + r], fill=fill)


def make_cloud_mask(size: int, cx: float, cy: float, scale: float) -> Image.Image:
    mask = Image.new("L", (size, size), 0)
    d = ImageDraw.Draw(mask)
    s = scale * size

    bot_y = cy + 0.175 * s
    r_left = 0.132 * s
    r_right = 0.142 * s
    r_top = 0.178 * s

    lx, ly = cx - 0.175 * s, bot_y - r_left
    rx, ry = cx + 0.170 * s, bot_y - r_right
    tx, ty = cx - 0.012 * s, cy - 0.048 * s

    d.rectangle([lx, bot_y - min(r_left, r_right) * 1.38, rx, bot_y], fill=255)
    d.ellipse([lx - r_left, ly - r_left, lx + r_left, ly + r_left], fill=255)
    d.ellipse([rx - r_right, ry - r_right, rx + r_right, ry + r_right], fill=255)
    d.ellipse([tx - r_top, ty - r_top, tx + r_top, ty + r_top], fill=255)
    bx, by, br = cx + 0.118 * s, cy - 0.008 * s, 0.125 * s
    d.ellipse([bx - br, by - br, bx + br, by + br], fill=255)

    mask = mask.filter(ImageFilter.GaussianBlur(size * 0.003))
    mask = mask.point(lambda p: 255 if p > 128 else 0)
    mask = mask.filter(ImageFilter.GaussianBlur(size * 0.0012))
    return mask


def fill_crisp_solid(canvas: Image.Image, mask: Image.Image, fill_img: Image.Image, rim_alpha: int = 165, top_gloss: int = 140):
    size = canvas.size[0]
    body = fill_img.copy()
    body.putalpha(ImageChops.multiply(body.split()[3], mask))
    canvas.alpha_composite(body)

    if top_gloss > 0:
        shifted = Image.new("L", (size, size), 0)
        shifted.paste(mask, (int(size * 0.006), int(size * 0.014)))
        catch = ImageChops.subtract(mask, shifted).filter(ImageFilter.GaussianBlur(size * 0.005))
        gloss = Image.new("RGBA", (size, size), (255, 255, 255, 0))
        gloss.putalpha(ImageChops.multiply(catch.point(lambda p: int(p * (top_gloss / 255.0))), mask))
        canvas.alpha_composite(gloss)

    if rim_alpha > 0:
        eroded = mask.filter(ImageFilter.MinFilter(5))
        edge = ImageChops.subtract(mask, eroded).filter(ImageFilter.GaussianBlur(size * 0.0012))
        rim = Image.new("RGBA", (size, size), (255, 255, 255, 0))
        rim.putalpha(edge.point(lambda p: int(p * (rim_alpha / 255.0))))
        canvas.alpha_composite(rim)


def draw_crisp_glass_cloud(
    canvas: Image.Image,
    mask: Image.Image,
    y_bounds,
    tint_top=(255, 255, 255, 228),
    tint_mid=(224, 240, 255, 198),
    tint_bot=(188, 220, 255, 232),
    bottom_shade=(72, 128, 205, 85),
    rim_alpha: int = 235,
):
    size = canvas.size[0]
    glass = vgrad3(size, y_bounds[0], y_bounds[1], tint_top, tint_mid, tint_bot)

    behind = canvas.filter(ImageFilter.GaussianBlur(size * 0.045))
    b_alpha = behind.split()[3].point(lambda p: int(p * 0.58))
    bleed = behind.copy()
    bleed.putalpha(b_alpha)
    glass.alpha_composite(bleed)

    coat = vgrad3(
        size, y_bounds[0], y_bounds[1],
        (255, 255, 255, 62), (242, 250, 255, 42), (255, 255, 255, 92),
    )
    glass.alpha_composite(coat)

    glass.putalpha(ImageChops.multiply(glass.split()[3], mask))
    canvas.alpha_composite(glass)

    sh_up = Image.new("L", (size, size), 0)
    sh_up.paste(mask, (0, -int(size * 0.018)))
    bot_edge = ImageChops.subtract(mask, sh_up).filter(ImageFilter.GaussianBlur(size * 0.010))
    b_layer = Image.new("RGBA", (size, size), bottom_shade[:3] + (0,))
    b_layer.putalpha(ImageChops.multiply(bot_edge.point(lambda p: int(p * (bottom_shade[3] / 255.0) * 1.5)), mask))
    canvas.alpha_composite(b_layer)

    sh_dn = Image.new("L", (size, size), 0)
    sh_dn.paste(mask, (0, int(size * 0.014)))
    top_edge = ImageChops.subtract(mask, sh_dn).filter(ImageFilter.GaussianBlur(size * 0.005))
    t_layer = Image.new("RGBA", (size, size), (255, 255, 255, 0))
    t_layer.putalpha(ImageChops.multiply(top_edge.point(lambda p: min(255, int(p * 0.92))), mask))
    canvas.alpha_composite(t_layer)

    eroded = mask.filter(ImageFilter.MinFilter(7))
    rim_m = ImageChops.subtract(mask, eroded).filter(ImageFilter.GaussianBlur(size * 0.0012))
    rim_g = vgrad3(
        size, y_bounds[0], y_bounds[1],
        (255, 255, 255, rim_alpha),
        (235, 246, 255, int(rim_alpha * 0.72)),
        (215, 236, 255, int(rim_alpha * 0.55)),
    )
    rim_g.putalpha(ImageChops.multiply(rim_m, rim_g.split()[3]))
    canvas.alpha_composite(rim_g)


def draw_sun(canvas: Image.Image, cx: float, cy: float, r: float):
    mask = Image.new("L", (SIZE, SIZE), 0)
    ImageDraw.Draw(mask).ellipse([cx - r, cy - r, cx + r, cy + r], fill=255)
    mask = mask.filter(ImageFilter.GaussianBlur(SIZE * 0.0014))
    fill = vgrad3(
        SIZE, cy - r, cy + r,
        (255, 238, 88, 255),
        (255, 192, 22, 255),
        (255, 132, 0, 255),
    )
    fill_crisp_solid(canvas, mask, fill, rim_alpha=155, top_gloss=175)


def draw_rayed_sun(canvas: Image.Image, cx: float, cy: float, r_core: float, ray_len: float, rays: int = 8):
    """Sun with crisp radiating capsule rays (used for UV Index)."""
    mask = Image.new("L", (SIZE, SIZE), 0)
    d = ImageDraw.Draw(mask)
    w = int(SIZE * 0.056)
    r_start = r_core + SIZE * 0.055
    r_end = r_start + ray_len
    for i in range(rays):
        ang = i * (2.0 * math.pi / rays)
        p1 = (cx + math.cos(ang) * r_start, cy + math.sin(ang) * r_start)
        p2 = (cx + math.cos(ang) * r_end, cy + math.sin(ang) * r_end)
        draw_thick_polyline(d, [p1, p2], width=w, fill=255)
    mask = mask.filter(ImageFilter.GaussianBlur(1.0))
    rfill = vgrad3(
        SIZE, cy - r_end, cy + r_end,
        (255, 240, 100, 255),
        (255, 186, 24, 255),
        (255, 118, 0, 255),
    )
    fill_crisp_solid(canvas, mask, rfill, rim_alpha=150, top_gloss=140)
    draw_sun(canvas, cx, cy, r_core)


def draw_moon(canvas: Image.Image, cx: float, cy: float, r: float):
    mask = Image.new("L", (SIZE, SIZE), 0)
    md = ImageDraw.Draw(mask)
    md.ellipse([cx - r, cy - r, cx + r, cy + r], fill=255)
    cut_r = r * 0.82
    md.ellipse([cx + r * 0.44 - cut_r, cy - r * 0.24 - cut_r, cx + r * 0.44 + cut_r, cy - r * 0.24 + cut_r], fill=0)
    mask = mask.filter(ImageFilter.GaussianBlur(SIZE * 0.0014))
    fill = vgrad3(
        SIZE, cy - r, cy + r,
        (244, 248, 255, 255),
        (188, 206, 255, 255),
        (124, 154, 245, 255),
    )
    fill_crisp_solid(canvas, mask, fill, rim_alpha=185, top_gloss=160)


def draw_star(canvas: Image.Image, cx: float, cy: float, r: float):
    mask = Image.new("L", (SIZE, SIZE), 0)
    pts = []
    for i in range(8):
        ang = i * math.pi / 4.0
        rad = r if i % 2 == 0 else r * 0.28
        pts.append((cx + math.cos(ang) * rad, cy + math.sin(ang) * rad))
    ImageDraw.Draw(mask).polygon(pts, fill=255)
    mask = mask.filter(ImageFilter.GaussianBlur(1.0))
    fill = vgrad3(SIZE, cy - r, cy + r, (255, 255, 255, 255), (220, 236, 255, 255), (175, 206, 255, 255))
    fill_crisp_solid(canvas, mask, fill, rim_alpha=120, top_gloss=100)


def draw_drop(canvas: Image.Image, dx: float, dy: float, w: float, h: float, tilt: float = -16):
    temp = Image.new("L", (SIZE, SIZE), 0)
    td = ImageDraw.Draw(temp)
    r = w * 0.50
    cy_bot = dy + h * 0.22
    top_pt = (dx, dy - h * 0.52)
    td.ellipse([dx - r, cy_bot - r, dx + r, cy_bot + r], fill=255)
    td.polygon([top_pt, (dx - r * 0.94, cy_bot - r * 0.14), (dx + r * 0.94, cy_bot - r * 0.14)], fill=255)
    dmask = temp.rotate(tilt, center=(dx, dy), resample=Image.BICUBIC).filter(ImageFilter.GaussianBlur(SIZE * 0.0014))
    fill = vgrad3(
        SIZE, dy - h * 0.55, dy + h * 0.55,
        (115, 218, 255, 255),
        (24, 152, 255, 255),
        (0, 102, 238, 255),
    )
    fill_crisp_solid(canvas, dmask, fill, rim_alpha=175, top_gloss=165)


def draw_snowflake(canvas: Image.Image, cx: float, cy: float, r: float):
    mask = Image.new("L", (SIZE, SIZE), 0)
    d = ImageDraw.Draw(mask)
    lw = max(10, int(r * 0.24))
    for i in range(6):
        ang = i * math.pi / 3.0
        x2 = cx + math.cos(ang) * r
        y2 = cy + math.sin(ang) * r
        d.line([(cx, cy), (x2, y2)], fill=255, width=lw)
        bx = cx + math.cos(ang) * (r * 0.60)
        by = cy + math.sin(ang) * (r * 0.60)
        for da in (-0.60, 0.60):
            cx2 = bx + math.cos(ang + da) * (r * 0.34)
            cy2 = by + math.sin(ang + da) * (r * 0.34)
            d.line([(bx, by), (cx2, cy2)], fill=255, width=max(7, lw - 3))
    d.ellipse([cx - lw * 0.75, cy - lw * 0.75, cx + lw * 0.75, cy + lw * 0.75], fill=255)
    mask = mask.filter(ImageFilter.GaussianBlur(1.0))
    fill = vgrad3(SIZE, cy - r, cy + r, (240, 250, 255, 255), (140, 214, 255, 255), (68, 174, 255, 255))
    fill_crisp_solid(canvas, mask, fill, rim_alpha=180, top_gloss=140)


def draw_hailstone(canvas: Image.Image, cx: float, cy: float, r: float):
    mask = Image.new("L", (SIZE, SIZE), 0)
    ImageDraw.Draw(mask).ellipse([cx - r, cy - r, cx + r, cy + r], fill=255)
    mask = mask.filter(ImageFilter.GaussianBlur(1.0))
    fill = vgrad3(SIZE, cy - r, cy + r, (242, 250, 255, 255), (150, 212, 255, 255), (86, 168, 245, 255))
    fill_crisp_solid(canvas, mask, fill, rim_alpha=190, top_gloss=165)


def draw_rain_streak(canvas: Image.Image, dx: float, dy: float, w: float, h: float, tilt: float = -22):
    """Sleek, smooth rounded slanted rain streak matching the soft Liquid Glass cloud aesthetic."""
    temp = Image.new("L", (SIZE, SIZE), 0)
    td = ImageDraw.Draw(temp)
    r = w / 2.0
    td.rounded_rectangle([dx - r, dy - h / 2.0, dx + r, dy + h / 2.0], radius=r, fill=255)
    dmask = temp.rotate(tilt, center=(dx, dy), resample=Image.BICUBIC).filter(ImageFilter.GaussianBlur(SIZE * 0.0014))
    fill = vgrad3(
        SIZE, dy - h * 0.55, dy + h * 0.55,
        (135, 226, 255, 255),
        (30, 156, 255, 255),
        (0, 102, 240, 255),
    )
    fill_crisp_solid(canvas, dmask, fill, rim_alpha=185, top_gloss=175)


def draw_fog_bar(canvas: Image.Image, x0: float, x1: float, y: float, h: float, alpha_scale: float = 1.0):
    """Soft translucent staggered mist bar for Fog (classic horizontal haze layers, not ocean waves)."""
    mask = Image.new("L", (SIZE, SIZE), 0)
    r = h / 2.0
    ImageDraw.Draw(mask).rounded_rectangle([x0, y - r, x1, y + r], radius=r, fill=255)
    mask = mask.filter(ImageFilter.GaussianBlur(1.2))
    a_top = int(235 * alpha_scale)
    a_mid = int(205 * alpha_scale)
    a_bot = int(225 * alpha_scale)
    fill = vgrad3(
        SIZE, y - r, y + r,
        (246, 251, 255, a_top),
        (206, 228, 252, a_mid),
        (180, 212, 248, a_bot),
    )
    fill_crisp_solid(canvas, mask, fill, rim_alpha=int(180 * alpha_scale), top_gloss=int(145 * alpha_scale))


def draw_bolt(canvas: Image.Image, cx: float, cy: float, scale: float = 1.0):
    """Bold, dynamic classic lightning bolt with crisp angled silhouette."""
    s = scale * SIZE
    pts = [
        (cx + 0.045 * s, cy - 0.19 * s),
        (cx - 0.115 * s, cy + 0.015 * s),
        (cx - 0.008 * s, cy + 0.015 * s),
        (cx - 0.075 * s, cy + 0.205 * s),
        (cx + 0.125 * s, cy - 0.032 * s),
        (cx + 0.018 * s, cy - 0.032 * s),
    ]
    mask = Image.new("L", (SIZE, SIZE), 0)
    ImageDraw.Draw(mask).polygon(pts, fill=255)
    mask = mask.filter(ImageFilter.GaussianBlur(1.0))
    fill = vgrad3(
        SIZE, cy - 0.20 * s, cy + 0.21 * s,
        (255, 248, 132, 255),
        (255, 200, 18, 255),
        (255, 130, 0, 255),
    )
    fill_crisp_solid(canvas, mask, fill, rim_alpha=185, top_gloss=175)


def draw_wavy_mist(canvas: Image.Image, x0: float, x1: float, y: float, amp: float, width: int, c0, c1, c2):
    """Smooth sinusoidal mist ribbon for Fog."""
    mask = Image.new("L", (SIZE, SIZE), 0)
    d = ImageDraw.Draw(mask)
    pts = []
    steps = 40
    for i in range(steps + 1):
        t = i / steps
        px = lerp(x0, x1, t)
        py = y + math.sin(t * 2.5 * math.pi) * amp
        pts.append((px, py))
    draw_thick_polyline(d, pts, width=width, fill=255)
    mask = mask.filter(ImageFilter.GaussianBlur(1.0))
    fill = vgrad3(SIZE, y - amp - width, y + amp + width, c0, c1, c2)
    fill_crisp_solid(canvas, mask, fill, rim_alpha=170, top_gloss=145)


def draw_wind_stream(canvas: Image.Image, x0: float, x_end: float, y: float, curl_r: float, curl_up: bool, width: int, c0, c1, c2):
    """Flowing horizontal wind stream ending in a classic curled swirl."""
    mask = Image.new("L", (SIZE, SIZE), 0)
    d = ImageDraw.Draw(mask)
    pts = [(x0, y), (x_end, y)]
    # Smooth circular curl at the right end (270 degrees)
    cy = y - curl_r if curl_up else y + curl_r
    cx = x_end
    steps = 32
    for i in range(1, steps + 1):
        t = i / steps
        if curl_up:
            ang = math.pi / 2.0 - t * (1.52 * math.pi)
        else:
            ang = -math.pi / 2.0 + t * (1.52 * math.pi)
        pts.append((cx + math.cos(ang) * curl_r, cy + math.sin(ang) * curl_r))
    draw_thick_polyline(d, pts, width=width, fill=255)
    mask = mask.filter(ImageFilter.GaussianBlur(1.0))
    y_min = min(p[1] for p in pts) - width
    y_max = max(p[1] for p in pts) + width
    fill = vgrad3(SIZE, y_min, y_max, c0, c1, c2)
    fill_crisp_solid(canvas, mask, fill, rim_alpha=180, top_gloss=150)


def build_all() -> dict[str, Image.Image]:
    icons: dict[str, Image.Image] = {}

    # --- 13 WEATHER ICONS ---
    c = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    draw_sun(c, SIZE * 0.50, SIZE * 0.50, SIZE * 0.36)
    icons["glass_clear_day"] = c

    c = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    draw_moon(c, SIZE * 0.52, SIZE * 0.52, SIZE * 0.34)
    draw_star(c, SIZE * 0.21, SIZE * 0.28, SIZE * 0.068)
    draw_star(c, SIZE * 0.77, SIZE * 0.22, SIZE * 0.048)
    icons["glass_clear_night"] = c

    c = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    draw_sun(c, SIZE * 0.67, SIZE * 0.34, SIZE * 0.24)
    m = make_cloud_mask(SIZE, SIZE * 0.43, SIZE * 0.60, 1.32)
    draw_crisp_glass_cloud(c, m, (SIZE * 0.32, SIZE * 0.84))
    icons["glass_partly_cloudy_day"] = c

    c = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    draw_star(c, SIZE * 0.20, SIZE * 0.26, SIZE * 0.052)
    draw_moon(c, SIZE * 0.67, SIZE * 0.33, SIZE * 0.24)
    m = make_cloud_mask(SIZE, SIZE * 0.43, SIZE * 0.60, 1.32)
    draw_crisp_glass_cloud(
        c, m, (SIZE * 0.32, SIZE * 0.84),
        tint_top=(238, 246, 255, 218), tint_mid=(176, 206, 252, 195), tint_bot=(148, 186, 245, 230),
        bottom_shade=(45, 86, 168, 95),
    )
    icons["glass_partly_cloudy_night"] = c

    c = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    mb = make_cloud_mask(SIZE, SIZE * 0.63, SIZE * 0.41, 0.96)
    draw_crisp_glass_cloud(
        c, mb, (SIZE * 0.20, SIZE * 0.59),
        tint_top=(222, 240, 255, 208), tint_mid=(156, 204, 255, 192), tint_bot=(126, 184, 250, 218),
        rim_alpha=195,
    )
    mf = make_cloud_mask(SIZE, SIZE * 0.42, SIZE * 0.60, 1.32)
    draw_crisp_glass_cloud(c, mf, (SIZE * 0.32, SIZE * 0.84))
    icons["glass_cloudy"] = c

    # Fog: soft, organized dense mist/fog bank (cloudy & atmospheric, not rigid glossy bars)
    c = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    # Soft atmospheric mist glow bed
    bed = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    bd = ImageDraw.Draw(bed)
    bd.ellipse([SIZE * 0.10, SIZE * 0.24, SIZE * 0.90, SIZE * 0.84], fill=(212, 232, 255, 95))
    bed = bed.filter(ImageFilter.GaussianBlur(SIZE * 0.065))
    c.alpha_composite(bed)

    # Upper soft misty cloud bank (feathered bottom so it melts into the fog layers!)
    m_top = make_cloud_mask(SIZE, SIZE * 0.50, SIZE * 0.42, 1.24)
    # Soften the cloud edges slightly so it feels misty and dense rather than hard glass
    m_soft = m_top.filter(ImageFilter.GaussianBlur(SIZE * 0.012))
    # Fade the bottom of the cloud smoothly into the mist
    fade_strip = Image.new("L", (1, SIZE), 255)
    fpx = fade_strip.load()
    for y in range(SIZE):
        if y > int(SIZE * 0.50):
            t = min(1.0, (y - SIZE * 0.50) / (SIZE * 0.16))
            fpx[0, y] = int(255 * (1.0 - 0.72 * t))
    fade_mask = fade_strip.resize((SIZE, SIZE), Image.NEAREST)
    m_misty = ImageChops.multiply(m_soft, fade_mask)
    cloud_fill = vgrad3(
        SIZE, SIZE * 0.16, SIZE * 0.66,
        (244, 250, 255, 228),
        (214, 232, 252, 195),
        (186, 214, 246, 150),
    )
    cloud_fill.putalpha(ImageChops.multiply(cloud_fill.split()[3], m_misty))
    c.alpha_composite(cloud_fill)

    # 3 neat, soft-feathered drifting mist banks beneath/overlapping the cloud base
    for x0, x1, y, h, blur_r, alpha in [
        (0.10, 0.84, 0.58, 0.088, 0.016, 205),
        (0.18, 0.90, 0.71, 0.086, 0.018, 180),
        (0.14, 0.76, 0.83, 0.080, 0.020, 145),
    ]:
        bm = Image.new("L", (SIZE, SIZE), 0)
        rr = (SIZE * h) / 2.0
        ImageDraw.Draw(bm).rounded_rectangle(
            [SIZE * x0, SIZE * y - rr, SIZE * x1, SIZE * y + rr],
            radius=rr,
            fill=alpha,
        )
        bm = bm.filter(ImageFilter.GaussianBlur(SIZE * blur_r))
        layer = vgrad3(
            SIZE, SIZE * y - rr, SIZE * y + rr,
            (242, 249, 255, 255),
            (215, 234, 254, 255),
            (188, 216, 248, 255),
        )
        layer.putalpha(bm)
        c.alpha_composite(layer)
    icons["glass_fog"] = c

    # Drizzle: cloud + 2 smooth slanted rounded rain streaks
    c = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    m = make_cloud_mask(SIZE, SIZE * 0.50, SIZE * 0.40, 1.28)
    draw_crisp_glass_cloud(c, m, (SIZE * 0.14, SIZE * 0.62))
    draw_rain_streak(c, SIZE * 0.37, SIZE * 0.78, SIZE * 0.062, SIZE * 0.135)
    draw_rain_streak(c, SIZE * 0.61, SIZE * 0.80, SIZE * 0.062, SIZE * 0.135)
    icons["glass_drizzle"] = c

    # Rain: cloud + 3 staggered smooth slanted rain streaks
    c = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    m = make_cloud_mask(SIZE, SIZE * 0.50, SIZE * 0.38, 1.28)
    draw_crisp_glass_cloud(
        c, m, (SIZE * 0.12, SIZE * 0.60),
        tint_top=(244, 250, 255, 225), tint_mid=(198, 226, 255, 205), tint_bot=(160, 204, 252, 232),
    )
    draw_rain_streak(c, SIZE * 0.30, SIZE * 0.75, SIZE * 0.064, SIZE * 0.165)
    draw_rain_streak(c, SIZE * 0.50, SIZE * 0.82, SIZE * 0.064, SIZE * 0.175)
    draw_rain_streak(c, SIZE * 0.70, SIZE * 0.75, SIZE * 0.064, SIZE * 0.165)
    icons["glass_rain"] = c

    # Heavy rain: deeper storm cloud + 4 bold slanted rain streaks
    c = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    m = make_cloud_mask(SIZE, SIZE * 0.50, SIZE * 0.36, 1.28)
    draw_crisp_glass_cloud(
        c, m, (SIZE * 0.10, SIZE * 0.58),
        tint_top=(232, 244, 255, 225), tint_mid=(170, 206, 250, 210), tint_bot=(132, 180, 242, 235),
    )
    for dx, dy in [(0.22, 0.73), (0.40, 0.83), (0.58, 0.73), (0.76, 0.83)]:
        draw_rain_streak(c, SIZE * dx, SIZE * dy, SIZE * 0.066, SIZE * 0.195)
    icons["glass_heavy_rain"] = c

    # Sleet: cloud + smooth slanted rain streak + crisp snowflake
    c = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    m = make_cloud_mask(SIZE, SIZE * 0.50, SIZE * 0.38, 1.28)
    draw_crisp_glass_cloud(c, m, (SIZE * 0.12, SIZE * 0.60))
    draw_rain_streak(c, SIZE * 0.33, SIZE * 0.78, SIZE * 0.064, SIZE * 0.165)
    draw_snowflake(c, SIZE * 0.63, SIZE * 0.79, SIZE * 0.095)
    icons["glass_sleet"] = c

    c = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    m = make_cloud_mask(SIZE, SIZE * 0.50, SIZE * 0.38, 1.26)
    draw_crisp_glass_cloud(c, m, (SIZE * 0.12, SIZE * 0.60))
    draw_snowflake(c, SIZE * 0.30, SIZE * 0.75, SIZE * 0.088)
    draw_snowflake(c, SIZE * 0.52, SIZE * 0.84, SIZE * 0.094)
    draw_snowflake(c, SIZE * 0.72, SIZE * 0.74, SIZE * 0.082)
    icons["glass_snow"] = c

    c = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    m = make_cloud_mask(SIZE, SIZE * 0.50, SIZE * 0.40, 1.28)
    draw_crisp_glass_cloud(
        c, m, (SIZE * 0.14, SIZE * 0.62),
        tint_top=(236, 246, 255, 225), tint_mid=(180, 214, 252, 208), tint_bot=(146, 192, 246, 232),
    )
    draw_hailstone(c, SIZE * 0.31, SIZE * 0.75, SIZE * 0.058)
    draw_hailstone(c, SIZE * 0.50, SIZE * 0.83, SIZE * 0.066)
    draw_hailstone(c, SIZE * 0.69, SIZE * 0.75, SIZE * 0.058)
    icons["glass_hail"] = c

    # Thunderstorm: prominent bold golden lightning bolt shooting cleanly out of a deep storm cloud
    c = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    draw_bolt(c, SIZE * 0.51, SIZE * 0.70, scale=1.18)
    m = make_cloud_mask(SIZE, SIZE * 0.50, SIZE * 0.36, 1.30)
    draw_crisp_glass_cloud(
        c, m, (SIZE * 0.10, SIZE * 0.58),
        tint_top=(232, 242, 255, 224), tint_mid=(162, 196, 244, 205), tint_bot=(126, 168, 232, 230),
    )
    icons["glass_thunderstorm"] = c

    # --- 11 DETAIL ICONS (semantically clear & unmistakable!) ---
    # 1. Humidity: droplet with crisp % glyph inside
    c = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    draw_drop(c, SIZE * 0.50, SIZE * 0.52, SIZE * 0.54, SIZE * 0.82, tilt=0)
    pmask = Image.new("L", (SIZE, SIZE), 0)
    pd = ImageDraw.Draw(pmask)
    # % diagonal bar + two circles
    draw_thick_polyline(pd, [(SIZE * 0.40, SIZE * 0.70), (SIZE * 0.60, SIZE * 0.46)], width=int(SIZE * 0.044), fill=255)
    r_dot = SIZE * 0.048
    pd.ellipse([SIZE * 0.42 - r_dot, SIZE * 0.50 - r_dot, SIZE * 0.42 + r_dot, SIZE * 0.50 + r_dot], fill=255)
    pd.ellipse([SIZE * 0.58 - r_dot, SIZE * 0.66 - r_dot, SIZE * 0.58 + r_dot, SIZE * 0.66 + r_dot], fill=255)
    pmask = pmask.filter(ImageFilter.GaussianBlur(0.8))
    p_layer = Image.new("RGBA", (SIZE, SIZE), (255, 255, 255, 240))
    p_layer.putalpha(pmask)
    c.alpha_composite(p_layer)
    icons["glass_d_humidity"] = c

    # 2. Wind: 3 graceful curled wind streams!
    c = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    w_col = ((245, 252, 255, 255), (175, 222, 255, 250), (110, 188, 255, 255))
    draw_wind_stream(c, SIZE * 0.12, SIZE * 0.60, SIZE * 0.36, SIZE * 0.095, True, int(SIZE * 0.068), *w_col)
    draw_wind_stream(c, SIZE * 0.08, SIZE * 0.76, SIZE * 0.54, SIZE * 0.095, True, int(SIZE * 0.068), *w_col)
    draw_wind_stream(c, SIZE * 0.16, SIZE * 0.66, SIZE * 0.70, SIZE * 0.088, False, int(SIZE * 0.064), *w_col)
    icons["glass_d_wind"] = c

    # 3. Gusts: energetic cyan-blue wind curls with speed dash
    c = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    g_col = ((145, 228, 255, 255), (36, 162, 255, 255), (0, 110, 240, 255))
    draw_wind_stream(c, SIZE * 0.08, SIZE * 0.74, SIZE * 0.38, SIZE * 0.108, True, int(SIZE * 0.072), *g_col)
    draw_wind_stream(c, SIZE * 0.14, SIZE * 0.78, SIZE * 0.62, SIZE * 0.112, False, int(SIZE * 0.072), *w_col)
    # Leading speed dash
    dmask = Image.new("L", (SIZE, SIZE), 0)
    draw_thick_polyline(ImageDraw.Draw(dmask), [(SIZE * 0.08, SIZE * 0.80), (SIZE * 0.36, SIZE * 0.80)], width=int(SIZE * 0.060), fill=255)
    fill_crisp_solid(c, dmask, vgrad3(SIZE, SIZE * 0.74, SIZE * 0.86, *g_col), rim_alpha=160, top_gloss=140)
    icons["glass_d_gusts"] = c

    # 4. Rain chance: cloud + single prominent raindrop
    c = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    m = make_cloud_mask(SIZE, SIZE * 0.50, SIZE * 0.40, 1.24)
    draw_crisp_glass_cloud(c, m, (SIZE * 0.14, SIZE * 0.62))
    draw_drop(c, SIZE * 0.50, SIZE * 0.78, SIZE * 0.11, SIZE * 0.22, tilt=0)
    icons["glass_d_rain_chance"] = c

    # 5. Precipitation: twin falling rain droplets
    c = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    draw_drop(c, SIZE * 0.34, SIZE * 0.42, SIZE * 0.26, SIZE * 0.44, tilt=0)
    draw_drop(c, SIZE * 0.64, SIZE * 0.60, SIZE * 0.32, SIZE * 0.54, tilt=0)
    icons["glass_d_precipitation"] = c

    # 6. UV Index: radiant golden sun WITH 8 crisp sun rays (clearly distinct from clear_day!)
    c = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    draw_rayed_sun(c, SIZE * 0.50, SIZE * 0.50, r_core=SIZE * 0.21, ray_len=SIZE * 0.11, rays=8)
    icons["glass_d_uv"] = c

    # 7. Temperature: glass thermometer + vivid red-orange mercury
    c = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    tmask = Image.new("L", (SIZE, SIZE), 0)
    td = ImageDraw.Draw(tmask)
    td.rounded_rectangle([SIZE * 0.38, SIZE * 0.08, SIZE * 0.62, SIZE * 0.70], radius=SIZE * 0.12, fill=255)
    td.ellipse([SIZE * 0.26, SIZE * 0.50, SIZE * 0.74, SIZE * 0.94], fill=255)
    tmask = tmask.filter(ImageFilter.GaussianBlur(1.2))
    draw_crisp_glass_cloud(c, tmask, (SIZE * 0.08, SIZE * 0.94))
    mmask = Image.new("L", (SIZE, SIZE), 0)
    md = ImageDraw.Draw(mmask)
    md.rounded_rectangle([SIZE * 0.445, SIZE * 0.32, SIZE * 0.555, SIZE * 0.70], radius=SIZE * 0.055, fill=255)
    md.ellipse([SIZE * 0.355, SIZE * 0.58, SIZE * 0.645, SIZE * 0.86], fill=255)
    mmask = mmask.filter(ImageFilter.GaussianBlur(1.0))
    mfill = vgrad3(SIZE, SIZE * 0.32, SIZE * 0.86, (255, 178, 48, 255), (255, 92, 42, 255), (235, 36, 54, 255))
    fill_crisp_solid(c, mmask, mfill, rim_alpha=140, top_gloss=160)
    icons["glass_d_temperature"] = c

    # 8. Pressure: true barometer gauge (270° open arc + dial ticks + pointed needle)
    c = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    arc_mask = Image.new("L", (SIZE, SIZE), 0)
    ad = ImageDraw.Draw(arc_mask)
    cx, cy, r_arc = SIZE * 0.50, SIZE * 0.54, SIZE * 0.35
    arc_pts = []
    # Arc from 135° (bottom-left) clockwise to 405° (bottom-right) -> 270° barometer dial
    for i in range(48):
        ang = math.radians(135.0 + (270.0 * i / 47.0))
        arc_pts.append((cx + math.cos(ang) * r_arc, cy + math.sin(ang) * r_arc))
    draw_thick_polyline(ad, arc_pts, width=int(SIZE * 0.075), fill=255)
    # 5 crisp gauge tick marks around the inside of the arc
    for deg in (160, 215, 270, 325, 380):
        ang = math.radians(deg)
        p1 = (cx + math.cos(ang) * (r_arc - SIZE * 0.115), cy + math.sin(ang) * (r_arc - SIZE * 0.115))
        p2 = (cx + math.cos(ang) * (r_arc - SIZE * 0.055), cy + math.sin(ang) * (r_arc - SIZE * 0.055))
        draw_thick_polyline(ad, [p1, p2], width=int(SIZE * 0.032), fill=255)
    arc_mask = arc_mask.filter(ImageFilter.GaussianBlur(1.0))
    draw_crisp_glass_cloud(c, arc_mask, (SIZE * 0.14, SIZE * 0.88))

    # Pointed blue barometer needle + center hub
    nmask = Image.new("L", (SIZE, SIZE), 0)
    nd = ImageDraw.Draw(nmask)
    tip = (cx + SIZE * 0.21, cy - SIZE * 0.21)
    perp_x, perp_y = SIZE * 0.032, SIZE * 0.032
    nd.polygon([tip, (cx - perp_x, cy - perp_y), (cx + perp_x, cy + perp_y)], fill=255)
    nd.ellipse([cx - SIZE * 0.085, cy - SIZE * 0.085, cx + SIZE * 0.085, cy + SIZE * 0.085], fill=255)
    nmask = nmask.filter(ImageFilter.GaussianBlur(1.0))
    nfill = vgrad3(SIZE, SIZE * 0.28, SIZE * 0.66, (105, 204, 255, 255), (24, 134, 255, 255), (0, 86, 224, 255))
    fill_crisp_solid(c, nmask, nfill, rim_alpha=165, top_gloss=155)
    icons["glass_d_pressure"] = c

    # 9. Visibility: frosted glass eye with cobalt iris, deep pupil, and bright catchlight
    c = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    emask = Image.new("L", (SIZE, SIZE), 0)
    pts = []
    for i in range(64):
        t = i / 63.0
        pts.append((SIZE * (0.06 + 0.88 * t), SIZE * (0.50 - 0.27 * math.sin(math.pi * t))))
    for i in range(64):
        t = 1.0 - i / 63.0
        pts.append((SIZE * (0.06 + 0.88 * t), SIZE * (0.50 + 0.27 * math.sin(math.pi * t))))
    ImageDraw.Draw(emask).polygon(pts, fill=255)
    emask = emask.filter(ImageFilter.GaussianBlur(1.2))
    draw_crisp_glass_cloud(c, emask, (SIZE * 0.23, SIZE * 0.77))

    # Cobalt iris
    imask = Image.new("L", (SIZE, SIZE), 0)
    ImageDraw.Draw(imask).ellipse([SIZE * 0.34, SIZE * 0.34, SIZE * 0.66, SIZE * 0.66], fill=255)
    imask = imask.filter(ImageFilter.GaussianBlur(1.0))
    ifill = vgrad3(SIZE, SIZE * 0.34, SIZE * 0.66, (92, 200, 255, 255), (24, 132, 255, 255), (8, 78, 210, 255))
    fill_crisp_solid(c, imask, ifill, rim_alpha=165, top_gloss=150)

    # Deep navy pupil + crisp white catchlight dot
    pmask = Image.new("L", (SIZE, SIZE), 0)
    ImageDraw.Draw(pmask).ellipse([SIZE * 0.425, SIZE * 0.425, SIZE * 0.575, SIZE * 0.575], fill=255)
    p_img = Image.new("RGBA", (SIZE, SIZE), (10, 26, 72, 255))
    p_img.putalpha(pmask)
    c.alpha_composite(p_img)
    glint = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    ImageDraw.Draw(glint).ellipse([SIZE * 0.51, SIZE * 0.40, SIZE * 0.59, SIZE * 0.48], fill=(255, 255, 255, 245))
    c.alpha_composite(glint)
    icons["glass_d_visibility"] = c

    # 10. Dew point: mini frosted thermometer + crisp blue dew droplet side-by-side!
    c = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    tmask = Image.new("L", (SIZE, SIZE), 0)
    td = ImageDraw.Draw(tmask)
    td.rounded_rectangle([SIZE * 0.22, SIZE * 0.12, SIZE * 0.42, SIZE * 0.68], radius=SIZE * 0.10, fill=255)
    td.ellipse([SIZE * 0.13, SIZE * 0.52, SIZE * 0.51, SIZE * 0.90], fill=255)
    tmask = tmask.filter(ImageFilter.GaussianBlur(1.2))
    draw_crisp_glass_cloud(c, tmask, (SIZE * 0.12, SIZE * 0.90))
    mmask = Image.new("L", (SIZE, SIZE), 0)
    md = ImageDraw.Draw(mmask)
    md.rounded_rectangle([SIZE * 0.275, SIZE * 0.36, SIZE * 0.365, SIZE * 0.68], radius=SIZE * 0.045, fill=255)
    md.ellipse([SIZE * 0.205, SIZE * 0.59, SIZE * 0.435, SIZE * 0.82], fill=255)
    mmask = mmask.filter(ImageFilter.GaussianBlur(1.0))
    mfill = vgrad3(SIZE, SIZE * 0.36, SIZE * 0.82, (115, 218, 255, 255), (28, 152, 255, 255), (0, 102, 238, 255))
    fill_crisp_solid(c, mmask, mfill, rim_alpha=140, top_gloss=150)
    # Crisp dew droplet beside thermometer
    draw_drop(c, SIZE * 0.72, SIZE * 0.62, SIZE * 0.28, SIZE * 0.48, tilt=0)
    icons["glass_d_dew_point"] = c

    # 11. Cloud cover: crisp frosted cloud
    c = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    m = make_cloud_mask(SIZE, SIZE * 0.50, SIZE * 0.54, 1.38)
    draw_crisp_glass_cloud(c, m, (SIZE * 0.24, SIZE * 0.79))
    icons["glass_d_cloud_cover"] = c

    return icons


def make_contact_sheet(icons: dict[str, Image.Image], out_path: Path):
    cols = 6
    rows = 4
    cell = 180
    pad = 24
    W = cols * cell + pad * 2
    H = rows * cell + pad * 2
    sheet = dgrad2(max(W, H), (14, 30, 68, 255), (26, 68, 134, 255)).crop((0, 0, W, H))

    names = list(icons.keys())
    for idx, name in enumerate(names):
        r, c = divmod(idx, cols)
        x0 = pad + c * cell
        y0 = pad + r * cell
        tile = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        ImageDraw.Draw(tile).rounded_rectangle(
            [x0 + 8, y0 + 8, x0 + cell - 8, y0 + cell - 8],
            radius=24, fill=(255, 255, 255, 22), outline=(255, 255, 255, 42), width=1,
        )
        sheet.alpha_composite(tile)
        ic = icons[name].resize((112, 112), Image.LANCZOS)
        sheet.alpha_composite(ic, (x0 + (cell - 112) // 2, y0 + 18))
        short = name.replace("glass_d_", "").replace("glass_", "")
        draw = ImageDraw.Draw(sheet)
        tb = draw.textbbox((0, 0), short)
        tw = tb[2] - tb[0]
        draw.text((x0 + (cell - tw) // 2, y0 + cell - 34), short, fill=(224, 236, 255, 240))

    sheet.convert("RGB").save(out_path, "PNG", optimize=True)
    print(f"Saved contact sheet: {out_path}")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--export-dir", type=Path, default=None, help="Optional directory to export 512px PNGs")
    args = parser.parse_args()

    RES_NODPI.mkdir(parents=True, exist_ok=True)
    all_icons = build_all()
    for name, img in all_icons.items():
        old_xml = RES_DRAWABLE / f"{name}.xml"
        if old_xml.exists():
            old_xml.unlink()
        img.resize((256, 256), Image.LANCZOS).save(
            RES_NODPI / f"{name}.webp", "WEBP", quality=92, method=6
        )
        if args.export_dir is not None:
            sub = "details" if "_d_" in name else "weather"
            out_dir = args.export_dir / "icons" / sub
            out_dir.mkdir(parents=True, exist_ok=True)
            img.save(out_dir / f"{name}.png", "PNG")

    print(f"Generated {len(all_icons)} approved v6 Liquid Glass icons in {RES_NODPI}")
    if args.export_dir is not None:
        make_contact_sheet(all_icons, args.export_dir / "preview-sheet.png")
        print(f"Exported 512px PNGs and preview-sheet.png to {args.export_dir}")


if __name__ == "__main__":
    main()