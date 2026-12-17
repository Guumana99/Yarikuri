#!/usr/bin/env python3
"""Makes the app icon's vector drawables (docs/デザイン.md, "アイコン").

One drawing, "splitting into bags": a coin with a yen sign, three lines branching from it, three
envelopes (each with a flap and a yen sign). Everything is built from the coordinates below in a
108 x 108 viewport (the adaptive icon canvas), then written as VectorDrawables whose single path
has real holes (even-odd), so the yen signs and the flaps are cut out of the gold and show the
background. The yen sign is drawn with strokes, never with a font.

  app/src/main/res/drawable/ic_launcher_foreground.xml  adaptive icon foreground (108dp)
  app/src/main/res/drawable/ic_launcher_monochrome.xml  themed icon: no yen in the envelopes
  app/src/debug/res/drawable/ic_launcher_foreground_white.xml  the trial icon on a white ground (debug builds only)
  app/src/main/res/drawable/ic_splash_icon.xml          splash screen icon (288dp canvas, the drawing in
                                                        the 192dp circle), the full drawing, no background

The foreground leaves the yen of the envelopes out when LAUNCHER_ENVELOPE_YEN is False (too small on
the home screen; see the docs). The splash icon and the store images always keep them.

Needs shapely:  python3 -m pip install shapely
Usage: python3 tools/make_icon.py [--preview out.png]   (the preview is for looking only)
"""
import math
import sys
from pathlib import Path

from shapely.geometry import LineString, Point, Polygon, box
from shapely.ops import unary_union

ROOT = Path(__file__).resolve().parent.parent
DRAWABLE = ROOT / "app/src/main/res/drawable"

GOLD = "#CDB37E"
GROUND = "#0F1013"
GOLD_ON_WHITE = "#846A33"  # the gold darkened (same hue, lightness 36%) to read on white: 5.1:1
WHITE_GROUND = "#FFFFFF"
DEBUG_DRAWABLE = ROOT / "app/src/debug/res/drawable"
CENTER = (54.0, 54.0)
SAFE_RADIUS = 33.0  # the safe zone: a circle of 66dp

# Whether the launcher icon (not the store image, not the splash) keeps the yen in the envelopes.
LAUNCHER_ENVELOPE_YEN = True

COIN_CENTER = (54.0, 32.5)
COIN_RADIUS = 7.9
COIN_YEN_HEIGHT = 9.6
COIN_YEN_STROKE = 1.3

LINE_STROKE = 2.5
LINE_FROM = (54.0, 41.0)
LINE_TIP_Y = 47.5  # the visible end of each line, 2.2 above the envelope's top (49.7): line and flap stay apart
LINE_TO_Y = LINE_TIP_Y - LINE_STROKE / 2  # the centre line stops short by the round cap
ENVELOPE_W, ENVELOPE_H, ENVELOPE_R = 12.9, 25.8, 2.2
ENVELOPE_TOPS = [(31.8, 49.7), (47.5, 49.7), (63.3, 49.7)]
FLAP_STROKE = 1.6
FLAP_TIP_Y = 56.2
FLAP_INSET = 1.7  # where the flap's arms meet the top edge, from the corner
ENVELOPE_YEN_Y = 66.0
ENVELOPE_YEN_HEIGHT = 8.6
ENVELOPE_YEN_STROKE = 1.1


def yen(cx: float, cy: float, height: float, stroke: float):
    """A yen sign: a V, a stem, and two bars, as strokes."""
    width = height * 0.78
    top, bottom = cy - height / 2, cy + height / 2
    mid = top + height * 0.46
    parts = [
        LineString([(cx - width / 2, top), (cx, mid), (cx + width / 2, top)]).buffer(stroke / 2, join_style=1, cap_style=2, quad_segs=16),
        LineString([(cx, mid), (cx, bottom)]).buffer(stroke / 2, cap_style=2),
    ]
    for y in (top + height * 0.57, top + height * 0.81):
        parts.append(LineString([(cx - width * 0.40, y), (cx + width * 0.40, y)]).buffer(stroke / 2, cap_style=2))
    return unary_union(parts)


def bezier(p0, p1, p2, p3, n=48):
    pts = []
    for i in range(n + 1):
        t = i / n
        u = 1 - t
        pts.append((
            u ** 3 * p0[0] + 3 * u * u * t * p1[0] + 3 * u * t * t * p2[0] + t ** 3 * p3[0],
            u ** 3 * p0[1] + 3 * u * u * t * p1[1] + 3 * u * t * t * p2[1] + t ** 3 * p3[1],
        ))
    return pts


def rounded_box(x, y, w, h, r):
    return box(x + r, y + r, x + w - r, y + h - r).buffer(r, quad_segs=16)


def drawing(envelope_yen: bool):
    coin = Point(*COIN_CENTER).buffer(COIN_RADIUS, quad_segs=32).difference(
        yen(COIN_CENTER[0], COIN_CENTER[1], COIN_YEN_HEIGHT, COIN_YEN_STROKE))
    gold = [coin]
    for x, y in ENVELOPE_TOPS:
        cx = x + ENVELOPE_W / 2
        # The line from the coin to this envelope's top: straight in the middle, a gentle S at the sides.
        end = (cx, LINE_TO_Y)
        if abs(cx - LINE_FROM[0]) < 0.5:
            pts = [LINE_FROM, end]
        else:
            pts = bezier(LINE_FROM, (LINE_FROM[0], 44.6), (cx, 42.6), end)
        gold.append(LineString(pts).buffer(LINE_STROKE / 2, cap_style=1, join_style=1, quad_segs=16))
        env = rounded_box(x, y, ENVELOPE_W, ENVELOPE_H, ENVELOPE_R)
        ex = FLAP_INSET
        # The flap's arms start a little above the top edge so that they cut through it cleanly.
        ax, ay = x + ex, y
        slope = (FLAP_TIP_Y - ay) / (cx - ax)
        back = 1.2
        flap = LineString([(ax - back, ay - back * slope), (cx, FLAP_TIP_Y), (x + ENVELOPE_W - ex + back, ay - back * slope)]).buffer(
            FLAP_STROKE / 2, join_style=1, cap_style=2, quad_segs=16)
        env = env.difference(flap)
        if envelope_yen:
            env = env.difference(yen(cx, ENVELOPE_YEN_Y, ENVELOPE_YEN_HEIGHT, ENVELOPE_YEN_STROKE))
        gold.append(env)
    return unary_union(gold)


def path_data(geom) -> str:
    polygons = list(geom.geoms) if geom.geom_type == "MultiPolygon" else [geom]
    out = []
    for polygon in polygons:
        for ring in [polygon.exterior, *polygon.interiors]:
            coords = list(ring.coords)[:-1]
            out.append("M" + " L".join(f"{x:.2f},{y:.2f}" for x, y in coords) + "Z")
    return "".join(out)


def vector(geom, size_dp: int, color: str, comment: str) -> str:
    data = path_data(geom)
    # One path per ring group would be easier to read, but one even-odd path is what makes the holes.
    return (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        f"<!-- {comment} Made by tools/make_icon.py; do not edit by hand. -->\n"
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
        f'    android:width="{size_dp}dp"\n'
        f'    android:height="{size_dp}dp"\n'
        '    android:viewportWidth="108"\n'
        '    android:viewportHeight="108">\n'
        "    <path\n"
        f'        android:fillColor="{color}"\n'
        '        android:fillType="evenOdd"\n'
        f'        android:pathData="{data}" />\n'
        "</vector>\n"
    )


def farthest(geom) -> float:
    polygons = list(geom.geoms) if geom.geom_type == "MultiPolygon" else [geom]
    return max(math.dist(CENTER, p) for poly in polygons for p in poly.exterior.coords)


def preview(geoms, path):
    from PIL import Image, ImageDraw

    scale = 6
    tile = 108 * scale
    img = Image.new("RGB", (tile * len(geoms), tile), GROUND)
    for i, g in enumerate(geoms):
        draw = ImageDraw.Draw(img)
        ox = i * tile
        draw.ellipse([ox + (54 - 33) * scale, (54 - 33) * scale, ox + (54 + 33) * scale, (54 + 33) * scale], outline="#33363d")
        for poly in (list(g.geoms) if g.geom_type == "MultiPolygon" else [g]):
            draw.polygon([(ox + x * scale, y * scale) for x, y in poly.exterior.coords], fill=GOLD)
            for hole in poly.interiors:
                draw.polygon([(ox + x * scale, y * scale) for x, y in hole.coords], fill=GROUND)
    img.save(path)


def main():
    full = drawing(envelope_yen=True)
    launcher = drawing(envelope_yen=LAUNCHER_ENVELOPE_YEN)
    mono = drawing(envelope_yen=False)
    for name, g in [("full", full), ("launcher", launcher), ("mono", mono)]:
        print(f"{name}: farthest point {farthest(g):.2f} from the centre (safe: {SAFE_RADIUS})")
        assert farthest(g) <= SAFE_RADIUS, name
    (DRAWABLE / "ic_launcher_foreground.xml").write_text(
        vector(launcher, 108, GOLD, "Adaptive icon foreground: bags (coin, three lines, three envelopes)."), encoding="utf-8")
    DEBUG_DRAWABLE.mkdir(parents=True, exist_ok=True)
    (DEBUG_DRAWABLE / "ic_launcher_foreground_white.xml").write_text(
        vector(launcher, 108, GOLD_ON_WHITE, "Debug builds only: the same drawing in a darker gold, for the icon on a white ground."), encoding="utf-8")
    (DRAWABLE / "ic_launcher_monochrome.xml").write_text(
        vector(mono, 108, "#000000", "Themed icon: one colour, no yen in the envelopes."), encoding="utf-8")
    (DRAWABLE / "ic_splash_icon.xml").write_text(
        vector(full, 288, GOLD, "Splash screen icon: the full drawing, in the 192dp circle of a 288dp canvas."), encoding="utf-8")
    if "--preview" in sys.argv:
        preview([full, launcher, mono], sys.argv[sys.argv.index("--preview") + 1])


if __name__ == "__main__":
    main()
