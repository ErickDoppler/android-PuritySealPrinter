"""Traces art/caliban-angelus-atlas.webp into app/src/main/assets/fonts/caliban_angelus.ttf.

Needs opencv, numpy and fontTools:  python tools/build_font.py   (from the project root)
"""
import os
import sys

import cv2
import numpy as np
from fontTools.fontBuilder import FontBuilder
from fontTools.pens.ttGlyphPen import TTGlyphPen

ATLAS = "art/caliban-angelus-atlas.webp"
OUT = "app/src/main/assets/fonts/caliban_angelus.ttf"
CAP_PX, CAP_UNITS = 91, 700
SCALE = CAP_UNITS / CAP_PX
UP = 8          # tracing resolution
BEARING = 4.5   # atlas pixels on each side

# characters, top, bottom (by the centre of a piece), baseline, all in atlas pixels
ROWS = [
    ("ABCDEFGHIJKLMNO", 505, 645, 614),
    ("PQRSTUVWXYZ", 655, 795, 763),
    ("abcdefghijklmn", 868, 1028, 970),
    ("opqrstuvwxyz", 1028, 1180, 1119),
    ("0123456789\ue010", 1245, 1365, 1353),
    ("()[]{|}/\\%-+=<>~", 1455, 1590, 1575),
    ("@#$\u20ac\u00a5&!?\u00a2\u00a9\u201c\u201d\u2018\u2019,.", 1605, 1735, 1716),
]

image = cv2.imread(ATLAS)
grey = image.min(axis=2)
count, labels, stats, _ = cv2.connectedComponentsWithStats((grey > 128).astype(np.uint8), 8)


def pieces(top, bottom):
    found = []
    for i in range(1, count):
        x, y, w, h, area = stats[i]
        if area >= 12 and top <= y + h / 2 < bottom:
            found.append((x, y, x + w, y + h, [i]))
    return sorted(found)


def join(a, b):
    return (min(a[0], b[0]), min(a[1], b[1]), max(a[2], b[2]), max(a[3], b[3]), a[4] + b[4])


def split_row(chars, top, bottom):
    if "i" in chars:
        # j's tail runs under i, so these two are put together piece by piece.
        found = pieces(top, bottom)
        dots = [p for p in found if p[3] - p[1] < 25]
        stems = [p for p in found if p[3] - p[1] >= 25]
        for dot in dots:
            middle = (dot[0] + dot[2]) / 2
            stem = min(stems, key=lambda s: abs(middle - (s[2] - 13 if s[3] - s[1] > 100 else (s[0] + s[2]) / 2)))
            stems[stems.index(stem)] = join(stem, dot)
        return sorted(stems, key=lambda s: s[2])
    groups = []
    for p in pieces(top, bottom):
        if groups and p[0] < groups[-1][2] - 3:
            groups[-1] = join(groups[-1], p)
        else:
            groups.append(p)
    if "\u201c" in chars:
        at = chars.index("\u201c")
        groups[at:at + 4] = [join(groups[at], groups[at + 1]), join(groups[at + 2], groups[at + 3])]
    return groups


def trace(group, baseline):
    """Contours in font units, x from the glyph's own left edge."""
    return outline(grey, labels, group, baseline)


def outline(grey, labels, group, baseline):
    x0, y0, x1, y1, ids = group
    m = 4
    box = (slice(y0 - m, y1 + m), slice(x0 - m, x1 + m))
    own = cv2.dilate(np.isin(labels[box], ids).astype(np.uint8), np.ones((3, 3), np.uint8))
    crop = np.where(own > 0, grey[box], 0).astype(np.uint8)
    big = cv2.resize(crop, None, fx=UP, fy=UP, interpolation=cv2.INTER_CUBIC)
    big = cv2.GaussianBlur(big, (0, 0), UP * 0.45)
    found, tree = cv2.findContours((big > 127).astype(np.uint8), cv2.RETR_CCOMP, cv2.CHAIN_APPROX_NONE)
    contours = []
    for c, node in zip(found, tree[0]):
        if cv2.contourArea(c) < 10 * UP:
            continue
        c = cv2.approxPolyDP(c, 1.6, True)[:, 0, :].astype(float)
        if len(c) < 3:
            continue
        x = ((c[:, 0] + 0.5) / UP - m) * SCALE
        y = (baseline - (y0 - m + (c[:, 1] + 0.5) / UP)) * SCALE
        points = [(int(round(a)), int(round(b))) for a, b in zip(x, y)]
        area = sum(p[0] * q[1] - q[0] * p[1] for p, q in zip(points, points[1:] + points[:1]))
        hole = node[3] >= 0
        if (area > 0) != hole:   # outlines clockwise, holes the other way
            points.reverse()
        contours.append(points)
    return contours, (x1 - x0) * SCALE


def shifted(contours, dx=0, dy=0, sx=1.0):
    return [[(int(round(x * sx + dx)), y + dy) for x, y in c] for c in contours]


glyphs = {}
for chars, top, bottom, baseline in ROWS:
    groups = split_row(chars, top, bottom)
    if len(groups) != len(chars):
        sys.exit(f"{chars}: found {len(groups)} shapes for {len(chars)} characters")
    for ch, group in zip(chars, groups):
        glyphs[ch] = trace(group, baseline)

# The atlas's eleventh numeral is a joined "10"; no single character means that.
del glyphs["\ue010"]

# Emblems live in the private use area, each 700 units tall and standing on the baseline.
# The order is the atlas's own, left to right; see generator/Emblem.kt for what each one is.
def emblem(contours, width, height):
    k = CAP_UNITS / height
    return [[(int(round(x * k)), int(round(y * k))) for x, y in c] for c in contours], width * k


extras = []
for p in pieces(1785, 1975):
    if extras and p[0] < extras[-1][2] - 1:
        extras[-1] = join(extras[-1], p)
    else:
        extras.append(p)
if len(extras) != 10:
    sys.exit(f"found {len(extras)} emblems, expected 10")
for i, group in enumerate(extras):
    contours, width = trace(group, group[3])
    glyphs[chr(0xE000 + i)] = emblem(contours, width, (group[3] - group[1]) * SCALE)


def drawn(paint):
    """An emblem the atlas lacks, painted on a 400 px square and traced like the rest."""
    art = np.zeros((400, 400), np.uint8)
    paint(art)
    n, lab, st, _ = cv2.connectedComponentsWithStats((art > 128).astype(np.uint8), 8)
    ids = list(range(1, n))
    x0, y0 = st[1:, 0].min(), st[1:, 1].min()
    x1, y1 = (st[1:, 0] + st[1:, 2]).max(), (st[1:, 1] + st[1:, 3]).max()
    contours, width = outline(art, lab, (x0, y0, x1, y1, ids), y1)
    return emblem(contours, width, (y1 - y0) * SCALE)


def helix(art):
    """Two strands crossing three times, the front one cut clear of the back one."""
    t = np.linspace(0, 1, 400)
    y = 20 + 360 * t
    a = 200 + 62 * np.sin(t * 3 * np.pi)
    b = 200 - 62 * np.sin(t * 3 * np.pi)
    strand = lambda x, lo, hi: np.stack([x, y], 1)[int(lo * 400):int(hi * 400)].astype(np.int32)
    cv2.polylines(art, [strand(b, 0, 1)], False, 255, 26, cv2.LINE_AA)
    cv2.polylines(art, [strand(a, 0.26, 0.41)], False, 0, 46, cv2.LINE_AA)
    cv2.polylines(art, [strand(a, 0, 1)], False, 255, 26, cv2.LINE_AA)
    cv2.polylines(art, [strand(b, 0.6, 0.735)], False, 0, 46, cv2.LINE_AA)
    cv2.polylines(art, [strand(b, 0.55, 0.785)], False, 255, 26, cv2.LINE_AA)


def laurel(art):
    for side in (-1, 1):
        for i in range(8):
            angle = np.radians(74 - i * 19)
            for lean, radius in ((38, 158), (-30, 116)):
                x = 200 + side * radius * np.cos(angle)
                y = 205 + radius * np.sin(angle)
                turn = -np.degrees(angle) * side + side * lean + 90
                cv2.ellipse(art, (int(x), int(y)), (27, 10), turn, 0, 360, 255, -1, cv2.LINE_AA)
        cv2.ellipse(art, (200, 205), (137, 137), 0, *((90, 232) if side < 0 else (-52, 90)), 255, 7, cv2.LINE_AA)
    cv2.circle(art, (200, 345), 19, 255, -1, cv2.LINE_AA)


def cog(art):
    cv2.circle(art, (200, 200), 140, 255, -1, cv2.LINE_AA)
    for i in range(10):
        a = i * 2 * np.pi / 10
        out, across = np.array([np.cos(a), np.sin(a)]), np.array([-np.sin(a), np.cos(a)])
        tooth = [200 + out * 130 + across * 30, 200 + out * 186 + across * 20,
                 200 + out * 186 - across * 20, 200 + out * 130 - across * 30]
        cv2.fillPoly(art, [np.array(tooth).astype(np.int32)], 255, cv2.LINE_AA)
    cv2.circle(art, (200, 200), 92, 0, -1, cv2.LINE_AA)
    for i in range(5):
        a = i * 2 * np.pi / 5 - np.pi / 2
        cv2.line(art, (200, 200), (int(200 + 100 * np.cos(a)), int(200 + 100 * np.sin(a))), 255, 20, cv2.LINE_AA)
    cv2.circle(art, (200, 200), 38, 255, -1, cv2.LINE_AA)


for i, paint in enumerate((helix, laurel, cog)):
    glyphs[chr(0xE00A + i)] = drawn(paint)

# Characters the atlas does not have, assembled from ones it does.
dot, dot_w = glyphs["."]
comma, comma_w = glyphs[","]
dash, dash_w = glyphs["-"]
raise_by = 330
glyphs[":"] = (dot + shifted(dot, dy=raise_by), dot_w)
glyphs[";"] = (comma + shifted(dot, dy=raise_by), comma_w)
glyphs["\u00b7"] = (shifted(dot, dy=270), dot_w)
glyphs["\u2022"] = glyphs["\u00b7"]
glyphs["\u2026"] = (dot + shifted(dot, dx=dot_w + 70) + shifted(dot, dx=2 * (dot_w + 70)), 3 * dot_w + 140)
glyphs["\u2013"] = (shifted(dash, sx=1.2), dash_w * 1.2)
glyphs["\u2014"] = (shifted(dash, sx=1.7), dash_w * 1.7)
glyphs["'"] = glyphs["\u2019"]
glyphs['"'] = glyphs["\u201d"]

order, cmap, shapes, metrics = [".notdef", "space"], {0x20: "space", 0xA0: "space"}, {}, {}
empty = TTGlyphPen(None).glyph()
shapes[".notdef"] = shapes["space"] = empty
metrics[".notdef"] = (400, 0)
metrics["space"] = (int(30 * SCALE), 0)
bearing = BEARING * SCALE
for ch, (contours, width) in glyphs.items():
    name = f"uni{ord(ch):04X}"
    pen = TTGlyphPen(None)
    for points in shifted(contours, dx=bearing):
        pen.moveTo(points[0])
        for p in points[1:]:
            pen.lineTo(p)
        pen.closePath()
    glyph = pen.glyph()
    order.append(name)
    cmap[ord(ch)] = name
    shapes[name] = glyph
    metrics[name] = (int(round(width + 2 * bearing)), min(x for c in shifted(contours, dx=bearing) for x, _ in c))

fb = FontBuilder(1000, isTTF=True)
fb.setupGlyphOrder(order)
fb.setupCharacterMap(cmap)
fb.setupGlyf(shapes)
fb.setupHorizontalMetrics(metrics)
fb.setupHorizontalHeader(ascent=850, descent=-440)
fb.setupNameTable({"familyName": "Caliban Angelus", "styleName": "Regular"})
fb.setupOS2(sTypoAscender=850, sTypoDescender=-440, usWinAscent=850, usWinDescent=440, sCapHeight=CAP_UNITS)
fb.setupPost()
os.makedirs(os.path.dirname(OUT), exist_ok=True)
fb.save(OUT)
print(f"{OUT}: {len(glyphs)} characters, {os.path.getsize(OUT)} bytes")
