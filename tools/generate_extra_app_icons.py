"""Generate 4 additional exclusive Figma Liquid Glass app icon variants for Ghaima:
- aurora   (Deep Arctic indigo -> emerald teal with glowing aurora ribbon + frosted glass cloud)
- sunset   (Warm dusk coral -> amber gold with glowing setting sun + frosted glass cloud)
- storm    (Electric midnight violet -> royal indigo with frosted storm cloud + golden bolt)
- obsidian (Sleek charcoal -> slate graphite with signature twin frosted silver-white clouds)

Renders at 2x supersampled 2048x2048 and downsamples with Lanczos for ultra-crisp edges.
"""

from pathlib import Path
import math
from PIL import Image, ImageDraw, ImageFilter, ImageChops

from generate_glass_icons import (
    DENSITIES,
    RES,
    apply_figma_liquid_glass,
    draw_sparkle,
    lerp,
    make_diagonal_gradient,
    make_smooth_cloud_mask,
    make_vertical_3stop,
)

MASTER_SS = 2048
MASTER = 1024

EXTRA_VARIANTS = {
    "aurora": {
        "c1": (10, 20, 56),
        "c2": (16, 118, 124),
        "veil_top": (220, 255, 246, 56),
        "veil_mid": (195, 248, 238, 92),
        "veil_bot": (235, 255, 250, 145),
        "tint_rim": (225, 255, 248),
        "dispersion": (100, 255, 210),
    },
    "sunset": {
        "c1": (214, 58, 102),
        "c2": (255, 168, 76),
        "veil_top": (255, 244, 238, 62),
        "veil_mid": (255, 232, 218, 98),
        "veil_bot": (255, 246, 240, 152),
        "tint_rim": (255, 248, 240),
        "dispersion": (255, 210, 165),
    },
    "storm": {
        "c1": (16, 22, 62),
        "c2": (64, 42, 134),
        "veil_top": (244, 246, 255, 68),
        "veil_mid": (218, 222, 255, 102),
        "veil_bot": (244, 242, 255, 154),
        "tint_rim": (250, 248, 255),
        "dispersion": (195, 185, 255),
    },
    "obsidian": {
        "c1": (14, 17, 23),
        "c2": (40, 47, 60),
        "veil_top": (245, 248, 255, 58),
        "veil_mid": (224, 232, 244, 92),
        "veil_bot": (242, 246, 255, 146),
        "tint_rim": (248, 250, 255),
        "dispersion": (170, 205, 245),
    },
}


def draw_aurora_ribbon(size: int) -> Image.Image:
    layer = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    # Soft emerald-cyan curved aurora ribbon sweeping behind the cloud
    pts1 = [
        (size * 0.22, size * 0.44),
        (size * 0.36, size * 0.32),
        (size * 0.54, size * 0.36),
        (size * 0.72, size * 0.27),
        (size * 0.78, size * 0.34),
        (size * 0.56, size * 0.45),
        (size * 0.36, size * 0.41),
        (size * 0.24, size * 0.52),
    ]
    d.polygon(pts1, fill=(52, 245, 195, 210))
    pts2 = [
        (size * 0.34, size * 0.28),
        (size * 0.58, size * 0.25),
        (size * 0.74, size * 0.35),
        (size * 0.52, size * 0.39),
    ]
    d.polygon(pts2, fill=(110, 210, 255, 165))
    return layer.filter(ImageFilter.GaussianBlur(size * 0.036))


def draw_sunset_orb(size: int, cx: float, cy: float, r: float) -> Image.Image:
    layer = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    bloom = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    br = r * 1.9
    ImageDraw.Draw(bloom).ellipse([cx - br, cy - br, cx + br, cy + br], fill=(255, 218, 128, 175))
    bloom = bloom.filter(ImageFilter.GaussianBlur(r * 0.65))
    layer.alpha_composite(bloom)

    mask = Image.new("L", (size, size), 0)
    ImageDraw.Draw(mask).ellipse([cx - r, cy - r, cx + r, cy + r], fill=255)
    mask = mask.filter(ImageFilter.GaussianBlur(size * 0.0016))
    disc = make_vertical_3stop(
        size, cy - r, cy + r,
        (255, 248, 190, 255),
        (255, 192, 92, 255),
        (248, 108, 92, 255),
    )
    disc.putalpha(mask)
    layer.alpha_composite(disc)
    return layer


def draw_storm_bolt(size: int, cx: float, top_y: float) -> Image.Image:
    layer = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    s = size * 0.175
    # Sleek balanced Figma-style lightning bolt emerging cleanly from behind the cloud
    pts = [
        (cx + s * 0.04, top_y),
        (cx - s * 0.36, top_y + s * 0.68),
        (cx - s * 0.02, top_y + s * 0.68),
        (cx - s * 0.24, top_y + s * 1.38),
        (cx + s * 0.44, top_y + s * 0.50),
        (cx + s * 0.08, top_y + s * 0.50),
        (cx + s * 0.26, top_y),
    ]
    mask = Image.new("L", (size, size), 0)
    ImageDraw.Draw(mask).polygon(pts, fill=255)
    # Soft corner rounding for crisp vector-like Apple/Figma finish
    mask = mask.filter(ImageFilter.GaussianBlur(size * 0.0055))
    mask = mask.point(lambda p: 255 if p > 120 else 0)
    mask = mask.filter(ImageFilter.GaussianBlur(size * 0.0016))

    # Rich warm amber-gold atmospheric bloom around the bolt
    glow = Image.new("RGBA", (size, size), (255, 212, 68, 0))
    glow.putalpha(mask.filter(ImageFilter.GaussianBlur(size * 0.036)).point(lambda p: min(255, int(p * 1.35))))
    layer.alpha_composite(glow)

    bolt = make_vertical_3stop(
        size, top_y, top_y + s * 1.38,
        (255, 253, 210, 255),
        (255, 218, 72, 255),
        (255, 148, 22, 255),
    )
    bolt.putalpha(mask)
    layer.alpha_composite(bolt)
    return layer


def build_extra_variant(name: str):
    cfg = EXTRA_VARIANTS[name]
    bg = make_diagonal_gradient(MASTER_SS, cfg["c1"], cfg["c2"])
    fg = Image.new("RGBA", (MASTER_SS, MASTER_SS), (0, 0, 0, 0))
    refract_source = bg.copy()

    if name == "aurora":
        ribbon = draw_aurora_ribbon(MASTER_SS)
        fg.alpha_composite(ribbon)
        refract_source.alpha_composite(ribbon)

        sp = Image.new("RGBA", (MASTER_SS, MASTER_SS), (0, 0, 0, 0))
        sd = ImageDraw.Draw(sp)
        draw_sparkle(sd, MASTER_SS * 0.31, MASTER_SS * 0.31, MASTER_SS * 0.022, (230, 255, 245, 235))
        draw_sparkle(sd, MASTER_SS * 0.69, MASTER_SS * 0.36, MASTER_SS * 0.017, (190, 255, 240, 215))
        fg.alpha_composite(sp)
        refract_source.alpha_composite(sp)

        cloud_mask = make_smooth_cloud_mask(MASTER_SS, MASTER_SS * 0.50, MASTER_SS * 0.56, 0.80)
        apply_figma_liquid_glass(
            fg, refract_source, cloud_mask,
            cfg["veil_top"], cfg["veil_mid"], cfg["veil_bot"],
            (MASTER_SS * 0.38, MASTER_SS * 0.72),
            rim_rgb=cfg["tint_rim"], disp_rgb=cfg["dispersion"],
        )

    elif name == "sunset":
        orb = draw_sunset_orb(MASTER_SS, MASTER_SS * 0.58, MASTER_SS * 0.43, MASTER_SS * 0.140)
        fg.alpha_composite(orb)
        refract_source.alpha_composite(orb)

        cloud_mask = make_smooth_cloud_mask(MASTER_SS, MASTER_SS * 0.465, MASTER_SS * 0.565, 0.80)
        apply_figma_liquid_glass(
            fg, refract_source, cloud_mask,
            cfg["veil_top"], cfg["veil_mid"], cfg["veil_bot"],
            (MASTER_SS * 0.38, MASTER_SS * 0.73),
            rim_rgb=cfg["tint_rim"], disp_rgb=cfg["dispersion"],
        )

    elif name == "storm":
        # 1. Soft internal lightning bloom & electric violet aura behind the clouds
        aura = Image.new("RGBA", (MASTER_SS, MASTER_SS), (0, 0, 0, 0))
        ad = ImageDraw.Draw(aura)
        ax, ay, ar = MASTER_SS * 0.52, MASTER_SS * 0.56, MASTER_SS * 0.22
        ad.ellipse([ax - ar, ay - ar, ax + ar, ay + ar], fill=(255, 206, 86, 140))
        aura = aura.filter(ImageFilter.GaussianBlur(MASTER_SS * 0.085))
        fg.alpha_composite(aura)
        refract_source.alpha_composite(aura)

        # 2. Secondary back storm cloud for multi-layered Liquid Glass depth
        back_mask = make_smooth_cloud_mask(MASTER_SS, MASTER_SS * 0.575, MASTER_SS * 0.41, 0.54)
        apply_figma_liquid_glass(
            fg, refract_source, back_mask,
            (195, 200, 255, 42), (160, 168, 245, 72), (195, 198, 255, 108),
            (MASTER_SS * 0.28, MASTER_SS * 0.53),
            rim_rgb=(235, 238, 255), disp_rgb=(175, 160, 255),
            frost_blur_ratio=0.044, rim_strength=0.85,
        )
        refract_source.alpha_composite(fg)

        # 3. Luminous lightning bolt placed BEHIND the main frosted cloud so its top refracts through glass!
        bolt = draw_storm_bolt(MASTER_SS, MASTER_SS * 0.505, MASTER_SS * 0.545)
        fg.alpha_composite(bolt)
        refract_source.alpha_composite(bolt)

        # 4. Main frosted Liquid Glass storm cloud in front (picking up the golden flash glow underneath!)
        cloud_mask = make_smooth_cloud_mask(MASTER_SS, MASTER_SS * 0.475, MASTER_SS * 0.475, 0.80)
        apply_figma_liquid_glass(
            fg, refract_source, cloud_mask,
            cfg["veil_top"], cfg["veil_mid"], cfg["veil_bot"],
            (MASTER_SS * 0.30, MASTER_SS * 0.62),
            rim_rgb=cfg["tint_rim"], disp_rgb=cfg["dispersion"],
            frost_blur_ratio=0.050, rim_strength=1.08,
        )

    elif name == "obsidian":
        # Ghaima signature twin frosted clouds on sleek dark obsidian glass
        back_mask = make_smooth_cloud_mask(MASTER_SS, MASTER_SS * 0.575, MASTER_SS * 0.445, 0.58)
        apply_figma_liquid_glass(
            fg, refract_source, back_mask,
            (225, 232, 248, 38), (195, 206, 226, 66), (220, 228, 244, 102),
            (MASTER_SS * 0.31, MASTER_SS * 0.58),
            rim_rgb=cfg["tint_rim"], disp_rgb=cfg["dispersion"],
            frost_blur_ratio=0.045, rim_strength=0.85,
        )
        refract_source.alpha_composite(fg)

        front_mask = make_smooth_cloud_mask(MASTER_SS, MASTER_SS * 0.465, MASTER_SS * 0.565, 0.82)
        apply_figma_liquid_glass(
            fg, refract_source, front_mask,
            cfg["veil_top"], cfg["veil_mid"], cfg["veil_bot"],
            (MASTER_SS * 0.39, MASTER_SS * 0.73),
            rim_rgb=cfg["tint_rim"], disp_rgb=cfg["dispersion"],
            frost_blur_ratio=0.052, rim_strength=1.05,
        )

    bg_1024 = bg.resize((MASTER, MASTER), Image.LANCZOS)
    fg_1024 = fg.resize((MASTER, MASTER), Image.LANCZOS)
    full = bg_1024.copy()
    full.alpha_composite(fg_1024)
    return bg_1024, fg_1024, full


def make_smooth_rounded_mask(px: int, radius: int) -> Image.Image:
    ss = 4
    m = Image.new("L", (px * ss, px * ss), 0)
    ImageDraw.Draw(m).rounded_rectangle([0, 0, px * ss - 1, px * ss - 1], radius=radius * ss, fill=255)
    return m.resize((px, px), Image.LANCZOS)


def make_smooth_circle_mask(px: int) -> Image.Image:
    ss = 4
    m = Image.new("L", (px * ss, px * ss), 0)
    ImageDraw.Draw(m).ellipse([0, 0, px * ss - 1, px * ss - 1], fill=255)
    return m.resize((px, px), Image.LANCZOS)


def export_extra_variant(name: str, preview_out_dir: Path | None = None):
    bg, fg, full = build_extra_variant(name)

    crop_margin = int(MASTER * 18 / 108)
    safe_crop = full.crop((crop_margin, crop_margin, MASTER - crop_margin, MASTER - crop_margin))

    # Ultra-crisp 384x384 anti-aliased preview for Settings picker
    preview = safe_crop.resize((384, 384), Image.LANCZOS)
    preview.putalpha(make_smooth_rounded_mask(384, 88))
    preview.save(RES / "drawable" / f"app_icon_preview_{name}.webp", "WEBP", quality=96, method=6)

    if preview_out_dir is not None:
        retina = safe_crop.resize((512, 512), Image.LANCZOS)
        retina.putalpha(make_smooth_rounded_mask(512, 116))
        retina.save(preview_out_dir / f"app_icon_extra_{name}.png", "PNG")

    for density, (adaptive_px, legacy_px) in DENSITIES.items():
        mdir = RES / f"mipmap-{density}"
        mdir.mkdir(parents=True, exist_ok=True)
        bg.resize((adaptive_px, adaptive_px), Image.LANCZOS).save(
            mdir / f"ic_launcher_bg_{name}.webp", "WEBP", quality=96, method=6
        )
        fg.resize((adaptive_px, adaptive_px), Image.LANCZOS).save(
            mdir / f"ic_launcher_fg_{name}.webp", "WEBP", quality=96, method=6
        )

        # Legacy square & round launcher icons with 4x anti-aliased masks
        sq = safe_crop.resize((legacy_px, legacy_px), Image.LANCZOS)
        sq.putalpha(make_smooth_rounded_mask(legacy_px, max(4, int(legacy_px * 0.22))))
        sq.save(mdir / f"ic_launcher_{name}.webp", "WEBP", quality=96, method=6)

        rnd = safe_crop.resize((legacy_px, legacy_px), Image.LANCZOS)
        rnd.putalpha(make_smooth_circle_mask(legacy_px))
        rnd.save(mdir / f"ic_launcher_{name}_round.webp", "WEBP", quality=96, method=6)

    # Adaptive icon XMLs
    anydpi = RES / "mipmap-anydpi-v26"
    xml_body = (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
        f'    <background android:drawable="@mipmap/ic_launcher_bg_{name}"/>\n'
        f'    <foreground android:drawable="@mipmap/ic_launcher_fg_{name}"/>\n'
        '    <monochrome android:drawable="@drawable/ic_launcher_monochrome"/>\n'
        '</adaptive-icon>\n'
    )
    (anydpi / f"ic_launcher_{name}.xml").write_text(xml_body, encoding="utf-8")
    (anydpi / f"ic_launcher_{name}_round.xml").write_text(xml_body, encoding="utf-8")
    print(f"Exported {name}")


if __name__ == "__main__":
    for v in EXTRA_VARIANTS:
        export_extra_variant(v)
    print("Done generating 4 extra Figma Liquid Glass app icons.")
