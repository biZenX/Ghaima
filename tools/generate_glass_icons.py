"""Generate Ghaima's 4 v2 Figma Liquid Glass adaptive app icon sets (day, cloudy, rain, night).

Style follows the Figma Liquid Glass recipe:
- Clean diagonal linear gradients (#0063E3 -> #3AABFD for Day, harmonious palettes for Cloudy/Rain/Night)
- Ultra-soft diffused floating drop shadow
- Heavy frosted backdrop blur + subtle perimeter optical refraction
- Translucent milky frost veil so sun/moon/sky colors bleed vividly through the cloud
- Delicate top white specular inner highlight + razor-thin glass hairline rim

Outputs:
- app/src/main/res/mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/ic_launcher_bg_{day,cloudy,rain,night}.webp
- app/src/main/res/mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/ic_launcher_fg_{day,cloudy,rain,night}.webp
- app/src/main/res/mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/ic_launcher[_{cloudy,rain,night}].webp
- app/src/main/res/mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/ic_launcher[_{cloudy,rain,night}]_round.webp
- app/src/main/res/mipmap-anydpi-v26/ic_launcher[_{cloudy,rain,night}][_round].xml
- app/src/main/res/drawable/app_icon_preview_{day,cloudy,rain,night}.webp
"""

from pathlib import Path
import math
from PIL import Image, ImageDraw, ImageFilter, ImageChops

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "app" / "src" / "main" / "res"

MASTER = 1024  # 108dp adaptive master canvas

DENSITIES = {
    "mdpi": (108, 48),
    "hdpi": (162, 72),
    "xhdpi": (216, 96),
    "xxhdpi": (324, 144),
    "xxxhdpi": (432, 192),
}

VARIANTS = {
    "day": {
        "c1": (0, 99, 227),        # #0063E3
        "c2": (58, 171, 253),      # #3AABFD
        "veil_top": (255, 255, 255, 58),
        "veil_mid": (240, 250, 255, 92),
        "veil_bot": (255, 255, 255, 148),
        "tint_rim": (255, 255, 255),
        "dispersion": (180, 232, 255),
    },
    "cloudy": {
        "c1": (12, 114, 242),
        "c2": (108, 194, 255),
        "veil_top": (255, 255, 255, 64),
        "veil_mid": (236, 248, 255, 102),
        "veil_bot": (255, 255, 255, 158),
        "tint_rim": (255, 255, 255),
        "dispersion": (190, 234, 255),
    },
    "rain": {
        "c1": (18, 56, 128),
        "c2": (54, 128, 214),
        "veil_top": (235, 246, 255, 54),
        "veil_mid": (210, 234, 255, 86),
        "veil_bot": (236, 248, 255, 134),
        "tint_rim": (235, 248, 255),
        "dispersion": (130, 215, 255),
    },
    "night": {
        "c1": (7, 26, 74),
        "c2": (24, 86, 168),
        "veil_top": (225, 238, 255, 44),
        "veil_mid": (195, 218, 252, 74),
        "veil_bot": (220, 236, 255, 118),
        "tint_rim": (232, 242, 255),
        "dispersion": (175, 200, 255),
    },
}


def lerp(a, b, t):
    return a + (b - a) * t


def make_diagonal_gradient(size: int, c1, c2) -> Image.Image:
    half = 256
    img = Image.new("RGBA", (half, half))
    px = img.load()
    for y in range(half):
        ty = y / (half - 1)
        for x in range(half):
            tx = x / (half - 1)
            t = 0.56 * tx + 0.44 * ty
            px[x, y] = (
                int(lerp(c1[0], c2[0], t)),
                int(lerp(c1[1], c2[1], t)),
                int(lerp(c1[2], c2[2], t)),
                255,
            )
    return img.resize((size, size), Image.BICUBIC)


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


def apply_figma_liquid_glass(
    canvas: Image.Image,
    backdrop: Image.Image,
    mask: Image.Image,
    veil_top,
    veil_mid,
    veil_bot,
    y_bounds,
    rim_rgb=(255, 255, 255),
    disp_rgb=(180, 232, 255),
    frost_blur_ratio: float = 0.052,
    rim_strength: float = 1.0,
):
    size = canvas.size[0]

    # 1. Ultra-soft diffused drop shadow
    sh_mask = mask.filter(ImageFilter.GaussianBlur(size * 0.042))
    sh_layer = Image.new("RGBA", (size, size), (0, 24, 72, 0))
    sh_layer.putalpha(sh_mask.point(lambda p: int(p * 0.14)))
    canvas.alpha_composite(sh_layer, (0, int(size * 0.024)))

    # 2. Frosted backdrop blur + subtle optical edge refraction
    frosted = backdrop.filter(ImageFilter.GaussianBlur(size * frost_blur_ratio))
    zoom = 1.05
    z_size = int(size * zoom)
    zoomed = backdrop.resize((z_size, z_size), Image.BICUBIC)
    off = (z_size - size) // 2
    refracted = zoomed.crop((off, off, off + size, off + size)).filter(
        ImageFilter.GaussianBlur(size * (frost_blur_ratio * 0.45))
    )
    eroded_band = mask.filter(ImageFilter.MinFilter(25)).filter(ImageFilter.GaussianBlur(size * 0.014))
    edge_band = ImageChops.subtract(mask, eroded_band)
    refracted.putalpha(edge_band.point(lambda p: int(p * 0.55)))
    frosted.alpha_composite(refracted)

    # 3. Translucent frosted white veil
    veil = make_vertical_3stop(size, y_bounds[0], y_bounds[1], veil_top, veil_mid, veil_bot)
    frosted.alpha_composite(veil)

    frosted.putalpha(mask)
    canvas.alpha_composite(frosted)

    # 4. Subtle chromatic dispersion along inner border
    thin_inner = mask.filter(ImageFilter.MinFilter(13)).filter(ImageFilter.GaussianBlur(size * 0.006))
    disp_band = ImageChops.subtract(mask, thin_inner)
    disp_layer = Image.new("RGBA", (size, size), disp_rgb + (0,))
    disp_layer.putalpha(ImageChops.multiply(disp_band.point(lambda p: int(p * 0.24 * rim_strength)), mask))
    canvas.alpha_composite(disp_layer)

    # 5. Step 05 delicate top inner light catch (#FFFFFF 30%)
    shifted_down = Image.new("L", (size, size), 0)
    shifted_down.paste(mask, (0, int(size * 0.008)))
    top_catch = ImageChops.subtract(mask, shifted_down).filter(ImageFilter.GaussianBlur(size * 0.005))
    top_light = Image.new("RGBA", (size, size), rim_rgb + (0,))
    top_light.putalpha(
        ImageChops.multiply(top_catch.point(lambda p: min(255, int(p * 0.72 * rim_strength))), mask)
    )
    canvas.alpha_composite(top_light)

    # 6. Razor-thin delicate glass hairline rim
    eroded_1 = mask.filter(ImageFilter.MinFilter(5))
    hairline = ImageChops.subtract(mask, eroded_1).filter(ImageFilter.GaussianBlur(size * 0.0012))
    hair_grad = make_vertical_3stop(
        size,
        y_bounds[0],
        y_bounds[1],
        rim_rgb + (int(145 * rim_strength),),
        rim_rgb + (int(82 * rim_strength),),
        rim_rgb + (int(48 * rim_strength),),
    )
    hair_a = ImageChops.multiply(hairline, hair_grad.split()[3])
    hair_grad.putalpha(hair_a)
    canvas.alpha_composite(hair_grad)


def draw_luminous_sun(size: int, cx: float, cy: float, r: float) -> Image.Image:
    layer = Image.new("RGBA", (size, size), (0, 0, 0, 0))

    bloom = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    bd = ImageDraw.Draw(bloom)
    br = r * 1.85
    bd.ellipse([cx - br, cy - br, cx + br, cy + br], fill=(255, 232, 92, 165))
    bloom = bloom.filter(ImageFilter.GaussianBlur(r * 0.65))
    layer.alpha_composite(bloom)

    mask = Image.new("L", (size, size), 0)
    ImageDraw.Draw(mask).ellipse([cx - r, cy - r, cx + r, cy + r], fill=255)
    mask = mask.filter(ImageFilter.GaussianBlur(size * 0.0018))

    disc = make_vertical_3stop(
        size, cy - r, cy + r,
        (255, 246, 130, 255),
        (255, 212, 54, 255),
        (255, 160, 24, 255),
    )
    disc.putalpha(mask)
    layer.alpha_composite(disc)
    return layer


def draw_luminous_moon(size: int, cx: float, cy: float, r: float) -> Image.Image:
    layer = Image.new("RGBA", (size, size), (0, 0, 0, 0))

    mask = Image.new("L", (size, size), 0)
    md = ImageDraw.Draw(mask)
    md.ellipse([cx - r, cy - r, cx + r, cy + r], fill=255)
    cut_r = r * 0.84
    md.ellipse([cx + r * 0.42 - cut_r, cy - r * 0.24 - cut_r, cx + r * 0.42 + cut_r, cy - r * 0.24 + cut_r], fill=0)
    mask = mask.filter(ImageFilter.GaussianBlur(size * 0.0018))

    glow_m = mask.filter(ImageFilter.GaussianBlur(r * 0.55))
    glow = Image.new("RGBA", (size, size), (195, 214, 255, 0))
    glow.putalpha(glow_m.point(lambda p: int(p * 0.78)))
    layer.alpha_composite(glow)

    moon = make_vertical_3stop(
        size, cy - r, cy + r,
        (248, 250, 255, 255),
        (220, 228, 255, 255),
        (178, 194, 248, 255),
    )
    moon.putalpha(mask)
    layer.alpha_composite(moon)
    return layer


def draw_glass_raindrops(canvas: Image.Image, backdrop: Image.Image, center_x: float, top_y: float, size: int):
    drops = [
        (center_x - size * 0.098, top_y + size * 0.010, size * 0.030, size * 0.064),
        (center_x, top_y + size * 0.042, size * 0.032, size * 0.070),
        (center_x + size * 0.098, top_y + size * 0.010, size * 0.030, size * 0.064),
    ]
    for dx, dy, w, h in drops:
        temp = Image.new("L", (size, size), 0)
        td = ImageDraw.Draw(temp)
        r = w * 0.50
        cy_bot = dy + h * 0.22
        top_pt = (dx, dy - h * 0.52)
        td.ellipse([dx - r, cy_bot - r, dx + r, cy_bot + r], fill=255)
        td.polygon([top_pt, (dx - r * 0.94, cy_bot - r * 0.15), (dx + r * 0.94, cy_bot - r * 0.15)], fill=255)
        dmask = temp.rotate(-18, center=(dx, dy), resample=Image.BICUBIC)
        dmask = dmask.filter(ImageFilter.GaussianBlur(size * 0.0014))

        apply_figma_liquid_glass(
            canvas,
            backdrop,
            dmask,
            veil_top=(180, 236, 255, 110),
            veil_mid=(115, 208, 255, 155),
            veil_bot=(210, 244, 255, 195),
            y_bounds=(dy - h * 0.55, dy + h * 0.55),
            rim_rgb=(235, 250, 255),
            disp_rgb=(120, 220, 255),
            frost_blur_ratio=0.018,
            rim_strength=0.9,
        )


def draw_sparkle(draw: ImageDraw.ImageDraw, cx: float, cy: float, r: float, color):
    pts = []
    for i in range(8):
        ang = i * math.pi / 4.0
        rad = r if i % 2 == 0 else r * 0.24
        pts.append((cx + math.cos(ang) * rad, cy + math.sin(ang) * rad))
    draw.polygon(pts, fill=color)


def build_variant(name: str):
    cfg = VARIANTS[name]
    bg = make_diagonal_gradient(MASTER, cfg["c1"], cfg["c2"])
    fg = Image.new("RGBA", (MASTER, MASTER), (0, 0, 0, 0))
    refract_source = bg.copy()

    # Adaptive icon safe zone is the center 66/108 (~61%). Keep icon art comfortably inside 17%..83%.
    if name == "day":
        sun = draw_luminous_sun(MASTER, MASTER * 0.595, MASTER * 0.405, MASTER * 0.130)
        fg.alpha_composite(sun)
        refract_source.alpha_composite(sun)

        cloud_mask = make_smooth_cloud_mask(MASTER, MASTER * 0.468, MASTER * 0.555, 0.79)
        apply_figma_liquid_glass(
            fg, refract_source, cloud_mask,
            cfg["veil_top"], cfg["veil_mid"], cfg["veil_bot"],
            (MASTER * 0.39, MASTER * 0.69),
            rim_rgb=cfg["tint_rim"], disp_rgb=cfg["dispersion"],
            frost_blur_ratio=0.052,
        )

    elif name == "cloudy":
        back_mask = make_smooth_cloud_mask(MASTER, MASTER * 0.575, MASTER * 0.452, 0.58)
        apply_figma_liquid_glass(
            fg, refract_source, back_mask,
            (255, 255, 255, 42), (235, 248, 255, 76), (255, 255, 255, 118),
            (MASTER * 0.33, MASTER * 0.56),
            rim_rgb=cfg["tint_rim"], disp_rgb=cfg["dispersion"],
            frost_blur_ratio=0.042, rim_strength=0.82,
        )
        refract_source = bg.copy()
        refract_source.alpha_composite(fg)

        front_mask = make_smooth_cloud_mask(MASTER, MASTER * 0.460, MASTER * 0.562, 0.78)
        apply_figma_liquid_glass(
            fg, refract_source, front_mask,
            cfg["veil_top"], cfg["veil_mid"], cfg["veil_bot"],
            (MASTER * 0.40, MASTER * 0.70),
            rim_rgb=cfg["tint_rim"], disp_rgb=cfg["dispersion"],
            frost_blur_ratio=0.052,
        )

    elif name == "rain":
        cloud_mask = make_smooth_cloud_mask(MASTER, MASTER * 0.50, MASTER * 0.480, 0.77)
        apply_figma_liquid_glass(
            fg, refract_source, cloud_mask,
            cfg["veil_top"], cfg["veil_mid"], cfg["veil_bot"],
            (MASTER * 0.32, MASTER * 0.61),
            rim_rgb=cfg["tint_rim"], disp_rgb=cfg["dispersion"],
            frost_blur_ratio=0.050,
        )
        draw_glass_raindrops(fg, bg, MASTER * 0.50, MASTER * 0.665, MASTER)

    elif name == "night":
        stars = Image.new("RGBA", (MASTER, MASTER), (0, 0, 0, 0))
        sd = ImageDraw.Draw(stars)
        draw_sparkle(sd, MASTER * 0.345, MASTER * 0.358, MASTER * 0.019, (232, 240, 255, 210))
        draw_sparkle(sd, MASTER * 0.440, MASTER * 0.305, MASTER * 0.013, (212, 226, 255, 175))
        fg.alpha_composite(stars)
        refract_source.alpha_composite(stars)

        moon = draw_luminous_moon(MASTER, MASTER * 0.595, MASTER * 0.398, MASTER * 0.130)
        fg.alpha_composite(moon)
        refract_source.alpha_composite(moon)

        cloud_mask = make_smooth_cloud_mask(MASTER, MASTER * 0.468, MASTER * 0.555, 0.79)
        apply_figma_liquid_glass(
            fg, refract_source, cloud_mask,
            cfg["veil_top"], cfg["veil_mid"], cfg["veil_bot"],
            (MASTER * 0.39, MASTER * 0.69),
            rim_rgb=cfg["tint_rim"], disp_rgb=cfg["dispersion"],
            frost_blur_ratio=0.052,
            rim_strength=0.92,
        )

    # Full composite cropped to the visible ~67% adaptive area for legacy icons & Settings previews
    full = bg.copy()
    full.alpha_composite(fg)
    crop_margin = int(MASTER * 0.165)
    legacy_master = full.crop((crop_margin, crop_margin, MASTER - crop_margin, MASTER - crop_margin))
    legacy_master = legacy_master.resize((MASTER, MASTER), Image.LANCZOS)

    sq_mask = Image.new("L", (MASTER, MASTER), 0)
    ImageDraw.Draw(sq_mask).rounded_rectangle([0, 0, MASTER - 1, MASTER - 1], radius=int(MASTER * 0.235), fill=255)
    sq_mask = sq_mask.filter(ImageFilter.GaussianBlur(1.2))
    legacy_sq = legacy_master.copy()
    # Subtle top inner highlight on rounded square frame
    outer_shifted = Image.new("L", (MASTER, MASTER), 0)
    outer_shifted.paste(sq_mask, (0, int(MASTER * 0.008)))
    outer_rim = ImageChops.subtract(sq_mask, outer_shifted).filter(ImageFilter.GaussianBlur(MASTER * 0.004))
    rim_l = Image.new("RGBA", (MASTER, MASTER), (255, 255, 255, 0))
    rim_l.putalpha(outer_rim.point(lambda p: int(p * 0.28)))
    legacy_sq.alpha_composite(rim_l)
    legacy_sq.putalpha(sq_mask)

    rd_mask = Image.new("L", (MASTER, MASTER), 0)
    ImageDraw.Draw(rd_mask).ellipse([0, 0, MASTER - 1, MASTER - 1], fill=255)
    legacy_rd = legacy_master.copy()
    legacy_rd.putalpha(rd_mask)

    suffix = "" if name == "day" else f"_{name}"
    for density, (ad_px, leg_px) in DENSITIES.items():
        out_dir = RES / f"mipmap-{density}"
        out_dir.mkdir(parents=True, exist_ok=True)
        bg.resize((ad_px, ad_px), Image.LANCZOS).save(
            out_dir / f"ic_launcher_bg_{name}.webp", "WEBP", quality=92, method=6
        )
        fg.resize((ad_px, ad_px), Image.LANCZOS).save(
            out_dir / f"ic_launcher_fg_{name}.webp", "WEBP", quality=92, method=6
        )
        legacy_sq.resize((leg_px, leg_px), Image.LANCZOS).save(
            out_dir / f"ic_launcher{suffix}.webp", "WEBP", quality=92, method=6
        )
        legacy_rd.resize((leg_px, leg_px), Image.LANCZOS).save(
            out_dir / f"ic_launcher{suffix}_round.webp", "WEBP", quality=92, method=6
        )

    preview_dir = RES / "drawable"
    preview_dir.mkdir(parents=True, exist_ok=True)
    legacy_sq.resize((192, 192), Image.LANCZOS).save(
        preview_dir / f"app_icon_preview_{name}.webp", "WEBP", quality=92, method=6
    )

    anydpi = RES / "mipmap-anydpi-v26"
    anydpi.mkdir(parents=True, exist_ok=True)
    xml_body = (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
        f'    <background android:drawable="@mipmap/ic_launcher_bg_{name}"/>\n'
        f'    <foreground android:drawable="@mipmap/ic_launcher_fg_{name}"/>\n'
        '    <monochrome android:drawable="@drawable/ic_launcher_monochrome"/>\n'
        '</adaptive-icon>\n'
    )
    (anydpi / f"ic_launcher{suffix}.xml").write_text(xml_body, encoding="utf-8")
    (anydpi / f"ic_launcher{suffix}_round.xml").write_text(xml_body, encoding="utf-8")
    print(f"Generated v2 Liquid Glass {name} icon set")


if __name__ == "__main__":
    for variant in ("day", "cloudy", "rain", "night"):
        build_variant(variant)
    print("All 4 v2 Liquid Glass adaptive icon sets generated.")
