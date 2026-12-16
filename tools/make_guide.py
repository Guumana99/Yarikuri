#!/usr/bin/env python3
"""Makes the pictures of the guide (app/src/main/assets/guide/*.webp) from the raw screens.

  1. `./gradlew recordRoborazziDebug --tests "*GuideShotsTest" --console=plain` takes the raw screens
     (dark, upright, the fixed sample of December 2026) into app/build/shots/guide/NAME.png, with
     NAME.json beside each: the size and, for every "anchor" (a thing to be circled), its place.
  2. This script cuts the title bar off the top, draws the circles, arrows and number badges that
     tools/guide_marks.json asks for, and writes small WebP files.

When a screen changes, take the screens again and run this again; when a mark is in the wrong place,
change tools/guide_marks.json (see the "format" there).

Needs Pillow:  python3 -m pip install pillow
Usage: python3 tools/make_guide.py [NAME ...]      (all of them when no name is given)
"""
import json
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
RAW = ROOT / "app/build/shots/guide"
OUT = ROOT / "app/src/main/assets/guide"
MARKS = ROOT / "tools/guide_marks.json"
FONT = ROOT / "app/src/main/res/font/inter_semibold.ttf"

SCALE = 2  # drawn at twice the size, then made smaller, so that the lines are smooth


def hex_color(text: str):
    text = text.lstrip("#")
    return tuple(int(text[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


class Sheet:
    """One screen: its size (after the title bar is cut off) and the places of its anchors."""

    def __init__(self, meta: dict):
        self.w = meta["width"]
        self.h = meta["height"] - meta["actionBar"]
        self.ratio = self.h / self.w
        # Every length is in units of the picture's width, up and down too, so that 0.01 is the same
        # long both ways. (Only the numbers written by hand as a place on the page are fractions of
        # the height: see coordinate().)
        bar = meta["actionBar"]
        self.anchors = {
            k: (l / self.w, (t - bar) / self.w, r / self.w, (b - bar) / self.w)
            for k, (l, t, r, b) in meta["anchors"].items()
        }

    def anchor(self, name: str):
        if name not in self.anchors:
            sys.exit(f"anchor '{name}' is not in the raw screen (take the screens again?)")
        return self.anchors[name]

    def coordinate(self, spec, axis: int):
        """A number is a fraction of the picture's width (x) or height (y); [anchor, f] is f of the way
        across the anchor."""
        if isinstance(spec, (int, float)):
            return float(spec) * (self.ratio if axis == 1 else 1.0)
        name, f = spec
        box = self.anchor(name)
        low, high = (box[0], box[2]) if axis == 0 else (box[1], box[3])
        return low + (high - low) * f

    def point(self, spec):
        x = self.coordinate(spec["x"], 0) + spec.get("dx", 0.0)
        y = self.coordinate(spec["y"], 1) + spec.get("dy", 0.0)
        return x, y


def rect_of(sheet: Sheet, mark: dict, pad: float):
    """The box a circle goes around: the union of the anchors, or a box of fractions."""
    if "box" in mark:
        x0, y0, x1, y1 = mark["box"]
        y0, y1 = y0 * sheet.ratio, y1 * sheet.ratio
    else:
        boxes = [sheet.anchor(n) for n in mark["around"]]
        x0 = min(b[0] for b in boxes)
        y0 = min(b[1] for b in boxes)
        x1 = max(b[2] for b in boxes)
        y1 = max(b[3] for b in boxes)
    if "x" in mark:
        x0, x1 = mark["x"]
    gl, gt, gr, gb = mark.get("grow", [0, 0, 0, 0])
    x0, x1 = x0 - pad - gl, x1 + pad + gr
    y0, y1 = y0 - pad - gt, y1 + pad + gb
    return x0, y0, x1, y1


def draw_marks(image: Image.Image, sheet: Sheet, marks: list, style: dict) -> Image.Image:
    big = image.resize((image.width * SCALE, image.height * SCALE), Image.LANCZOS).convert("RGBA")
    layer = Image.new("RGBA", big.size, (0, 0, 0, 0))
    draw = ImageDraw.Draw(layer)
    gold = hex_color(style["color"])
    ground = hex_color(style["ground"])
    w = big.width
    line = max(2, round(w * style["line"]))
    pad = style["pad"]
    radius = w * style["radius"]
    font = ImageFont.truetype(str(FONT), round(w * style["badge"] * 1.05))

    def px(p):
        return p[0] * w, p[1] * w

    for mark in marks:
        shape = mark["shape"]
        if shape == "rect":
            x0, y0, x1, y1 = rect_of(sheet, mark, mark.get("pad", pad))
            draw.rounded_rectangle([x0 * w, y0 * w, x1 * w, y1 * w], radius=radius, outline=gold, width=line)
        elif shape == "arrow":
            a, b = px(sheet.point(mark["from"])), px(sheet.point(mark["to"]))
            dx, dy = b[0] - a[0], b[1] - a[1]
            length = (dx * dx + dy * dy) ** 0.5
            ux, uy = dx / length, dy / length
            head = line * 4.2
            neck = (b[0] - ux * head * 0.8, b[1] - uy * head * 0.8)
            draw.line([a, neck], fill=gold, width=line)
            left = (b[0] - ux * head - uy * head * 0.55, b[1] - uy * head + ux * head * 0.55)
            right = (b[0] - ux * head + uy * head * 0.55, b[1] - uy * head - ux * head * 0.55)
            draw.polygon([b, left, right], fill=gold)
            r = line / 2
            draw.ellipse([a[0] - r, a[1] - r, a[0] + r, a[1] + r], fill=gold)
        elif shape == "badge":
            cx, cy = px(sheet.point(mark["at"]))
            r = w * style["badge"]
            draw.ellipse([cx - r, cy - r, cx + r, cy + r], fill=gold)
            draw.text((cx, cy), str(mark["n"]), font=font, fill=ground, anchor="mm")
        else:
            sys.exit(f"unknown shape {shape}")
    out = Image.alpha_composite(big, layer).convert("RGB")
    return out.resize((image.width, image.height), Image.LANCZOS)


def main():
    config = json.loads(MARKS.read_text(encoding="utf-8"))
    style = config["style"]
    names = sys.argv[1:] or sorted(config["images"])
    OUT.mkdir(parents=True, exist_ok=True)
    total = 0
    for name in names:
        raw = Image.open(RAW / f"{name}.png").convert("RGB")
        meta = json.loads((RAW / f"{name}.json").read_text(encoding="utf-8"))
        sheet = Sheet(meta)
        screen = raw.crop((0, meta["actionBar"], raw.width, raw.height))
        width = style["outputWidth"]
        small = screen.resize((width, round(screen.height * width / screen.width)), Image.LANCZOS)
        marked = draw_marks(small, sheet, config["images"][name], style)
        target = OUT / f"{name}.webp"
        marked.save(target, "WEBP", quality=style["quality"], method=6)
        total += target.stat().st_size
        print(f"{target.relative_to(ROOT)}  {marked.width}x{marked.height}  {target.stat().st_size} bytes")
    print(f"{len(names)} pictures, {total} bytes")


if __name__ == "__main__":
    main()
