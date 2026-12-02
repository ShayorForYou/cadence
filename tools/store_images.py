#!/usr/bin/env python3
"""Builds the README / store images from plain screenshots.

    python3 tools/store_images.py

Reads docs/images/store/screens/*.png (phone screenshots; the status bar is painted over) and writes, next to them in
docs/images/store/:
  01-home.png … 06-settings.png   captioned 1080×1920 shots, in listing order
  feature-graphic.png             the 1024×500 feature graphic

Needs Pillow (pip install pillow). Uses the app's own typeface, Manrope, so the images match the app.
"""
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = Path(__file__).resolve().parent.parent
FONT = ROOT / "app/src/main/res/font/manrope.ttf"
STORE = ROOT / "docs/images/store"
SCREENS = STORE / "screens"

# The app's dark palette (ui/theme/Theme.kt) with the Sage accent as it renders in dark mode.
BG = (17, 18, 21)
SURFACE = (26, 27, 31)
EDGE = (44, 46, 52)
TEXT = (236, 237, 239)
DIM = (154, 157, 164)
ACCENT = (148, 201, 169)

# (output name, source screenshot, title, subtitle)
SHOTS = [
    ("01-home", "home", "Everything at a glance", "Battery and noise control, live"),
    ("02-sound", "sound", "Shape your sound", "Presets and a six-band custom EQ"),
    ("03-controls", "controls", "Every touch, your way", "Choose what each gesture does"),
    ("04-noise-modes", "noise-modes", "Your noise modes", "Pick what a gesture switches between"),
    ("05-playing", "playing", "Play, check and find", "Now playing, sound check and ring"),
    ("06-settings", "settings", "Fine-tune the rest", "Listening, alerts and appearance"),
]


def font(size: int, weight: str = "Regular") -> ImageFont.FreeTypeFont:
    f = ImageFont.truetype(str(FONT), size)
    f.set_variation_by_name(weight)
    return f


def glow(size, centre, radius, colour, strength) -> Image.Image:
    """A soft pool of colour that fades to nothing, so it has no edges."""
    layer = Image.new("RGBA", size, colour + (0,))
    d = ImageDraw.Draw(layer)
    cx, cy = centre
    d.ellipse((cx - radius, cy - radius, cx + radius, cy + radius), fill=colour + (int(255 * strength),))
    return layer.filter(ImageFilter.GaussianBlur(radius * 0.55))


def background(size) -> Image.Image:
    w, h = size
    img = Image.new("RGBA", size, BG + (255,))
    img.alpha_composite(glow(size, (w // 2, int(h * 0.05)), int(w * 0.55), ACCENT, 0.22))
    img.alpha_composite(glow(size, (int(w * 0.9), int(h * 0.95)), int(w * 0.35), ACCENT, 0.07))
    return img


def rounded(img: Image.Image, radius: int) -> Image.Image:
    mask = Image.new("L", img.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, img.width - 1, img.height - 1), radius, fill=255)
    out = img.convert("RGBA")
    out.putalpha(mask)
    return out


def clean_status_bar(screen: Image.Image) -> Image.Image:
    """Paints over the status bar (clock, battery, network speed) in the colour just below it, so every shot
    has the same quiet, empty bar whatever the phone showed when it was captured."""
    img = screen.convert("RGB").copy()
    bar = round(img.height * 0.05)  # ~115 px on a 2340 px tall screen; the bar's icons sit well inside it
    row = [img.getpixel((x, bar + 6)) for x in range(0, img.width, 8)]
    colour = tuple(sorted(c[i] for c in row)[len(row) // 2] for i in range(3))  # the row's median colour
    ImageDraw.Draw(img).rectangle((0, 0, img.width, bar), fill=colour)
    # Fade the painted bar into the screen below it, so there's no seam where they meet.
    fade = 48
    below = img.crop((0, bar, img.width, bar + fade))
    solid = Image.new("RGB", below.size, colour)
    ramp = Image.linear_gradient("L").resize(below.size)  # 0 at the top edge … 255 at the bottom
    img.paste(Image.composite(below, solid, ramp), (0, bar))
    return img


def phone(screen: Image.Image, width: int, radius: int) -> Image.Image:
    """The screenshot as a phone face: rounded, with a fine edge like the app's cards."""
    s = clean_status_bar(screen).resize((width, round(screen.height * width / screen.width)), Image.LANCZOS)
    bezel = 10
    frame = Image.new("RGBA", (s.width + bezel * 2, s.height + bezel * 2), (0, 0, 0, 0))
    ImageDraw.Draw(frame).rounded_rectangle(
        (0, 0, frame.width - 1, frame.height - 1), radius + bezel, fill=(8, 8, 10, 255), outline=EDGE, width=3
    )
    frame.alpha_composite(rounded(s, radius), (bezel, bezel))
    return frame


def shadow(size, box, radius, blur, opacity) -> Image.Image:
    layer = Image.new("RGBA", size, (0, 0, 0, 0))
    ImageDraw.Draw(layer).rounded_rectangle(box, radius, fill=(0, 0, 0, int(255 * opacity)))
    return layer.filter(ImageFilter.GaussianBlur(blur))


def centred(d: ImageDraw.ImageDraw, y: int, text: str, f, fill, width: int):
    w = d.textlength(text, font=f)
    d.text(((width - w) / 2, y), text, font=f, fill=fill)


def captioned(screen: Image.Image, title: str, subtitle: str) -> Image.Image:
    W, H = 1080, 1920
    img = background((W, H))
    d = ImageDraw.Draw(img)
    centred(d, 132, title, font(76, "Bold"), TEXT, W)
    centred(d, 236, subtitle, font(40, "Medium"), DIM, W)

    face = phone(screen, 800, 64)
    x, y = (W - face.width) // 2, 380
    img.alpha_composite(shadow((W, H), (x + 10, y + 30, x + face.width - 10, y + face.height), 70, 40, 0.55))
    img.alpha_composite(face, (x, y))  # runs off the bottom edge, like a phone held up to the camera
    return img.convert("RGB")


def feature_graphic(screen: Image.Image) -> Image.Image:
    W, H = 1024, 500
    img = Image.new("RGBA", (W, H), BG + (255,))
    img.alpha_composite(glow((W, H), (300, 120), 420, ACCENT, 0.20))
    img.alpha_composite(glow((W, H), (820, 460), 300, ACCENT, 0.12))
    d = ImageDraw.Draw(img)

    left = 64
    d.text((left, 118), "Cadence", font=font(92, "Bold"), fill=TEXT)
    d.text((left, 236), "Your OnePlus Buds 4,", font=font(34, "Medium"), fill=DIM)
    d.text((left, 280), "beautifully in control.", font=font(34, "Medium"), fill=DIM)

    # Three quiet pills: what it doesn't do.
    px, py = left, 362
    for label in ("No account", "No ads", "No internet"):
        f = font(22, "SemiBold")
        tw = d.textlength(label, font=f)
        d.rounded_rectangle((px, py, px + tw + 36, py + 44), 22, fill=(36, 48, 42), outline=(62, 84, 72), width=1)
        d.text((px + 18, py + 9), label, font=f, fill=ACCENT)
        px += tw + 36 + 12

    # The app itself, tilted a touch and running off the bottom-right.
    face = phone(screen, 330, 34)
    tilt = face.rotate(-8, resample=Image.BICUBIC, expand=True)
    x, y = 640, 54
    img.alpha_composite(shadow((W, H), (x + 30, y + 40, x + tilt.width - 30, y + tilt.height), 40, 30, 0.5))
    img.alpha_composite(tilt, (x, y))
    return img.convert("RGB")


def main():
    missing = [src for _, src, *_ in SHOTS if not (SCREENS / f"{src}.png").exists()]
    if missing:
        raise SystemExit(f"Missing screenshots in {SCREENS}: {', '.join(missing)}")
    for name, src, title, subtitle in SHOTS:
        captioned(Image.open(SCREENS / f"{src}.png"), title, subtitle).save(STORE / f"{name}.png", optimize=True)
        print("wrote", f"{name}.png")
    feature_graphic(Image.open(SCREENS / "home.png")).save(STORE / "feature-graphic.png", optimize=True)
    print("wrote feature-graphic.png")


if __name__ == "__main__":
    main()
