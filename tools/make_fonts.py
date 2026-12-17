#!/usr/bin/env python3
"""Makes the font files in app/src/main/res/font (SIL Open Font License, see docs/デザイン.md).

  - Noto Serif JP Medium, cut down to the characters of the screen headings (the strings named in
    tools/serif_heading_strings.txt) and of the store screenshots' captions (tools/store_captions.txt)
    plus digits and a few marks. Other characters are drawn in the
    device's own font; FontSubsetTest fails when a heading has a character the file lacks.
  - Inter Regular / Medium / SemiBold, cut down to Latin, keeping the tabular figures (tnum).

Needs fontTools:  python3 -m pip install fonttools brotli
Usage: python3 tools/make_fonts.py <NotoSerifJP-Medium.ttf> <Inter-Regular.ttf> <Inter-Medium.ttf> <Inter-SemiBold.ttf>
       python3 tools/make_fonts.py <NotoSerifJP-Medium.ttf>      (the serif only, when a heading was added)
(The sources are the files Google Fonts serves, https://fonts.google.com/noto/specimen/Noto+Serif+JP and /specimen/Inter.
 Noto Serif JP comes as one variable file, ofl/notoserifjp/NotoSerifJP[wght].ttf in github.com/google/fonts; the Medium
 is made from it with  python3 -m fontTools.varLib.instancer NotoSerifJP[wght].ttf wght=500 -o NotoSerifJP-Medium.ttf )
"""
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

from fontTools import subset

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "app/src/main/res"


def heading_text() -> str:
    names = [n.strip() for n in (ROOT / "tools/serif_heading_strings.txt").read_text(encoding="utf-8").splitlines()
             if n.strip() and not n.startswith("#")]
    strings = {s.get("name"): "".join(s.itertext()) for s in ET.parse(RES / "values/strings.xml").getroot().iter("string")}
    missing = [n for n in names if n not in strings]
    if missing:
        sys.exit(f"strings not found: {missing}")
    text = "".join(re.sub(r"%\d\$[a-z]", "", strings[n]) for n in names)
    return text + caption_text() + "0123456789 ·/〜・年月日分"


def caption_text() -> str:
    """The characters of the store screenshots' captions (tools/store_captions.txt)."""
    lines = [l for l in (ROOT / "tools/store_captions.txt").read_text(encoding="utf-8").splitlines()
             if l.strip() and not l.startswith("#")]
    return "".join(l.split("\t", 1)[1].replace("|", "") for l in lines)


def cut(src: str, dst: Path, unicodes=None, text=None, features=("*",)):
    options = subset.Options()
    options.layout_features = list(features)
    options.name_IDs = [0, 1, 2, 3, 4, 5, 6, 13, 14]
    options.notdef_outline = True
    options.hinting = False
    font = subset.load_font(src, options)
    sub = subset.Subsetter(options)
    sub.populate(unicodes=unicodes or [], text=text or "")
    sub.subset(font)
    subset.save_font(font, str(dst), options)
    print(dst.relative_to(ROOT), dst.stat().st_size, "bytes")


def main():
    if len(sys.argv) not in (2, 5):
        sys.exit(__doc__)
    serif, *inter = sys.argv[1:]
    out = RES / "font"
    out.mkdir(exist_ok=True)
    cut(serif, out / "noto_serif_jp_medium_subset.ttf", text=heading_text())
    if not inter:
        return
    latin = list(range(0x20, 0x7F)) + list(range(0xA0, 0x100)) + [0x2013, 0x2014, 0x2018, 0x2019, 0x201C, 0x201D, 0x2022, 0x2026, 0x2212]
    for src, name in zip(inter, ["regular", "medium", "semibold"]):
        cut(src, out / f"inter_{name}.ttf", unicodes=latin, features=("tnum", "kern", "case", "ccmp", "locl", "mark", "mkmk"))


main()
