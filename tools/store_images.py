#!/usr/bin/env python3
"""Builds the README / store images from plain screenshots.

    python3 tools/store_images.py

Reads docs/images/store/screens/*.png (phone screenshots; the status bar is painted over) and writes, next to them in
docs/images/store/:
  01-home.png … 07-settings.png   captioned 1080×1920 shots, in listing order
  feature-graphic.png             the 1024×500 feature graphic
  device-switching.png            the README's device switching banner, from switch-phone/-busy/-mac.png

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
    ("02-switch", "switch-mac", "Switch devices in one tap", "Move your music, stay connected"),
    ("03-sound", "sound", "Shape your sound", "Presets and a six-band custom EQ"),
    ("04-controls", "controls", "Every touch, your way", "Choose what each gesture does"),
    ("05-noise-modes", "noise-modes", "Your noise modes", "Pick what a gesture switches between"),
    ("06-playing", "playing", "Play, check and find", "Now playing, sound check and ring"),
    ("07-settings", "settings", "Fine-tune the rest", "Listening, alerts and appearance"),
]

# The "Audio source" card in the switch-*.png screenshots (1080×2340, scrolled so "Noise control" sits at the top), and the
# steps the banner shows.
SOURCE_CARD = (53, 789, 1027, 1159)  # the two rows, without the footer line
SWITCH_STEPS = [("switch-phone", "Music on this phone"), ("switch-busy", "One tap: switching"), ("switch-mac", "Music on your laptop")]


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


def pill(d: ImageDraw.ImageDraw, x: int, y: int, label: str, f, height: int) -> int:
    """An accent-tinted pill like the app's chips; returns its right edge."""
    tw = d.textlength(label, font=f)
    pad = height // 2 + 2
    d.rounded_rectangle((x, y, x + tw + pad * 2, y + height), height // 2, fill=(36, 48, 42), outline=(62, 84, 72), width=1)
    top = y + (height - (f.getbbox(label)[3] + f.getbbox(label)[1])) / 2
    d.text((x + pad, top), label, font=f, fill=ACCENT)
    return round(x + tw + pad * 2)


def wrap(d: ImageDraw.ImageDraw, text: str, f, width: int) -> list[str]:
    lines, line = [], ""
    for word in text.split():
        trial = f"{line} {word}".strip()
        if d.textlength(trial, font=f) <= width or not line:
            line = trial
        else:
            lines.append(line)
            line = word
    return lines + [line]


def check(d: ImageDraw.ImageDraw, x: int, y: int, size: int):
    """A small solid accent dot with a check, like the app's selected mark."""
    d.ellipse((x, y, x + size, y + size), fill=ACCENT)
    s = size / 24
    d.line([(x + 7 * s, y + 12.5 * s), (x + 10.5 * s, y + 16 * s), (x + 17 * s, y + 9 * s)], fill=BG, width=max(2, round(2.6 * s)), joint="curve")


def device_switching() -> Image.Image:
    """The README banner: what device switching does, beside the real card in its three states."""
    W, H = 1600, 1040
    img = Image.new("RGBA", (W, H), BG + (255,))
    img.alpha_composite(glow((W, H), (330, 160), 520, ACCENT, 0.18))
    img.alpha_composite(glow((W, H), (1250, 980), 420, ACCENT, 0.10))
    d = ImageDraw.Draw(img)

    left, text_w = 96, 560
    pill(d, left, 214, "Signature feature", font(24, "Bold"), 46)
    d.text((left, 296), "Switch devices", font=font(76, "Bold"), fill=TEXT)
    d.text((left, 384), "in one tap", font=font(76, "Bold"), fill=ACCENT)
    y = 500
    body = font(32, "Medium")
    for line in wrap(d, "Your Buds 4 stay connected to your phone and your laptop. Choose which one plays, right from Cadence.", body, text_w):
        d.text((left, y), line, font=body, fill=DIM)
        y += 46
    y += 34
    item = font(30, "SemiBold")
    for label in ("Works while music is playing", "Both stay connected for calls", "No re-pairing, no disconnecting"):
        check(d, left, y + 2, 34)
        d.text((left + 54, y), label, font=item, fill=TEXT)
        y += 58

    # The card itself, as it looks before, during and after a switch, joined by a quiet timeline.
    card_w = 700
    x = W - card_w - 96
    scale = card_w / (SOURCE_CARD[2] - SOURCE_CARD[0])
    card_h = round((SOURCE_CARD[3] - SOURCE_CARD[1]) * scale)
    label_f = font(24, "SemiBold")
    step_h = 40 + card_h
    gap = 22
    top = (H - (3 * step_h + 2 * gap)) // 2
    rail_x = x - 44
    d.line([(rail_x, top + 16), (rail_x, top + 2 * (step_h + gap) + 16)], fill=EDGE, width=3)
    for i, (src, label) in enumerate(SWITCH_STEPS):
        sy = top + i * (step_h + gap)
        d.ellipse((rail_x - 13, sy + 3, rail_x + 13, sy + 29), fill=ACCENT if i != 1 else SURFACE, outline=ACCENT, width=3)
        n = str(i + 1)
        nf = font(17, "Bold")
        d.text((rail_x - d.textlength(n, font=nf) / 2, sy + 5), n, font=nf, fill=BG if i != 1 else ACCENT)
        d.text((x + 6, sy), label, font=label_f, fill=DIM)
        card = Image.open(SCREENS / f"{src}.png").convert("RGB").crop(SOURCE_CARD)
        card = rounded(card.resize((card_w, card_h), Image.LANCZOS), round(60 * scale))
        cy = sy + 40
        img.alpha_composite(shadow((W, H), (x + 8, cy + 14, x + card_w - 8, cy + card_h + 6), 44, 22, 0.45))
        img.alpha_composite(card, (x, cy))
        ImageDraw.Draw(img).rounded_rectangle((x, cy, x + card_w - 1, cy + card_h - 1), round(60 * scale), outline=EDGE, width=2)
    return img.convert("RGB")


def feature_graphic(screen: Image.Image) -> Image.Image:
    W, H = 1024, 500
    img = Image.new("RGBA", (W, H), BG + (255,))
    img.alpha_composite(glow((W, H), (300, 120), 420, ACCENT, 0.20))
    img.alpha_composite(glow((W, H), (820, 460), 300, ACCENT, 0.12))
    d = ImageDraw.Draw(img)

    left = 64
    pill(d, left, 70, "New: one-tap device switching", font(19, "Bold"), 38)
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
    needed = [src for _, src, *_ in SHOTS] + [src for src, _ in SWITCH_STEPS]
    missing = [src for src in dict.fromkeys(needed) if not (SCREENS / f"{src}.png").exists()]
    if missing:
        raise SystemExit(f"Missing screenshots in {SCREENS}: {', '.join(missing)}")
    for name, src, title, subtitle in SHOTS:
        captioned(Image.open(SCREENS / f"{src}.png"), title, subtitle).save(STORE / f"{name}.png", optimize=True)
        print("wrote", f"{name}.png")
    feature_graphic(Image.open(SCREENS / "home.png")).save(STORE / "feature-graphic.png", optimize=True)
    print("wrote feature-graphic.png")
    device_switching().save(STORE / "device-switching.png", optimize=True)
    print("wrote device-switching.png")


if __name__ == "__main__":
    main()
