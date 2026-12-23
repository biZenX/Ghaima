"""Generate Ghaima's 24-icon Figma Liquid Glass weather & detail icon pack.

Outputs:
- app/src/main/res/drawable-nodpi/glass_*.webp (256x256 transparent WebP for Compose & Glance widgets)
- Optionally exports 512x512 PNGs to an external standalone repo directory when --export-dir is passed.
"""

from pathlib import Path
import argparse
import math
from PIL import Image, ImageDraw, ImageFilter, ImageChops

ROOT = Path(__file__).resolve().parent.parent
RES_NODPI = ROOT / "app" / "src" / "main" / "res" / "drawable-nodpi"
RES_DRAWABLE = ROOT / "app" / "src" / "main" / "res" / "drawable"

SIZE = 512  # master transparent canvas


def lerp(a, b, t):
    return a + (b - a) * t


def make_vertical_3stop(size: int, y0: float, y1: float, top_rgba, mid_rgba, bot_rgba) -> Image.Image:
    strip = Image.new("RGBA", (1, size))
    spx = strip.load()
    span = max(1.0, y1 - y0)
    for y in range(size):
        t = min(1.0, max(0.0, (y - y0) / span))
        if t < 0.52:
            u = t / 0.52
            c = tuple(int(lerp(top_rgba[i], mid_rgba[i], u)) for i in range(4))
        else:
            u = (t - 0.52) / 0.48
            c = tuple(int(lerp(mid_rgba[i], bot_rgba[i], u)) for i in range(4))
        spx[0, y] = c
    return strip.resize((size, size), Image.NEAREST)


def make_smooth_cloud_mask(size: int, cx: float, cy: float, scale: float) -> Image.Image:
    mask = Image.new("L", (size, size), 0)
    d = ImageDraw.Draw(mask)
    s = scale * size

    bot_y = cy + 0.165 * s
    r_left = 0.125 * s
    r_right = 0.135 * s
    r_top = 0.168 * s

    lx, ly = cx - 0.170 * s, bot_y - r_left
    rx, ry = cx + 0.165 * s, bot_y - r_right
    tx, ty = cx - 0.010 * s, cy - 0.045 * s

    d.rectangle([lx, bot_y - min(r_left, r_right) * 1.35, rx, bot_y], fill=255)
    d.ellipse([lx - r_left, ly - r_left, lx + r_left, ly + r_left], fill=255)
    d.ellipse([rx - r_right, ry - r_right, rx + r_right, ry + r_right], fill=255)
    d.ellipse([tx - r_top, ty - r_top, tx + r_top, ty + r_top], fill=255)
    bx, by, br = cx + 0.115 * s, cy - 0.005 * s, 0.118 * s
    d.ellipse([bx - br, by - br, bx + br, by + br], fill=255)

    mask = mask.filter(ImageFilter.GaussianBlur(size * 0.0045))
    mask = mask.point(lambda p: 255 if p > 125 else 0)
    mask = mask.filter(ImageFilter.GaussianBlur(size * 0.0018))
    return mask


def apply_liquid_glass_shape(
    canvas: Image.Image,
    mask: Image.Image,
    y_bounds,
    base_top=(232, 244, 255, 195),
    base_mid=(170, 212, 252, 165),
    base_bot=(235, 246, 255, 222),
    rim_rgb=(255, 255, 255),
    disp_rgb=(150, 218, 255),
    shadow_alpha: float = 0.18,
    rim_strength: float = 1.0,
    blur_ratio: float = 0.055,
):
    """Render a standalone transparent-background Figma Liquid Glass shape:
    - Picks up blurred color bleed from anything already drawn behind it (sun/moon/lightning/rain)
    - Translucent sky-white frosted glass body that reads clearly on both light & dark backgrounds
    - Delicate top white specular inner shadow (Step 05) + razor-thin glass hairline rim
    """
    size = canvas.size[0]

    # 1. Soft ambient drop shadow
    if shadow_alpha > 0:
        sh_mask = mask.filter(ImageFilter.GaussianBlur(size * 0.032))
        sh = Image.new("RGBA", (size, size), (8, 32, 84, 0))
        sh.putalpha(sh_mask.point(lambda p: int(p * shadow_alpha)))
        canvas.alpha_composite(sh, (0, int(size * 0.022)))

    # 2. Frosted glass fill: start with blurred underlying elements + translucent frosted sky-white glass gradient
    glass = make_vertical_3stop(size, y_bounds[0], y_bounds[1], base_top, base_mid, base_bot)

    # Color bleed from elements behind the glass (sun/moon/bolt/back-cloud)
    behind_blur = canvas.filter(ImageFilter.GaussianBlur(size * blur_ratio))
    # Blend behind_blur softly over glass where behind_blur has alpha
    b_alpha = behind_blur.split()[3].point(lambda p: int(p * 0.65))
    bleed = behind_blur.copy()
    bleed.putalpha(b_alpha)
    glass.alpha_composite(bleed)

    # Second light frost veil on top so the bleed stays dreamy and frosted
    frost_veil = make_vertical_3stop(
        size, y_bounds[0], y_bounds[1],
        (255, 255, 255, 42), (242, 250, 255, 68), (255, 255, 255, 108),
    )
    glass.alpha_composite(frost_veil)

    # Clip glass to silhouette
    g_a = ImageChops.multiply(glass.split()[3], mask)
    glass.putalpha(g_a)
    canvas.alpha_composite(glass)

    # 3. Subtle chromatic dispersion edge band
    thin_inner = mask.filter(ImageFilter.MinFilter(9)).filter(ImageFilter.GaussianBlur(size * 0.007))
    disp_band = ImageChops.subtract(mask, thin_inner)
    disp = Image.new("RGBA", (size, size), disp_rgb + (0,))
    disp.putalpha(ImageChops.multiply(disp_band.point(lambda p: int(p * 0.30 * rim_strength)), mask))
    canvas.alpha_composite(disp)

    # 4. Step 05 delicate top white specular inner highlight
    shifted_down = Image.new("L", (size, size), 0)
    shifted_down.paste(mask, (0, int(size * 0.011)))
    top_catch = ImageChops.subtract(mask, shifted_down).filter(ImageFilter.GaussianBlur(size * 0.006))
    top_light = Image.new("RGBA", (size, size), rim_rgb + (0,))
    top_light.putalpha(
        ImageChops.multiply(top_catch.point(lambda p: min(255, int(p * 0.85 * rim_strength))), mask)
    )
    canvas.alpha_composite(top_light)

    # 5. Razor-thin luminous glass hairline border
    eroded_1 = mask.filter(ImageFilter.MinFilter(3))
    hairline = ImageChops.subtract(mask, eroded_1).filter(ImageFilter.GaussianBlur(size * 0.0014))
    hair_grad = make_vertical_3stop(
        size, y_bounds[0], y_bounds[1],
        rim_rgb + (int(195 * rim_strength),),
        rim_rgb + (int(115 * rim_strength),),
        rim_rgb + (int(78 * rim_strength),),
    )
    hair_grad.putalpha(ImageChops.multiply(hairline, hair_grad.split()[3]))
    canvas.alpha_composite(hair_grad)


def draw_sun(canvas: Image.Image, cx: float, cy: float, r: float):
    # Soft golden bloom
    bloom = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    br = r * 1.65
    ImageDraw.Draw(bloom).ellipse([cx - br, cy - br, cx + br, cy + br], fill=(255, 224, 72, 130))
    bloom = bloom.filter(ImageFilter.GaussianBlur(r * 0.50))
    canvas.alpha_composite(bloom)

    mask = Image.new("L", (SIZE, SIZE), 0)
    ImageDraw.Draw(mask).ellipse([cx - r, cy - r, cx + r, cy + r], fill=255)
    mask = mask.filter(ImageFilter.GaussianBlur(SIZE * 0.002))

    apply_liquid_glass_shape(
        canvas, mask, (cy - r, cy + r),
        base_top=(255, 246, 135, 248),
        base_mid=(255, 206, 48, 245),
        base_bot=(255, 148, 22, 248),
        rim_rgb=(255, 252, 215),
        disp_rgb=(255, 220, 110),
        shadow_alpha=0.14,
        rim_strength=0.9,
        blur_ratio=0.02,
    )


def draw_moon(canvas: Image.Image, cx: float, cy: float, r: float):
    mask = Image.new("L", (SIZE, SIZE), 0)
    md = ImageDraw.Draw(mask)
    md.ellipse([cx - r, cy - r, cx + r, cy + r], fill=255)
    cut_r = r * 0.84
    md.ellipse([cx + r * 0.42 - cut_r, cy - r * 0.24 - cut_r, cx + r * 0.42 + cut_r, cy - r * 0.24 + cut_r], fill=0)
    mask = mask.filter(ImageFilter.GaussianBlur(SIZE * 0.002))

    # Cool lavender glow
    glow_m = mask.filter(ImageFilter.GaussianBlur(r * 0.48))
    glow = Image.new("RGBA", (SIZE, SIZE), (180, 206, 255, 0))
    glow.putalpha(glow_m.point(lambda p: int(p * 0.65)))
    canvas.alpha_composite(glow)

    apply_liquid_glass_shape(
        canvas, mask, (cy - r, cy + r),
        base_top=(242, 248, 255, 242),
        base_mid=(198, 216, 255, 232),
        base_bot=(154, 182, 248, 240),
        rim_rgb=(255, 255, 255),
        disp_rgb=(176, 204, 255),
        shadow_alpha=0.14,
        rim_strength=0.95,
        blur_ratio=0.02,
    )


def draw_sparkle(canvas: Image.Image, cx: float, cy: float, r: float):
    layer = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    pts = []
    for i in range(8):
        ang = i * math.pi / 4.0
        rad = r if i % 2 == 0 else r * 0.25
        pts.append((cx + math.cos(ang) * rad, cy + math.sin(ang) * rad))
    ImageDraw.Draw(layer).polygon(pts, fill=(235, 244, 255, 235))
    glow = layer.filter(ImageFilter.GaussianBlur(r * 0.35))
    canvas.alpha_composite(glow)
    canvas.alpha_composite(layer)


def draw_teardrop(canvas: Image.Image, dx: float, dy: float, w: float, h: float, tilt: float = -18):
    temp = Image.new("L", (SIZE, SIZE), 0)
    td = ImageDraw.Draw(temp)
    r = w * 0.50
    cy_bot = dy + h * 0.22
    top_pt = (dx, dy - h * 0.52)
    td.ellipse([dx - r, cy_bot - r, dx + r, cy_bot + r], fill=255)
    td.polygon([top_pt, (dx - r * 0.94, cy_bot - r * 0.15), (dx + r * 0.94, cy_bot - r * 0.15)], fill=255)
    dmask = temp.rotate(tilt, center=(dx, dy), resample=Image.BICUBIC).filter(ImageFilter.GaussianBlur(SIZE * 0.0018))

    apply_liquid_glass_shape(
        canvas, dmask, (dy - h * 0.55, dy + h * 0.55),
        base_top=(155, 224, 255, 230),
        base_mid=(68, 172, 255, 228),
        base_bot=(168, 228, 255, 240),
        rim_rgb=(240, 252, 255),
        disp_rgb=(90, 198, 255),
        shadow_alpha=0.14,
        rim_strength=0.95,
        blur_ratio=0.02,
    )


def draw_snowflake(canvas: Image.Image, cx: float, cy: float, r: float):
    mask = Image.new("L", (SIZE, SIZE), 0)
    d = ImageDraw.Draw(mask)
    lw = max(6, int(r * 0.22))
    for i in range(6):
        ang = i * math.pi / 3.0
        x2 = cx + math.cos(ang) * r
        y2 = cy + math.sin(ang) * r
        d.line([(cx, cy), (x2, y2)], fill=255, width=lw)
        # Small chevrons
        bx = cx + math.cos(ang) * (r * 0.62)
        by = cy + math.sin(ang) * (r * 0.62)
        for da in (-0.58, 0.58):
            cx2 = bx + math.cos(ang + da) * (r * 0.30)
            cy2 = by + math.sin(ang + da) * (r * 0.30)
            d.line([(bx, by), (cx2, cy2)], fill=255, width=max(4, lw - 2))
    d.ellipse([cx - lw * 0.7, cy - lw * 0.7, cx + lw * 0.7, cy + lw * 0.7], fill=255)
    mask = mask.filter(ImageFilter.GaussianBlur(1.2))
    apply_liquid_glass_shape(
        canvas, mask, (cy - r, cy + r),
        base_top=(235, 248, 255, 238),
        base_mid=(165, 220, 255, 228),
        base_bot=(225, 245, 255, 242),
        shadow_alpha=0.12,
        rim_strength=0.9,
        blur_ratio=0.02,
    )


def draw_hailstone(canvas: Image.Image, cx: float, cy: float, r: float):
    mask = Image.new("L", (SIZE, SIZE), 0)
    ImageDraw.Draw(mask).ellipse([cx - r, cy - r, cx + r, cy + r], fill=255)
    mask = mask.filter(ImageFilter.GaussianBlur(1.2))
    apply_liquid_glass_shape(
        canvas, mask, (cy - r, cy + r),
        base_top=(235, 248, 255, 240),
        base_mid=(156, 212, 255, 228),
        base_bot=(215, 240, 255, 242),
        shadow_alpha=0.14,
        rim_strength=0.95,
        blur_ratio=0.02,
    )


def draw_lightning(canvas: Image.Image, cx: float, cy: float, scale: float = 1.0):
    s = scale * SIZE
    pts = [
        (cx + 0.02 * s, cy - 0.14 * s),
        (cx - 0.08 * s, cy + 0.01 * s),
        (cx - 0.005 * s, cy + 0.01 * s),
        (cx - 0.055 * s, cy + 0.15 * s),
        (cx + 0.09 * s, cy - 0.025 * s),
        (cx + 0.015 * s, cy - 0.025 * s),
    ]
    mask = Image.new("L", (SIZE, SIZE), 0)
    ImageDraw.Draw(mask).polygon(pts, fill=255)
    mask = mask.filter(ImageFilter.GaussianBlur(1.4))

    glow = Image.new("RGBA", (SIZE, SIZE), (255, 212, 48, 0))
    glow.putalpha(mask.filter(ImageFilter.GaussianBlur(SIZE * 0.045)).point(lambda p: int(p * 0.75)))
    canvas.alpha_composite(glow)

    apply_liquid_glass_shape(
        canvas, mask, (cy - 0.15 * s, cy + 0.15 * s),
        base_top=(255, 248, 155, 250),
        base_mid=(255, 206, 42, 248),
        base_bot=(255, 148, 18, 250),
        rim_rgb=(255, 252, 220),
        disp_rgb=(255, 216, 92),
        shadow_alpha=0.16,
        rim_strength=0.9,
        blur_ratio=0.02,
    )


def draw_pill_bar(canvas: Image.Image, x0: float, y: float, x1: float, h: float, tint_top, tint_mid, tint_bot):
    mask = Image.new("L", (SIZE, SIZE), 0)
    r = h / 2.0
    ImageDraw.Draw(mask).rounded_rectangle([x0, y - r, x1, y + r], radius=r, fill=255)
    mask = mask.filter(ImageFilter.GaussianBlur(1.2))
    apply_liquid_glass_shape(
        canvas, mask, (y - r, y + r),
        base_top=tint_top, base_mid=tint_mid, base_bot=tint_bot,
        shadow_alpha=0.12, rim_strength=0.9, blur_ratio=0.02,
    )


def build_weather_icons() -> dict[str, Image.Image]:
    icons: dict[str, Image.Image] = {}

    # 1. clear_day
    c = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    draw_sun(c, SIZE * 0.50, SIZE * 0.50, SIZE * 0.28)
    icons["glass_clear_day"] = c

    # 2. clear_night
    c = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    draw_moon(c, SIZE * 0.52, SIZE * 0.52, SIZE * 0.27)
    draw_sparkle(c, SIZE * 0.24, SIZE * 0.30, SIZE * 0.045)
    draw_sparkle(c, SIZE * 0.74, SIZE * 0.24, SIZE * 0.030)
    icons["glass_clear_night"] = c

    # 3. partly_cloudy_day
    c = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    draw_sun(c, SIZE * 0.65, SIZE * 0.36, SIZE * 0.20)
    m = make_smooth_cloud_mask(SIZE, SIZE * 0.44, SIZE * 0.58, 1.15)
    apply_liquid_glass_shape(c, m, (SIZE * 0.34, SIZE * 0.78))
    icons["glass_partly_cloudy_day"] = c

    # 4. partly_cloudy_night
    c = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    draw_sparkle(c, SIZE * 0.24, SIZE * 0.28, SIZE * 0.032)
    draw_moon(c, SIZE * 0.65, SIZE * 0.35, SIZE * 0.20)
    m = make_smooth_cloud_mask(SIZE, SIZE * 0.44, SIZE * 0.58, 1.15)
    apply_liquid_glass_shape(
        c, m, (SIZE * 0.34, SIZE * 0.78),
        base_top=(220, 236, 255, 185),
        base_mid=(146, 186, 242, 165),
        base_bot=(210, 230, 255, 215),
    )
    icons["glass_partly_cloudy_night"] = c

    # 5. cloudy
    c = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    mb = make_smooth_cloud_mask(SIZE, SIZE * 0.61, SIZE * 0.43, 0.86)
    apply_liquid_glass_shape(
        c, mb, (SIZE * 0.26, SIZE * 0.58),
        base_top=(215, 236, 255, 168),
        base_mid=(130, 186, 248, 152),
        base_bot=(210, 234, 255, 192),
        rim_strength=0.85,
    )
    mf = make_smooth_cloud_mask(SIZE, SIZE * 0.43, SIZE * 0.59, 1.16)
    apply_liquid_glass_shape(c, mf, (SIZE * 0.35, SIZE * 0.79))
    icons["glass_cloudy"] = c

    # 6. fog
    c = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    m = make_smooth_cloud_mask(SIZE, SIZE * 0.50, SIZE * 0.43, 1.06)
    apply_liquid_glass_shape(c, m, (SIZE * 0.22, SIZE * 0.60))
    bar_c = ((232, 244, 255, 215), (172, 210, 248, 195), (225, 242, 255, 225))
    draw_pill_bar(c, SIZE * 0.18, SIZE * 0.68, SIZE * 0.82, SIZE * 0.068, *bar_c)
    draw_pill_bar(c, SIZE * 0.26, SIZE * 0.81, SIZE * 0.74, SIZE * 0.068, *bar_c)
    icons["glass_fog"] = c

    # 7. drizzle
    c = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    m = make_smooth_cloud_mask(SIZE, SIZE * 0.50, SIZE * 0.45, 1.12)
    apply_liquid_glass_shape(c, m, (SIZE * 0.22, SIZE * 0.64))
    draw_teardrop(c, SIZE * 0.37, SIZE * 0.75, SIZE * 0.044, SIZE * 0.095)
    draw_teardrop(c, SIZE * 0.61, SIZE * 0.75, SIZE * 0.044, SIZE * 0.095)
    icons["glass_drizzle"] = c

    # 8. rain
    c = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    m = make_smooth_cloud_mask(SIZE, SIZE * 0.50, SIZE * 0.44, 1.12)
    apply_liquid_glass_shape(
        c, m, (SIZE * 0.22, SIZE * 0.63),
        base_top=(222, 238, 255, 195),
        base_mid=(142, 188, 244, 175),
        base_bot=(218, 238, 255, 218),
    )
    draw_teardrop(c, SIZE * 0.33, SIZE * 0.73, SIZE * 0.050, SIZE * 0.110)
    draw_teardrop(c, SIZE * 0.50, SIZE * 0.79, SIZE * 0.054, SIZE * 0.118)
    draw_teardrop(c, SIZE * 0.67, SIZE * 0.73, SIZE * 0.050, SIZE * 0.110)
    icons["glass_rain"] = c

    # 9. heavy_rain
    c = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    m = make_smooth_cloud_mask(SIZE, SIZE * 0.50, SIZE * 0.42, 1.12)
    apply_liquid_glass_shape(
        c, m, (SIZE * 0.20, SIZE * 0.60),
        base_top=(208, 228, 252, 195),
        base_mid=(115, 166, 232, 182),
        base_bot=(196, 224, 252, 218),
    )
    for dx, dy in [(0.26, 0.71), (0.42, 0.79), (0.58, 0.71), (0.72, 0.79)]:
        draw_teardrop(c, SIZE * dx, SIZE * dy, SIZE * 0.052, SIZE * 0.125)
    icons["glass_heavy_rain"] = c

    # 10. sleet
    c = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    m = make_smooth_cloud_mask(SIZE, SIZE * 0.50, SIZE * 0.43, 1.12)
    apply_liquid_glass_shape(c, m, (SIZE * 0.21, SIZE * 0.62))
    draw_teardrop(c, SIZE * 0.34, SIZE * 0.75, SIZE * 0.050, SIZE * 0.112)
    draw_snowflake(c, SIZE * 0.60, SIZE * 0.76, SIZE * 0.072)
    icons["glass_sleet"] = c

    # 11. snow
    c = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    m = make_smooth_cloud_mask(SIZE, SIZE * 0.50, SIZE * 0.42, 1.10)
    apply_liquid_glass_shape(c, m, (SIZE * 0.20, SIZE * 0.60))
    draw_snowflake(c, SIZE * 0.33, SIZE * 0.73, SIZE * 0.068)
    draw_snowflake(c, SIZE * 0.52, SIZE * 0.81, SIZE * 0.072)
    draw_snowflake(c, SIZE * 0.69, SIZE * 0.72, SIZE * 0.060)
    icons["glass_snow"] = c

    # 12. hail
    c = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    m = make_smooth_cloud_mask(SIZE, SIZE * 0.50, SIZE * 0.43, 1.12)
    apply_liquid_glass_shape(
        c, m, (SIZE * 0.21, SIZE * 0.62),
        base_top=(215, 234, 255, 195),
        base_mid=(130, 178, 238, 178),
        base_bot=(210, 234, 255, 218),
    )
    draw_hailstone(c, SIZE * 0.33, SIZE * 0.73, SIZE * 0.044)
    draw_hailstone(c, SIZE * 0.50, SIZE * 0.80, SIZE * 0.050)
    draw_hailstone(c, SIZE * 0.67, SIZE * 0.73, SIZE * 0.044)
    icons["glass_hail"] = c

    # 13. thunderstorm
    c = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    draw_lightning(c, SIZE * 0.52, SIZE * 0.71, scale=1.08)
    m = make_smooth_cloud_mask(SIZE, SIZE * 0.50, SIZE * 0.43, 1.12)
    apply_liquid_glass_shape(
        c, m, (SIZE * 0.21, SIZE * 0.62),
        base_top=(210, 228, 252, 195),
        base_mid=(112, 158, 224, 180),
        base_bot=(196, 220, 250, 215),
    )
    draw_teardrop(c, SIZE * 0.30, SIZE * 0.74, SIZE * 0.046, SIZE * 0.102)
    draw_teardrop(c, SIZE * 0.71, SIZE * 0.74, SIZE * 0.046, SIZE * 0.102)
    icons["glass_thunderstorm"] = c

    return icons


def build_detail_icons() -> dict[str, Image.Image]:
    icons: dict[str, Image.Image] = {}

    # 1. humidity (single large liquid glass droplet)
    c = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    draw_teardrop(c, SIZE * 0.50, SIZE * 0.52, SIZE * 0.42, SIZE * 0.68, tilt=0)
    icons["glass_d_humidity"] = c

    # 2. wind (3 smooth curved frosted wind streams)
    c = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    wind_c = ((232, 246, 255, 228), (146, 206, 255, 212), (220, 242, 255, 232))
    draw_pill_bar(c, SIZE * 0.14, SIZE * 0.33, SIZE * 0.76, SIZE * 0.092, *wind_c)
    draw_pill_bar(c, SIZE * 0.18, SIZE * 0.52, SIZE * 0.86, SIZE * 0.092, *wind_c)
    draw_pill_bar(c, SIZE * 0.22, SIZE * 0.71, SIZE * 0.66, SIZE * 0.092, *wind_c)
    icons["glass_d_wind"] = c

    # 3. gusts (dynamic wind + cyan accent bar)
    c = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    cyan_c = ((165, 232, 255, 235), (64, 174, 255, 228), (175, 235, 255, 240))
    draw_pill_bar(c, SIZE * 0.12, SIZE * 0.30, SIZE * 0.82, SIZE * 0.095, *cyan_c)
    draw_pill_bar(c, SIZE * 0.18, SIZE * 0.51, SIZE * 0.88, SIZE * 0.095, *wind_c)
    draw_pill_bar(c, SIZE * 0.14, SIZE * 0.72, SIZE * 0.70, SIZE * 0.095, *cyan_c)
    icons["glass_d_gusts"] = c

    # 4. rain_chance (cloud + bright glass drop)
    c = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    m = make_smooth_cloud_mask(SIZE, SIZE * 0.50, SIZE * 0.43, 1.08)
    apply_liquid_glass_shape(c, m, (SIZE * 0.21, SIZE * 0.62))
    draw_teardrop(c, SIZE * 0.50, SIZE * 0.76, SIZE * 0.072, SIZE * 0.150, tilt=0)
    icons["glass_d_rain_chance"] = c

    # 5. precipitation (double droplets)
    c = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    draw_teardrop(c, SIZE * 0.36, SIZE * 0.44, SIZE * 0.22, SIZE * 0.38, tilt=0)
    draw_teardrop(c, SIZE * 0.62, SIZE * 0.60, SIZE * 0.26, SIZE * 0.44, tilt=0)
    icons["glass_d_precipitation"] = c

    # 6. uv (radiant golden sun)
    c = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    draw_sun(c, SIZE * 0.50, SIZE * 0.50, SIZE * 0.26)
    icons["glass_d_uv"] = c

    # 7. temperature (frosted glass thermometer capsule + warm amber bulb)
    c = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    # Outer glass capsule
    tmask = Image.new("L", (SIZE, SIZE), 0)
    td = ImageDraw.Draw(tmask)
    td.rounded_rectangle([SIZE * 0.40, SIZE * 0.14, SIZE * 0.60, SIZE * 0.72], radius=SIZE * 0.10, fill=255)
    td.ellipse([SIZE * 0.31, SIZE * 0.54, SIZE * 0.69, SIZE * 0.90], fill=255)
    tmask = tmask.filter(ImageFilter.GaussianBlur(1.5))
    apply_liquid_glass_shape(c, tmask, (SIZE * 0.14, SIZE * 0.90))
    # Inner warm mercury core
    mmask = Image.new("L", (SIZE, SIZE), 0)
    md = ImageDraw.Draw(mmask)
    md.rounded_rectangle([SIZE * 0.455, SIZE * 0.36, SIZE * 0.545, SIZE * 0.72], radius=SIZE * 0.045, fill=255)
    md.ellipse([SIZE * 0.385, SIZE * 0.605, SIZE * 0.615, SIZE * 0.835], fill=255)
    mmask = mmask.filter(ImageFilter.GaussianBlur(1.2))
    apply_liquid_glass_shape(
        c, mmask, (SIZE * 0.36, SIZE * 0.84),
        base_top=(255, 190, 92, 245), base_mid=(255, 118, 66, 245), base_bot=(242, 74, 62, 250),
        rim_rgb=(255, 240, 225), disp_rgb=(255, 160, 110), shadow_alpha=0.10, blur_ratio=0.015,
    )
    icons["glass_d_temperature"] = c

    # 8. pressure (frosted glass barometer dial + needle)
    c = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    dmask = Image.new("L", (SIZE, SIZE), 0)
    ImageDraw.Draw(dmask).ellipse([SIZE * 0.15, SIZE * 0.15, SIZE * 0.85, SIZE * 0.85], fill=255)
    dmask = dmask.filter(ImageFilter.GaussianBlur(1.5))
    apply_liquid_glass_shape(c, dmask, (SIZE * 0.15, SIZE * 0.85))
    # Needle
    nmask = Image.new("L", (SIZE, SIZE), 0)
    nd = ImageDraw.Draw(nmask)
    nd.line([(SIZE * 0.50, SIZE * 0.52), (SIZE * 0.70, SIZE * 0.32)], fill=255, width=int(SIZE * 0.055))
    nd.ellipse([SIZE * 0.42, SIZE * 0.44, SIZE * 0.58, SIZE * 0.60], fill=255)
    nmask = nmask.filter(ImageFilter.GaussianBlur(1.2))
    apply_liquid_glass_shape(
        c, nmask, (SIZE * 0.30, SIZE * 0.62),
        base_top=(110, 198, 255, 245), base_mid=(36, 134, 248, 245), base_bot=(24, 102, 224, 250),
        shadow_alpha=0.10, blur_ratio=0.015,
    )
    icons["glass_d_pressure"] = c

    # 9. visibility (frosted glass eye)
    c = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    emask = Image.new("L", (SIZE, SIZE), 0)
    ed = ImageDraw.Draw(emask)
    pts = []
    for i in range(64):
        t = i / 63.0
        x = SIZE * (0.12 + 0.76 * t)
        y = SIZE * (0.50 - 0.24 * math.sin(math.pi * t))
        pts.append((x, y))
    for i in range(64):
        t = 1.0 - i / 63.0
        x = SIZE * (0.12 + 0.76 * t)
        y = SIZE * (0.50 + 0.24 * math.sin(math.pi * t))
        pts.append((x, y))
    ed.polygon(pts, fill=255)
    emask = emask.filter(ImageFilter.GaussianBlur(1.5))
    apply_liquid_glass_shape(c, emask, (SIZE * 0.26, SIZE * 0.74))
    imask = Image.new("L", (SIZE, SIZE), 0)
    ImageDraw.Draw(imask).ellipse([SIZE * 0.37, SIZE * 0.37, SIZE * 0.63, SIZE * 0.63], fill=255)
    imask = imask.filter(ImageFilter.GaussianBlur(1.2))
    apply_liquid_glass_shape(
        c, imask, (SIZE * 0.37, SIZE * 0.63),
        base_top=(125, 208, 255, 245), base_mid=(38, 142, 248, 245), base_bot=(18, 96, 220, 250),
        shadow_alpha=0.10, blur_ratio=0.015,
    )
    icons["glass_d_visibility"] = c

    # 10. dew_point (droplet + tiny sparkle)
    c = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    draw_teardrop(c, SIZE * 0.46, SIZE * 0.54, SIZE * 0.36, SIZE * 0.58, tilt=0)
    draw_sparkle(c, SIZE * 0.73, SIZE * 0.30, SIZE * 0.065)
    icons["glass_d_dew_point"] = c

    # 11. cloud_cover (single clean frosted cloud)
    c = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    m = make_smooth_cloud_mask(SIZE, SIZE * 0.50, SIZE * 0.54, 1.20)
    apply_liquid_glass_shape(c, m, (SIZE * 0.30, SIZE * 0.75))
    icons["glass_d_cloud_cover"] = c

    return icons


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--export-dir", type=Path, default=None, help="Optional directory to export 512px PNGs")
    args = parser.parse_args()

    RES_NODPI.mkdir(parents=True, exist_ok=True)
    all_icons = {}
    all_icons.update(build_weather_icons())
    all_icons.update(build_detail_icons())

    for name, img in all_icons.items():
        # Remove legacy vector XML if present to avoid duplicate resource error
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

    print(f"Generated {len(all_icons)} Liquid Glass weather & detail icons in {RES_NODPI}")
    if args.export_dir is not None:
        print(f"Exported 512px PNGs to {args.export_dir / 'icons'}")


if __name__ == "__main__":
    main()
