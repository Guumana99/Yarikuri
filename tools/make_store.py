#!/usr/bin/env python3
"""Makes the store screenshots (docs/store/screenshots/NN_name.png, 1080 x 1920) from the raw screens.

  1. `./gradlew recordRoborazziDebug --tests "*StoreShotsTest" --console=plain` takes the screens
     (dark, upright, the fixed sample of December 2026, no ad) into app/build/shots/store/NAME.png.
  2. This script lays each on a sheet: a short text on top (two lines at most, Noto Serif JP Medium, the
     serif of the app's headings, in the text colour) and the screen below it with rounded corners.
     No frame of a device. The texts are in tools/store_captions.txt.

The sheet is 1080 x 1920 (9:16), the ground #0F1013 (the app's own ground, so a hairline in the line
colour marks the edge of the screen). PNG.

Needs Pillow and fontTools:  python3 -m pip install pillow fonttools
Usage: python3 tools/make_store.py [NAME ...]      (all of them when no name is given)
"""
import sys
from pathlib import Path

from fontTools.ttLib import TTFont
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
RAW = ROOT / "app/build/shots/store"
OUT = ROOT / "docs/store/screenshots"
CAPTIONS = ROOT / "tools/store_captions.txt"
SERIF = ROOT / "app/src/main/res/font/noto_serif_jp_medium_subset.ttf"

W, H = 1080, 1920
GROUND = (0x0F, 0x10, 0x13)
TEXT = (0xED, 0xEA, 0xE3)
LINE = (0x2A, 0x2D, 0x33)
ACTION_BAR = 0  # nothing is cut off the top of a raw screen (the test activity's title bar is hidden)
MARGIN = 90  # left and right
SCREEN_W = W - 2 * MARGIN
BOTTOM = 70  # room under the screen
CORNER = 44
FONT_SIZE = 70
LINE_HEIGHT = 100
TEXT_TOP = 126
SS = 2  # the rounded corners are drawn at twice the size


def captions():
    result = {}
    for line in CAPTIONS.read_text(encoding="utf-8").splitlines():
        if line.strip() and not line.startswith("#"):
            name, text = line.split("\t", 1)
            result[name] = text.split("|")
    return result


def check_glyphs(lines):
    have = set(TTFont(SERIF).getBestCmap())
    missing = sorted({c for l in lines for c in l if not c.isspace() and ord(c) not in have})
    if missing:
        sys.exit(f"not in the serif subset (run tools/make_fonts.py): {missing}")


def rounded(image: Image.Image) -> Image.Image:
    """The screen with rounded corners and a hairline round it, on a transparent ground."""
    w, h = image.size
    big = Image.new("L", (w * SS, h * SS), 0)
    ImageDraw.Draw(big).rounded_rectangle([0, 0, w * SS - 1, h * SS - 1], radius=CORNER * SS, fill=255)
    mask = big.resize((w, h), Image.LANCZOS)
    out = image.convert("RGBA")
    out.putalpha(mask)
    ring = Image.new("RGBA", (w * SS, h * SS), (0, 0, 0, 0))
    ImageDraw.Draw(ring).rounded_rectangle(
        [0, 0, w * SS - 1, h * SS - 1], radius=CORNER * SS, outline=LINE + (255,), width=2 * SS)
    return Image.alpha_composite(out, ring.resize((w, h), Image.LANCZOS))


def main():
    texts = captions()
    names = sys.argv[1:] or sorted(texts)
    OUT.mkdir(parents=True, exist_ok=True)
    font = ImageFont.truetype(str(SERIF), FONT_SIZE)
    for name in names:
        lines = texts[name]
        if len(lines) > 2:
            sys.exit(f"{name}: two lines at most")
        check_glyphs(lines)
        sheet = Image.new("RGB", (W, H), GROUND)
        draw = ImageDraw.Draw(sheet)
        for i, line in enumerate(lines):
            width = draw.textlength(line, font=font)
            if MARGIN + width > W - MARGIN:
                sys.exit(f"{name}: '{line}' does not fit the width")
            draw.text((MARGIN, TEXT_TOP + i * LINE_HEIGHT), line, font=font, fill=TEXT, anchor="la")
        raw = Image.open(RAW / f"{name}.png").convert("RGB")
        screen = raw.crop((0, ACTION_BAR, raw.width, raw.height))
        height = round(screen.height * SCREEN_W / screen.width)
        top = H - BOTTOM - height
        if top < TEXT_TOP + 2 * LINE_HEIGHT:
            sys.exit(f"{name}: the screen is too tall ({height}px) for the text above it")
        shown = rounded(screen.resize((SCREEN_W, height), Image.LANCZOS))
        sheet.paste(shown, (MARGIN, top), shown)
        target = OUT / f"{name}.png"
        sheet.save(target, optimize=True)
        print(f"{target.relative_to(ROOT)}  {sheet.width}x{sheet.height}  {target.stat().st_size} bytes  top of screen y={top}")


if __name__ == "__main__":
    main()
