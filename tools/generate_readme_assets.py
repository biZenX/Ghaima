"""Generate updated README hero banner (docs/assets/ghaima-banner.png)
and dynamic icon showcase strip (docs/assets/dynamic-icons-strip.png)
using Ghaima's new v2 Liquid Glass icons and bundled typography.
"""

from pathlib import Path
import math
from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "docs" / "assets"
ASSETS.mkdir(parents=True, exist_ok=True)

RES = ROOT / "app" / "src" / "main" / "res"
FONT_SANS = RES / "font" / "google_sans_flex.ttf"
AVATAR = RES / "drawable" / "avatar.webp"

# Use the crisp 512px/256px launcher assets from the standalone pack or mipmaps
PACK_LAUNCHER = Path(r"c:\Users\Madvillian\Downloads\ghaima-glass-icons\icons\launcher")


def load_launcher_icon(name: str, size: int) -> Image.Image:
    if name == "default":
        p = ASSETS / "ghaima-icon.png"
        if not p.exists():
            p = RES / "drawable" / "app_icon_preview_default.webp"
        return Image.open(p).convert("RGBA").resize((size, size), Image.LANCZOS)
    p = PACK_LAUNCHER / f"ghaima_launcher_{name}.png"
    if not p.exists():
        p = RES / "drawable" / f"app_icon_preview_{name}.webp"
    return Image.open(p).convert("RGBA").resize((size, size), Image.LANCZOS)


def font(size: int, weight: str = "regular") -> ImageFont.FreeTypeFont:
    # Prefer Segoe UI Bold / SemiBold on Windows for clean bold rendering alongside Google Sans Flex
    win_fonts = Path(r"C:\Windows\Fonts")
    if weight == "bold":
        for cand in [win_fonts / "segoeuib.ttf", win_fonts / "arialbd.ttf", FONT_SANS]:
            if cand.exists():
                return ImageFont.truetype(str(cand), size)
    elif weight == "semibold":
        for cand in [win_fonts / "seguisb.ttf", win_fonts / "segoeuib.ttf", FONT_SANS]:
            if cand.exists():
                return ImageFont.truetype(str(cand), size)
    for cand in [win_fonts / "segoeui.ttf", FONT_SANS]:
        if cand.exists():
            return ImageFont.truetype(str(cand), size)
    return ImageFont.load_default()


def draw_scalloped_halo(size_wh, cx, cy, r_base, lobes=9, amp=0.075, color=(36, 98, 210, 62)):
    w, h = size_wh
    layer = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    pts = []
    steps = 360
    for i in range(steps):
        ang = (i / steps) * 2.0 * math.pi
        r = r_base * (1.0 + amp * math.sin(lobes * ang))
        pts.append((cx + math.cos(ang) * r, cy + math.sin(ang) * r))
    ImageDraw.Draw(layer).polygon(pts, fill=color)
    return layer


def add_drop_shadow(canvas: Image.Image, icon: Image.Image, xy, blur=28, dy=18, alpha_scale=0.42):
    x, y = xy
    sh = Image.new("RGBA", icon.size, (0, 12, 38, 0))
    sh.putalpha(icon.split()[3].point(lambda p: int(p * alpha_scale)))
    pad = blur * 2
    padded = Image.new("RGBA", (icon.width + pad * 2, icon.height + pad * 2), (0, 0, 0, 0))
    padded.alpha_composite(sh, (pad, pad))
    padded = padded.filter(ImageFilter.GaussianBlur(blur))
    canvas.alpha_composite(padded, (x - pad, y - pad + dy))
    canvas.alpha_composite(icon, (x, y))


def generate_banner():
    W, H = 1600, 720
    # Smooth midnight-slate to deep azure background gradient
    small = Image.new("RGBA", (320, 144))
    px = small.load()
    for y in range(144):
        ty = y / 143.0
        for x in range(320):
            tx = x / 319.0
            t = 0.65 * tx + 0.35 * ty
            r = int(11 + (20 - 11) * t)
            g = int(17 + (32 - 17) * t)
            b = int(34 + (62 - 34) * t)
            px[x, y] = (r, g, b, 255)
    bg = small.resize((W, H), Image.BICUBIC)

    # Soft azure ambient glow behind the right hero icon
    glow = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    gd.ellipse([860, 40, 1520, 680], fill=(16, 118, 252, 72))
    gd.ellipse([80, 380, 560, 740], fill=(42, 126, 238, 30))
    glow = glow.filter(ImageFilter.GaussianBlur(110))
    bg.alpha_composite(glow)

    # Material 3 Expressive scalloped halo behind main icon
    halo = draw_scalloped_halo((W, H), 1205, 345, 255, lobes=9, amp=0.068, color=(52, 118, 230, 48))
    bg.alpha_composite(halo)

    # Secondary floating dynamic icons (Day, Night, Rain) flanking the official Ghaima hero icon
    night_ic = load_launcher_icon("night", 118)
    day_small_ic = load_launcher_icon("day", 118)
    rain_ic = load_launcher_icon("rain", 118)
    hero_ic = load_launcher_icon("default", 300)

    add_drop_shadow(bg, day_small_ic, (940, 138), blur=18, dy=12, alpha_scale=0.35)
    add_drop_shadow(bg, night_ic, (1372, 178), blur=18, dy=12, alpha_scale=0.38)
    add_drop_shadow(bg, rain_ic, (1340, 458), blur=18, dy=12, alpha_scale=0.38)
    add_drop_shadow(bg, hero_ic, (1055, 195), blur=34, dy=22, alpha_scale=0.50)

    draw = ImageDraw.Draw(bg)

    # Top-left badge: mini official Ghaima icon + v1.0.0 pill
    mini_ic = load_launcher_icon("default", 52)
    bg.alpha_composite(mini_ic, (92, 108))

    pill_x0, pill_y0, pill_x1, pill_y1 = 160, 112, 286, 156
    draw.rounded_rectangle([pill_x0, pill_y0, pill_x1, pill_y1], radius=22, fill=(214, 230, 255, 245))
    f_pill = font(24, "bold")
    tb = draw.textbbox((0, 0), "v1.0.0", font=f_pill)
    tw, th = tb[2] - tb[0], tb[3] - tb[1]
    draw.text(
        (pill_x0 + (pill_x1 - pill_x0 - tw) / 2, pill_y0 + (pill_y1 - pill_y0 - th) / 2 - 3),
        "v1.0.0",
        font=f_pill,
        fill=(14, 28, 56, 255),
    )

    # Title & subtitle
    f_title = font(104, "bold")
    f_sub = font(33, "regular")
    draw.text((90, 198), "Ghaima", font=f_title, fill=(248, 251, 255, 255))
    draw.text((94, 326), "Material 3 Expressive Weather for Android", font=f_sub, fill=(176, 198, 234, 255))

    # Feature bullets with colored scalloped/dot accents
    bullets = [
        ((78, 172, 255), "Real-time AGSL Liquid Glass & 120Hz skies"),
        ((255, 210, 74), "Dynamic Liquid Glass icon & 24-icon weather pack"),
        ((126, 224, 184), "Expressive Material You & OLED Glance widgets"),
        ((178, 168, 255), "Native Arabic RTL & English · In-App Updates"),
    ]
    f_bul = font(25, "regular")
    by = 398
    for col, text in bullets:
        draw.ellipse([96, by + 9, 112, by + 25], fill=col + (255,))
        draw.text((128, by), text, font=f_bul, fill=(224, 234, 250, 245))
        by += 44

    # Bottom developer pill with circular avatar (drawn on RGBA overlay for true translucency)
    dp_x0, dp_y0, dp_x1, dp_y1 = 92, 594, 494, 654
    pill_overlay = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    ImageDraw.Draw(pill_overlay).rounded_rectangle(
        [dp_x0, dp_y0, dp_x1, dp_y1],
        radius=30,
        fill=(255, 255, 255, 22),
        outline=(255, 255, 255, 64),
        width=2,
    )
    bg.alpha_composite(pill_overlay)
    draw = ImageDraw.Draw(bg)
    if AVATAR.exists():
        av = Image.open(AVATAR).convert("RGBA").resize((44, 44), Image.LANCZOS)
        amask = Image.new("L", (44, 44), 0)
        ImageDraw.Draw(amask).ellipse([0, 0, 43, 43], fill=255)
        av.putalpha(amask)
        bg.alpha_composite(av, (dp_x0 + 10, dp_y0 + 8))

    f_dev = font(23, "semibold")
    draw.text((dp_x0 + 68, dp_y0 + 14), "Made by Abdulrhman (biZenX)", font=f_dev, fill=(242, 246, 255, 255))

    out = ASSETS / "ghaima-banner.png"
    bg.convert("RGB").save(out, "PNG", optimize=True)
    print(f"Saved {out}")


def generate_dynamic_strip():
    W, H = 1200, 290
    canvas = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    draw = ImageDraw.Draw(canvas)
    draw.rounded_rectangle(
        [0, 0, W - 1, H - 1],
        radius=36,
        fill=(14, 22, 42, 255),
        outline=(255, 255, 255, 28),
        width=2,
    )

    items = [
        ("day", "Day · نهار"),
        ("cloudy", "Cloudy · غائم"),
        ("rain", "Rain · مطر"),
        ("night", "Night · ليل"),
    ]
    f_lbl = font(22, "semibold")
    col_w = W // 4
    for idx, (name, label) in enumerate(items):
        ic = load_launcher_icon(name, 168)
        cx = col_w * idx + col_w // 2
        add_drop_shadow(canvas, ic, (cx - 84, 34), blur=20, dy=12, alpha_scale=0.45)
        # Keep label Latin-only for clean PIL rendering (Windows Segoe UI handles Arabic shaping poorly without fribidi)
        en_label = label.split(" · ")[0]
        tb = draw.textbbox((0, 0), en_label, font=f_lbl)
        tw = tb[2] - tb[0]
        draw.text((cx - tw / 2, 224), en_label, font=f_lbl, fill=(218, 232, 252, 245))

    out = ASSETS / "dynamic-icons-strip.png"
    canvas.save(out, "PNG", optimize=True)
    print(f"Saved {out}")


if __name__ == "__main__":
    generate_banner()
    generate_dynamic_strip()
