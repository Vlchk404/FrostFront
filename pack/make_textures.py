"""Generate the FrostFront resource-pack textures.

Reproducible source for every PNG under pack/resourcepack/assets/frostfront/textures.
Run:  python pack/make_textures.py
Outputs are written both to pack/src/ (source copies, git-ignored) and to the pack tree.

Design notes
------------
* Item sprites are 32x32 pixel art with palette ramps, directional lighting and
  material-specific detail (fur strokes, quilting, linen weave, brass bevels).
* Armour pieces and worn armour layers start from the Frostiful-derived shapes
  (see CREDITS.txt) and are re-graded per tier: warm leather + cream fur,
  quilted fabric, or ember charcoal with copper trim and glowing seams.
* Three-dimensional items (warm stone, hand warmer, hearth charm, thaw scroll,
  live coal, thermometer) use dedicated 32x32 face atlases; their geometry lives
  in pack/resourcepack/assets/frostfront/models/item/<id>.json (Blockbench
  "Java Block/Item" format, opens directly in Blockbench).
"""
import math
import os
import shutil

from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
PACK = os.path.join(HERE, "resourcepack", "assets", "frostfront", "textures")
SRC = os.path.join(HERE, "src")
ITEM_OUT = os.path.join(PACK, "item")
EQ_OUT = os.path.join(PACK, "entity", "equipment")
SRC_ITEM = os.path.join(SRC, "items")

S = 32  # working sprite size


# ---------------------------------------------------------------- helpers

def clamp(v, lo=0, hi=255):
    return max(lo, min(hi, int(round(v))))


def rgba(c, a=255):
    return (clamp(c[0]), clamp(c[1]), clamp(c[2]), clamp(a))


def mix(a, b, t):
    t = max(0.0, min(1.0, t))
    return (clamp(a[0] + (b[0] - a[0]) * t),
            clamp(a[1] + (b[1] - a[1]) * t),
            clamp(a[2] + (b[2] - a[2]) * t), 255)


def mul(c, f):
    return rgba((c[0] * f, c[1] * f, c[2] * f), c[3] if len(c) > 3 else 255)


def ramp(stops, t):
    """Interpolate a list of RGB stops at t in 0..1."""
    t = max(0.0, min(1.0, t))
    if len(stops) == 1:
        return rgba(stops[0])
    f = t * (len(stops) - 1)
    i = min(len(stops) - 2, int(f))
    return mix(stops[i], stops[i + 1], f - i)


def h2(x, y, seed=0):
    """Deterministic hash -> 0..1."""
    n = (int(x) * 374761393 + int(y) * 668265263 + int(seed) * 1442695041) & 0xffffffff
    n = ((n ^ (n >> 13)) * 1274126177) & 0xffffffff
    return ((n ^ (n >> 16)) & 0xffff) / 65535.0


def vnoise(x, y, scale=4.0, seed=0):
    """Smooth value noise in 0..1."""
    fx, fy = x / scale, y / scale
    x0, y0 = int(math.floor(fx)), int(math.floor(fy))
    tx, ty = fx - x0, fy - y0
    tx = tx * tx * (3 - 2 * tx)
    ty = ty * ty * (3 - 2 * ty)
    a = h2(x0, y0, seed)
    b = h2(x0 + 1, y0, seed)
    c = h2(x0, y0 + 1, seed)
    d = h2(x0 + 1, y0 + 1, seed)
    return (a + (b - a) * tx) + ((c + (d - c) * tx) - (a + (b - a) * tx)) * ty


def canvas(w=S, h=S):
    return Image.new("RGBA", (w, h), (0, 0, 0, 0))


def outline(im, color, threshold=100, diagonal=False):
    """Add a 1px outline around opaque pixels."""
    w, h = im.size
    src = im.load()
    out = im.copy()
    p = out.load()
    dirs = [(-1, 0), (1, 0), (0, -1), (0, 1)]
    if diagonal:
        dirs += [(-1, -1), (1, -1), (-1, 1), (1, 1)]
    for y in range(h):
        for x in range(w):
            if src[x, y][3] >= threshold:
                continue
            for dx, dy in dirs:
                nx, ny = x + dx, y + dy
                if 0 <= nx < w and 0 <= ny < h and src[nx, ny][3] >= threshold:
                    p[x, y] = rgba(color)
                    break
    return out


def light(x, y, cx=8.0, cy=7.0, span=30.0):
    """Directional light 0..1: bright top-left, dark bottom-right."""
    d = ((x - cx) * 0.55 + (y - cy) * 0.75) / span
    return max(0.0, min(1.0, 0.5 - d))


def mask_of(draw_fn, w=S, h=S):
    m = Image.new("L", (w, h), 0)
    draw_fn(ImageDraw.Draw(m))
    return m


def paint(mask, color_fn, im=None):
    """Paint pixels where mask > 127 using color_fn(x, y) -> RGBA or None."""
    if im is None:
        im = canvas(mask.width, mask.height)
    mp = mask.load()
    ip = im.load()
    for y in range(mask.height):
        for x in range(mask.width):
            if mp[x, y] > 127:
                c = color_fn(x, y)
                if c is not None:
                    ip[x, y] = c
    return im


def save(im, rel, src_name=None):
    """Save PNG into the pack tree and the git-ignored source folder."""
    out = os.path.join(PACK, rel)
    os.makedirs(os.path.dirname(out), exist_ok=True)
    im.save(out)
    if src_name:
        os.makedirs(SRC_ITEM, exist_ok=True)
        im.save(os.path.join(SRC_ITEM, src_name))


# ---------------------------------------------------------------- custom item sprites (2D)

def tex_fur_hide():
    """A stretched winter pelt: four leg flaps, cream fur, shaded tan edges."""
    im = canvas()

    def inside(x, y):
        # body
        dx = (x - 15.5) / 8.8
        dy = (y - 16.0) / 9.6
        if abs(dx) ** 2.2 + abs(dy) ** 2.2 <= 1.0:
            return True
        # four spread legs
        legs = [(5, 2, 11, 10), (21, 2, 27, 10), (4, 22, 11, 30), (21, 22, 28, 30)]
        for x0, y0, x1, y1 in legs:
            cx, cy = (x0 + x1) / 2, (y0 + y1) / 2
            rx, ry = (x1 - x0) / 2, (y1 - y0) / 2
            if abs((x - cx) / rx) ** 2.4 + abs((y - cy) / ry) ** 2.4 <= 1.0:
                return True
        # tail flap
        if 3 <= x <= 7 and 14 <= y <= 20:
            return True
        return False

    hi, mid, lo = (255, 251, 240), (236, 224, 200), (186, 164, 132)
    edge = (112, 92, 70)
    for y in range(S):
        for x in range(S):
            if not inside(x, y):
                continue
            # fur strands: drifting vertical strokes
            sx = x + math.sin(y * 0.5 + x * 0.2) * 1.3
            n = vnoise(sx * 1.9, y * 0.45, 2.4, 3)
            fine = h2(int(sx * 1.5), y // 2, 7)
            t = light(x, y, 8, 7, 30) * 0.7 + n * 0.42 + (fine - 0.5) * 0.10
            c = ramp([lo, mid, hi], t)
            # darker shaded rim
            dx, dy = (x - 15.5) / 8.8, (y - 16.0) / 9.6
            rim = abs(dx) ** 2.2 + abs(dy) ** 2.2
            if rim > 0.72 and rim <= 1.0:
                c = mix(c, edge, min(0.7, (rim - 0.72) / 0.28 * 0.7))
            # a few darker guard hairs and pale tufts
            if fine > 0.94:
                c = mix(c, (142, 120, 92), 0.55)
            elif fine < 0.05 and t > 0.55:
                c = mix(c, (255, 255, 250), 0.6)
            im.putpixel((x, y), c)
    return outline(im, (78, 62, 46), 90)


def tex_wool_padding():
    """A quilted wool pad: soft rounded slab, diamond stitching, fluffy edge."""
    im = canvas()

    def inside(x, y):
        # rounded rectangle with a fluffy noisy border
        cx, cy, rx, ry, p = 15.5, 16.5, 11.2, 9.6, 3.2
        d = abs((x - cx) / rx) ** p + abs((y - cy) / ry) ** p
        return d <= 1.0 + (vnoise(x, y, 3.0, 21) - 0.5) * 0.16

    hi, mid, lo = (255, 253, 245), (240, 232, 212), (196, 181, 154)
    for y in range(S):
        for x in range(S):
            if not inside(x, y):
                continue
            n = vnoise(x * 1.4, y * 1.4, 3.0, 4)
            t = light(x, y, 9, 9, 32) * 0.85 + n * 0.25
            c = ramp([lo, mid, hi], t)
            # diamond quilting seams
            a = (x + y) % 8
            b = (x - y) % 8
            if a == 0 or b == 0:
                c = mul(c, 0.80)
            elif a == 1 or b == 1:
                c = mix(c, (255, 252, 242), 0.25)
            # tiny stitch crosses at the diamonds
            if a == 0 and b == 0:
                c = mix(c, (126, 108, 82), 0.7)
            im.putpixel((x, y), c)
    return outline(im, (110, 94, 76), 90)


def tex_fabric():
    im = canvas()
    m = mask_of(lambda d: d.rounded_rectangle([4, 5, 27, 26], radius=3, fill=255))
    mp = m.load()
    hi, mid, lo = (244, 250, 253), (214, 227, 237), (158, 179, 196)
    for y in range(S):
        for x in range(S):
            if mp[x, y] <= 127:
                continue
            t = light(x, y, 8, 8, 36)
            # linen weave: alternating warp/weft threads
            weave = 0.06 if (x + y) % 2 == 0 else -0.04
            if y % 3 == 0:
                weave -= 0.04
            if x % 3 == 0:
                weave += 0.03
            c = ramp([lo, mid, hi], t + weave)
            # soft diagonal folds
            f1 = abs((x + y) - 21)
            f2 = abs((x + y) - 35)
            if f1 < 2.0 or f2 < 2.0:
                c = mul(c, 0.88)
            # stitched hem, inset 2px
            inset = x in (6, 7, 24, 25) or y in (7, 8, 23, 24)
            if inset and ((x + y) % 4 < 2) and 6 <= x <= 25 and 7 <= y <= 24:
                c = mix(c, (92, 122, 146), 0.65)
            im.putpixel((x, y), c)
    return outline(im, (66, 92, 112), 90)


def _stem(im, x0, y0, x1, y1, col, col_dark, width=1):
    steps = int(max(abs(x1 - x0), abs(y1 - y0)) * 2) + 1
    for i in range(steps + 1):
        t = i / steps
        x = int(round(x0 + (x1 - x0) * t))
        y = int(round(y0 + (y1 - y0) * t))
        for w in range(width):
            if 0 <= x + w < S and 0 <= y < S:
                im.putpixel((x + w, y), col_dark if w else col)


def tex_flax():
    im = canvas()
    base_y = 29
    tips = [(8, 6), (12, 3), (17, 2), (22, 4), (25, 8)]
    stem, stem_d = (132, 148, 70), (86, 100, 44)
    leaf, leaf_hi = (168, 182, 88), (204, 214, 124)
    for i, (tx, ty) in enumerate(tips):
        bx = 13 + i * 1.4
        _stem(im, bx, base_y, tx, ty, stem, stem_d, 2 if i == 2 else 1)
        # narrow leaves alternating along the stalk
        for k in range(1, 5):
            t = k / 5.0
            x = int(bx + (tx - bx) * t)
            y = int(base_y + (ty - base_y) * t)
            side = -1 if (k + i) % 2 else 1
            for l in range(1, 4):
                lx, ly = x + side * l, y - (l // 2)
                if 0 <= lx < S and 0 <= ly < S:
                    im.putpixel((lx, ly), leaf_hi if l == 1 else leaf)
        # pale blue flax flowers at the tip
        for dx, dy, c in [(-1, -1, (150, 190, 236)), (1, -1, (176, 208, 244)),
                          (0, -2, (204, 226, 250)), (-1, 1, (116, 158, 214)),
                          (1, 1, (132, 172, 224)), (0, 0, (244, 232, 170))]:
            fx, fy = tx + dx, ty + dy
            if 0 <= fx < S and 0 <= fy < S:
                im.putpixel((fx, fy), rgba(c))
        # seed boll
        bx2, by2 = tx - 1 if i % 2 else tx + 1, ty + 4
        for dx, dy, c in [(0, 0, (196, 176, 96)), (1, 0, (160, 142, 74))]:
            if 0 <= bx2 + dx < S and 0 <= by2 + dy < S:
                im.putpixel((bx2 + dx, by2 + dy), rgba(c))
    # twine tie
    for x in range(11, 22):
        for y in (20, 21):
            im.putpixel((x, y), rgba((176, 138, 78) if (x + y) % 2 else (128, 96, 52)))
    return outline(im, (58, 66, 34), 90)


def tex_cotton_grass():
    im = canvas()
    stalks = [((15, 29), (7, 11), (8, 6)), ((16, 29), (15, 8), (16, 5)),
              ((18, 29), (24, 12), (25, 7)), ((14, 29), (11, 16), (11, 12))]
    stem, stem_d = (124, 136, 82), (82, 94, 56)
    for i, (b, m, t) in enumerate(stalks):
        _stem(im, b[0], b[1], m[0], m[1], stem, stem_d, 2 if i == 1 else 1)
        _stem(im, m[0], m[1], t[0], t[1], stem, stem_d, 1)
        # blade leaves low on the stem
        for k in range(3):
            x = int(b[0] + (m[0] - b[0]) * (0.25 + k * 0.22))
            y = int(b[1] + (m[1] - b[1]) * (0.25 + k * 0.22))
            side = -1 if k % 2 else 1
            for l in range(1, 5):
                lx, ly = x + side * l, y - l // 2
                if 0 <= lx < S and 0 <= ly < S:
                    im.putpixel((lx, ly), rgba((156, 168, 100) if l < 3 else (196, 202, 140)))
    # fluffy cotton tufts
    tufts = [(8, 5, 4.2), (16, 4, 4.4), (25, 6, 4.0), (11, 11, 2.6)]
    for cx, cy, r in tufts:
        for y in range(max(0, int(cy - r - 2)), min(S, int(cy + r + 2))):
            for x in range(max(0, int(cx - r - 2)), min(S, int(cx + r + 2))):
                rr = r + (vnoise(x, y, 2.5, 31 + cx) - 0.5) * 1.8
                d = math.hypot(x - cx, (y - cy) * 1.05)
                if d <= rr:
                    t = max(0.0, min(1.0, 1.0 - d / rr * 0.75 + (vnoise(x, y, 2.2, 5 + cy) - 0.5) * 0.35))
                    t = t * 0.7 + light(x, y, cx - 1.5, cy - 1.5, 9) * 0.45
                    im.putpixel((x, y), ramp([(186, 190, 184), (226, 228, 222), (255, 255, 252)], t))
    return outline(im, (74, 80, 62), 90)


def tex_thyme():
    im = canvas()
    stem, stem_d = (112, 126, 74), (72, 84, 48)
    _stem(im, 6, 27, 25, 7, stem, stem_d, 2)
    _stem(im, 12, 20, 20, 17, stem, stem_d, 1)
    _stem(im, 16, 15, 10, 10, stem, stem_d, 1)
    _stem(im, 19, 12, 24, 13, stem, stem_d, 1)
    leaf_hi, leaf, leaf_d = (176, 206, 120), (112, 156, 82), (62, 98, 50)

    def leaf(cx, cy, horiz=True):
        pts = [(-2, 0), (-1, -1), (0, -1), (1, -1), (2, 0), (1, 1), (0, 1), (-1, 1)] if horiz else \
              [(0, -2), (-1, -1), (-1, 0), (-1, 1), (0, 2), (1, 1), (1, 0), (1, -1)]
        for i, (dx, dy) in enumerate(pts):
            x, y = cx + dx, cy + dy
            if 0 <= x < S and 0 <= y < S:
                im.putpixel((x, y), rgba(leaf_hi if dy <= 0 else leaf if dy == 0 else leaf_d))

    for k in range(7):
        t = 0.12 + k * 0.115
        x = int(round(6 + (25 - 6) * t))
        y = int(round(27 + (7 - 27) * t))
        side = -1 if k % 2 else 1
        if side < 0:
            leaf(x - 2, y, True)
        else:
            leaf(x + 1, y, True)
    leaf(9, 9, False)
    leaf(24, 12, True)
    leaf(19, 17, True)

    def flower(cx, cy):
        for dx, dy, c in [(-1, 0, (226, 170, 232)), (1, 0, (206, 148, 216)),
                          (0, -1, (236, 186, 240)), (0, 1, (188, 130, 200)),
                          (0, 0, (255, 242, 176))]:
            x, y = cx + dx, cy + dy
            if 0 <= x < S and 0 <= y < S:
                im.putpixel((x, y), rgba(c))

    flower(25, 6)
    flower(10, 9)
    flower(24, 13)
    return outline(im, (40, 58, 34), 90)


def tex_tea():
    im = canvas()
    # steam wisps first (behind/above the mug)
    for x0, y0, amp in [(12, 2, 1.4), (17, 1, 1.2), (21, 3, 1.5)]:
        for y in range(y0, y0 + 8):
            x = int(round(x0 + math.sin(y * 0.9) * amp))
            if 0 <= x < S and 0 <= y < S:
                im.putpixel((x, y), (246, 250, 255, 120 + (y % 3) * 30))
                if y % 4 < 2 and x + 1 < S:
                    im.putpixel((x + 1, y), (246, 250, 255, 70))
    # handle ring
    for y in range(S):
        for x in range(S):
            d = math.hypot(x - 24.5, y - 19.5)
            if 5.2 <= d <= 7.6 and y < 26:
                c = ramp([(112, 56, 36), (190, 108, 72), (226, 150, 108)], light(x, y, 24, 16, 12))
                im.putpixel((x, y), c)
    # cup body
    body = mask_of(lambda d: d.rounded_rectangle([6, 12, 23, 27], radius=4, fill=255))
    bp = body.load()
    for y in range(S):
        for x in range(S):
            if bp[x, y] <= 127:
                continue
            t = light(x, y, 9, 14, 22)
            c = ramp([(112, 56, 36), (176, 96, 62), (214, 134, 92), (236, 170, 128)], t)
            # glaze highlight streak on the left
            if 8 <= x <= 10 and 15 <= y <= 24:
                c = mix(c, (255, 214, 178), 0.35)
            im.putpixel((x, y), c)
    # rim
    rim = mask_of(lambda d: d.ellipse([6, 9, 23, 16], fill=255))
    rp = rim.load()
    for y in range(S):
        for x in range(S):
            if rp[x, y] > 127:
                t = light(x, y, 9, 11, 14)
                im.putpixel((x, y), ramp([(150, 104, 74), (212, 176, 136), (244, 226, 196)], t))
    # tea surface
    tea = mask_of(lambda d: d.ellipse([8, 10, 21, 14], fill=255))
    tp = tea.load()
    for y in range(S):
        for x in range(S):
            if tp[x, y] > 127:
                c = ramp([(58, 28, 14), (112, 58, 24), (168, 96, 40)], light(x, y, 11, 10, 14))
                if 10 <= x <= 15 and y == 11:
                    c = mix(c, (214, 156, 84), 0.5)
                im.putpixel((x, y), c)
    # little thyme sprig on the rim
    for dx, dy, c in [(0, 0, (120, 164, 86)), (1, 0, (156, 196, 112)), (2, -1, (92, 132, 68)), (1, 1, (92, 132, 68))]:
        x, y = 18 + dx, 9 + dy
        if 0 <= x < S and 0 <= y < S:
            im.putpixel((x, y), rgba(c))
    return outline(im, (56, 30, 20), 90)


def tex_barometer():
    im = canvas()
    cx, cy = 16, 18
    # top hanging loop
    for y in range(S):
        for x in range(S):
            d = math.hypot(x - cx, y - 5.5)
            if 2.2 <= d <= 4.0:
                im.putpixel((x, y), ramp([(104, 74, 28), (188, 146, 70), (236, 202, 122)], light(x, y, cx - 2, 3, 8)))
    # brass case
    for y in range(S):
        for x in range(S):
            d = math.hypot(x - cx, y - cy)
            if d <= 13.0:
                t = light(x, y, cx - 5, cy - 6, 22)
                c = ramp([(96, 68, 26), (176, 132, 58), (222, 184, 98), (246, 222, 150)], t)
                if 10.2 <= d <= 12.6:
                    # bevel ring: bright top-left, dark bottom-right
                    c = mul(c, 0.82 + 0.35 * (light(x, y, cx - 5, cy - 6, 20) - 0.3))
                im.putpixel((x, y), c)
    # dial face
    for y in range(S):
        for x in range(S):
            d = math.hypot(x - cx, y - cy)
            if d <= 10.0:
                t = light(x, y, cx - 4, cy - 5, 22)
                c = ramp([(176, 190, 198), (222, 230, 232), (248, 250, 246)], t)
                im.putpixel((x, y), c)
    # tick marks around the dial
    for k in range(12):
        a = k * math.pi / 6
        for r in (7.6, 8.5):
            x = int(round(cx + math.cos(a) * r))
            y = int(round(cy + math.sin(a) * r))
            if 0 <= x < S and 0 <= y < S:
                im.putpixel((x, y), (72, 78, 86, 255))
    # coloured zones: cold blue on the left, warm amber on the right
    for k in range(14):
        a = math.pi * 0.75 + k * 0.035
        x = int(round(cx + math.cos(a) * 6.4))
        y = int(round(cy + math.sin(a) * 6.4))
        im.putpixel((x, y), (86, 140, 208, 255))
    for k in range(10):
        a = math.pi * 1.55 + k * 0.035
        x = int(round(cx + math.cos(a) * 6.4))
        y = int(round(cy + math.sin(a) * 6.4))
        im.putpixel((x, y), (226, 140, 60, 255))
    # needle (points to a cold front: upper-left)
    ang = math.radians(215)
    for r in range(0, 8):
        x = int(round(cx + math.cos(ang) * r))
        y = int(round(cy + math.sin(ang) * r))
        if 0 <= x < S and 0 <= y < S:
            im.putpixel((x, y), (168, 44, 44, 255) if r < 6 else (96, 24, 24, 255))
    # centre cap
    for dy in range(-2, 3):
        for dx in range(-2, 3):
            if abs(dx) + abs(dy) <= 2:
                im.putpixel((cx + dx, cy + dy), rgba((214, 172, 84) if dx + dy < 1 else (140, 102, 40)))
    # glass glint
    for i in range(6):
        im.putpixel((cx - 7 + i // 2, cy - 7 + i // 3), (255, 255, 255, 150))
    return outline(im, (56, 38, 14), 90)


def tex_bag():
    im = canvas()
    body = mask_of(lambda d: d.ellipse([5, 10, 26, 29], fill=255))
    neck = mask_of(lambda d: d.polygon([(11, 6), (20, 6), (22, 14), (9, 14)], fill=255))
    mp = Image.new("L", (S, S), 0)
    mp.paste(body, (0, 0), body)
    mp.paste(neck, (0, 0), neck)
    mask = mp
    p = mask.load()
    for y in range(S):
        for x in range(S):
            if p[x, y] <= 127:
                continue
            t = light(x, y, 10, 12, 30)
            weave = 0.07 if (x + y) % 2 == 0 else -0.05
            if x % 3 == 0:
                weave += 0.04
            if y % 4 == 0:
                weave -= 0.04
            c = ramp([(108, 82, 48), (166, 132, 82), (208, 176, 120), (232, 208, 158)], t + weave)
            # patch with stitches
            if 17 <= x <= 23 and 18 <= y <= 24:
                c = mul(c, 0.86)
                if x in (17, 23) or y in (18, 24):
                    if (x + y) % 2 == 0:
                        c = (226, 214, 190, 255)
            im.putpixel((x, y), c)
    # rope tie at the neck
    for x in range(10, 22):
        for y in (11, 12, 13):
            im.putpixel((x, y), rgba((122, 88, 46) if (x + y) % 2 else (168, 126, 70)))
    # knot ends
    for dx, dy in [(0, 0), (1, 1), (2, 1), (-1, 2), (-2, 3)]:
        x, y = 11 + dx, 13 + dy
        if 0 <= x < S and 0 <= y < S:
            im.putpixel((x, y), (132, 96, 52, 255))
    return outline(im, (58, 42, 24), 90)


def tex_single_elytra():
    """Folded icy wings: two feather tiers, crystal spine, frost highlights."""
    im = canvas()
    wings = [
        [(14, 5), (10, 4), (6, 6), (4, 10), (3, 14), (4, 18), (6, 21),
         (7, 24), (9, 22), (10, 26), (12, 24), (13, 27), (15, 23), (15, 8)],
        [(17, 5), (21, 4), (25, 6), (27, 10), (28, 14), (27, 18), (25, 21),
         (24, 24), (22, 22), (21, 26), (19, 24), (18, 27), (16, 23), (16, 8)],
    ]
    for w_i, pts in enumerate(wings):
        m = mask_of(lambda d: d.polygon(pts, fill=255))
        mp = m.load()
        cx = 13.5 if w_i == 0 else 17.5
        for y in range(S):
            for x in range(S):
                if mp[x, y] <= 127:
                    continue
                t = light(x, y, cx, 6, 24)
                c = ramp([(34, 78, 132), (78, 136, 196), (146, 196, 236), (220, 242, 255)], t)
                # feather tiers: curved bands sweeping out from the spine
                sweep = (abs(x - 15.5) * 0.75 + y * 0.35)
                tier = int(sweep / 3.2)
                if tier % 2 == 0:
                    c = mix(c, (250, 254, 255), 0.20)
                else:
                    c = mix(c, (44, 92, 148), 0.22)
                edge_line = abs(sweep - round(sweep / 3.2) * 3.2)
                if edge_line < 0.45:
                    c = mix(c, (236, 248, 255), 0.65)
                # frost glint
                if h2(x, y, 11 + w_i) > 0.965:
                    c = (255, 255, 255, 255)
                im.putpixel((x, y), c)
    # crystal spine between the wings
    for y in range(5, 24):
        t = light(15, y, 14, 6, 22)
        im.putpixel((15, y), ramp([(104, 164, 220), (196, 230, 252), (255, 255, 255)], t))
        im.putpixel((16, y), ramp([(88, 144, 202), (176, 216, 246), (240, 252, 255)], t))
    return outline(im, (22, 54, 98), 90)


# ---------------------------------------------------------------- armour recolour

TIER_PALETTES = {
    "quilted": {
        "base": [(46, 32, 22), (78, 54, 36), (112, 80, 52), (150, 112, 74), (190, 152, 104)],
        "trim": [(74, 100, 124), (116, 152, 184), (168, 198, 224), (214, 234, 248), (244, 251, 255)],
    },
    "fur": {
        "base": [(40, 26, 16), (72, 46, 28), (104, 70, 42), (142, 100, 62), (182, 136, 86)],
        "trim": [(150, 134, 108), (190, 174, 146), (224, 212, 188), (246, 240, 226), (255, 253, 246)],
    },
    "flame": {
        "base": [(18, 14, 16), (34, 26, 30), (56, 42, 46), (86, 62, 54), (128, 88, 62)],
        "trim": [(92, 34, 16), (150, 60, 24), (206, 104, 40), (242, 158, 72), (255, 214, 138)],
    },
}


def _is_trim(c):
    r, g, b, a = c
    if a < 16:
        return False
    mx, mn = max(r, g, b), min(r, g, b)
    if mx - mn < 30 and mx > 110:      # grey / cream trim
        return True
    if r > 130 and g < 90 and b < 80:  # red trim (flame)
        return True
    return False


def _luma(c):
    return (0.299 * c[0] + 0.587 * c[1] + 0.114 * c[2]) / 255.0


def _grade(c, tier):
    pal = TIER_PALETTES[tier]
    stops = pal["trim"] if _is_trim(c) else pal["base"]
    return ramp(stops, _luma(c))


def _detail(c, x, y, tier, trim):
    if tier == "quilted":
        if not trim and ((x + y) % 8 == 4 or (x - y) % 8 == 4):
            c = mul(c, 0.80)
        if trim and ((x + y) % 6 == 0):
            c = mix(c, (120, 156, 188), 0.35)
    elif tier == "fur":
        if trim:
            n = vnoise(x * 1.6, y * 0.6, 2.2, 17)
            c = mul(c, 0.90 + n * 0.22)
            if h2(x, y // 2, 23) > 0.90:
                c = mix(c, (255, 253, 245), 0.5)
        else:
            if h2(x, y // 2, 29) > 0.92:
                c = mix(c, (70, 44, 26), 0.4)
    elif tier == "flame":
        if not trim:
            seam = (x * 3 + y * 5) % 19
            if seam == 0:
                c = mix(c, (255, 138, 42), 0.80)
            elif seam == 1:
                c = mix(c, (190, 70, 24), 0.45)
        else:
            if (x + y) % 7 == 0:
                c = mix(c, (255, 190, 96), 0.5)
    return c


def _trim_mask_from_fur(fur_img):
    """Boolean trim map from the original Frostiful fur texture (grey trim pixels)."""
    src = fur_img.convert("RGBA")
    w, h = src.size
    sp = src.load()
    mask = [[False] * w for _ in range(h)]
    for y in range(h):
        for x in range(w):
            mask[y][x] = _is_trim(sp[x, y])
    return mask


def _upscale_mask(mask, factor):
    h = len(mask)
    w = len(mask[0])
    return [[mask[y // factor][x // factor] for x in range(w * factor)] for y in range(h * factor)]


def recolor_item(orig16, tier, trim16):
    """Re-grade a 16x16 armour sprite to 32x32. trim16 is the original fur sprite."""
    big = orig16.convert("RGBA").resize((S, S), Image.NEAREST)
    src = big.load()
    trim_mask = _upscale_mask(_trim_mask_from_fur(trim16), 2)
    out = canvas()
    op = out.load()
    for y in range(S):
        for x in range(S):
            c = src[x, y]
            if c[3] < 16:
                continue
            trim = trim_mask[y][x]
            g = _grade(c, tier) if not trim else ramp(TIER_PALETTES[tier]["trim"], _luma(c))
            g = _detail(g, x, y, tier, trim)
            op[x, y] = g
    return out


def recolor_equipment(orig, tier, trim_orig):
    """Re-grade a 64x32 worn-armour layer (or the wings layer) in place."""
    src = orig.convert("RGBA")
    sp = src.load()
    trim_mask = _trim_mask_from_fur(trim_orig)
    out = canvas(src.width, src.height)
    op = out.load()
    for y in range(src.height):
        for x in range(src.width):
            c = sp[x, y]
            if c[3] < 16:
                continue
            trim = trim_mask[y][x] if y < len(trim_mask) and x < len(trim_mask[0]) else _is_trim(c)
            g = _grade(c, tier) if not trim else ramp(TIER_PALETTES[tier]["trim"], _luma(c))
            g = _detail(g, x, y, tier, trim)
            op[x, y] = (g[0], g[1], g[2], c[3])
    return out


def recolor_wings(orig):
    """Re-grade the single-use elytra wings: deeper ice blues, crisp white ridges."""
    src = orig.convert("RGBA")
    sp = src.load()
    out = canvas(src.width, src.height)
    op = out.load()
    stops = [(26, 60, 104), (58, 112, 170), (112, 168, 220), (180, 216, 244), (240, 250, 255)]
    for y in range(src.height):
        for x in range(src.width):
            c = sp[x, y]
            if c[3] < 16:
                continue
            t = _luma(c)
            n = vnoise(x * 1.3, y * 1.3, 4.0, 41)
            g = ramp(stops, t * 0.85 + n * 0.18)
            if t > 0.78 and n > 0.55:
                g = (250, 254, 255, 255)
            op[x, y] = (g[0], g[1], g[2], c[3])
    return out


# ---------------------------------------------------------------- 3D atlases

def tex_atlas_warm_stone():
    """Seamless warm pebble surface: grey-brown stone, glowing amber veins."""
    im = canvas()
    for y in range(S):
        for x in range(S):
            n = vnoise(x, y, 6.0, 51)
            n2 = vnoise(x * 2.1, y * 2.1, 3.0, 52)
            t = n * 0.65 + n2 * 0.35
            c = ramp([(74, 66, 60), (116, 104, 92), (158, 144, 128), (196, 184, 166)], t)
            # glowing vein network
            v = abs(math.sin((x * 0.38 + n * 3.2) + (y * 0.22 - n2 * 1.8)))
            if v < 0.10:
                c = mix(c, (255, 168, 64), 0.85)
            elif v < 0.17:
                c = mix(c, (196, 98, 36), 0.55)
            im.putpixel((x, y), c)
    return im


def tex_atlas_live_coal():
    """Charcoal surface with hot ember cracks."""
    im = canvas()
    for y in range(S):
        for x in range(S):
            n = vnoise(x, y, 5.0, 61)
            n2 = vnoise(x * 2.4, y * 2.4, 2.6, 62)
            c = ramp([(14, 13, 18), (32, 30, 38), (58, 54, 64), (92, 86, 96)], n * 0.7 + n2 * 0.3)
            v = abs(math.sin((x * 0.5 + n * 3.6) - (y * 0.31 + n2 * 2.4)))
            if v < 0.09:
                c = mix(c, (255, 214, 110), 0.9)
            elif v < 0.16:
                c = mix(c, (255, 122, 26), 0.8)
            elif v < 0.22:
                c = mix(c, (150, 52, 16), 0.5)
            im.putpixel((x, y), c)
    return im


def tex_atlas_hand_warmer():
    """Atlas 32x32: front 0..16 x 0..16 (vents), back 16..32 x 0..16,
    sides 0..16 x 16..32, top/bottom 16..32 x 16..32."""
    im = canvas()

    def brass(t, x, y, cx, cy, span):
        l = light(x, y, cx, cy, span)
        return ramp([(74, 48, 18), (138, 96, 38), (196, 146, 66), (238, 202, 120), (255, 236, 176)], l * 0.8 + t * 0.25)

    # front: brass plate with three rows of glowing vents
    for y in range(16):
        for x in range(16):
            t = vnoise(x, y, 4, 71)
            c = brass(t, x, y, 5, 5, 16)
            if 2 <= x <= 13 and 2 <= y <= 13:
                c = mul(c, 0.92)
                # vent slots
                if y in (4, 5, 8, 9, 12, 13) and 4 <= x <= 11 and (x - 4) % 3 != 2:
                    glow = 0.55 + 0.45 * vnoise(x, y, 1.6, 73)
                    c = ramp([(120, 40, 12), (236, 108, 28), (255, 196, 84), (255, 240, 190)], glow)
            # bevel frame
            if x in (0, 15) or y in (0, 15):
                c = mul(c, 0.72)
            if x == 1 or y == 1:
                c = mix(c, (255, 236, 176), 0.25)
            im.putpixel((x, y), c)
    # back: plain brass with rivets
    for y in range(16):
        for x in range(16):
            c = brass(vnoise(x, y, 4, 75), x + 16, y, 20, 5, 16)
            if (x, y) in [(2, 2), (13, 2), (2, 13), (13, 13)]:
                c = mix(c, (255, 240, 190), 0.6)
            if x in (0, 15) or y in (0, 15):
                c = mul(c, 0.72)
            im.putpixel((x + 16, y), c)
    # sides: brass with a horizontal seam
    for y in range(16):
        for x in range(16):
            c = brass(vnoise(x, y, 4, 77), x, y + 16, 5, 21, 16)
            if y == 7 or y == 8:
                c = mul(c, 0.78)
            im.putpixel((x, y + 16), c)
    # top/bottom: brass with a dark handle mount
    for y in range(16):
        for x in range(16):
            c = brass(vnoise(x, y, 4, 79), x + 16, y + 16, 20, 21, 16)
            if 5 <= x <= 10 and 5 <= y <= 10:
                c = mul(c, 0.6)
            im.putpixel((x + 16, y + 16), c)
    return im


def tex_atlas_hearth_charm():
    """Atlas: gem 0..16 x 0..16, bronze 16..32 x 0..16, glow/rune 0..16 x 16..32."""
    im = canvas()
    # amethyst: faceted violet crystal with bright inner light
    for y in range(16):
        for x in range(16):
            dx, dy = (x - 7.5) / 7.5, (y - 7.5) / 7.5
            r = math.hypot(dx, dy)
            n = vnoise(x, y, 3.2, 81)
            facet = 0.5 + 0.5 * math.sin((x * 0.8 - y * 0.6) * 1.3 + n * 2.5)
            t = (1.0 - min(1.0, r)) * 0.75 + facet * 0.35
            c = ramp([(46, 22, 86), (96, 48, 158), (158, 92, 220), (214, 160, 248), (248, 228, 255)], t)
            if abs((x - 7.5) + (y - 7.5) * 0.6) < 0.8 and r < 0.75:
                c = mix(c, (255, 246, 255), 0.6)
            im.putpixel((x, y), c)
    # bronze
    for y in range(16):
        for x in range(16):
            t = vnoise(x, y, 3.5, 83)
            c = ramp([(70, 42, 16), (132, 86, 32), (188, 134, 60), (232, 186, 104), (252, 224, 150)],
                     light(x, y, 21, 5, 16) * 0.8 + t * 0.25)
            im.putpixel((x + 16, y), c)
    # rune tile: dark violet with glowing sigil
    for y in range(16):
        for x in range(16):
            c = ramp([(22, 14, 38), (40, 26, 64), (62, 40, 92)], vnoise(x, y, 4, 85))
            cx, cy = 7.5, 7.5
            d = abs(x - cx) + abs(y - cy)
            if d in (4, 5) or (x == 7 or x == 8) and 4 <= y <= 11 or (y == 7 or y == 8) and 5 <= x <= 10:
                c = mix(c, (214, 160, 250), 0.85)
            im.putpixel((x, y + 16), c)
    return im


def tex_atlas_thaw_scroll():
    """Atlas: parchment 0..16 x 0..16, wood 16..32 x 0..16, ribbon 0..16 x 16..32."""
    im = canvas()
    # parchment with script-like rune strokes
    for y in range(16):
        for x in range(16):
            n = vnoise(x * 1.4, y * 0.8, 4, 91)
            c = ramp([(154, 124, 82), (206, 182, 132), (236, 218, 172), (250, 240, 206)], n * 0.55 + light(x, y, 4, 4, 18) * 0.55)
            if 3 <= x <= 12 and 3 <= y <= 12 and (x + y * 3) % 5 == 0 and h2(x, y, 93) > 0.35:
                c = mix(c, (88, 150, 208), 0.7)
            if x in (0, 15) or y in (0, 15):
                c = mul(c, 0.85)
            im.putpixel((x, y), c)
    # wood rod ends
    for y in range(16):
        for x in range(16):
            streak = vnoise(x * 0.7, y * 2.2, 3.0, 95)
            c = ramp([(58, 36, 18), (104, 68, 34), (150, 104, 56), (196, 148, 86)], streak * 0.6 + light(x + 16, y, 20, 4, 16) * 0.5)
            im.putpixel((x + 16, y), c)
    # ice-blue ribbon
    for y in range(16):
        for x in range(16):
            n = vnoise(x, y, 3.0, 97)
            c = ramp([(44, 96, 142), (86, 152, 206), (146, 202, 238), (214, 238, 252)], n * 0.4 + light(x, y + 16, 4, 20, 16) * 0.7)
            if y in (0, 15):
                c = mul(c, 0.8)
            im.putpixel((x, y + 16), c)
    return im


def tex_atlas_thermometer():
    """Atlas: wooden plate 0..16 x 0..16, brass 16..32 x 0..16,
    mercury 0..16 x 16..32, glass 16..32 x 16..32."""
    im = canvas()
    # wooden backplate with painted scale
    for y in range(16):
        for x in range(16):
            grain = vnoise(x * 0.6, y * 2.0, 3.0, 101)
            c = ramp([(62, 38, 20), (108, 72, 40), (152, 108, 64), (190, 146, 94)], grain * 0.65 + light(x, y, 4, 4, 18) * 0.45)
            # painted scale on the right side of the plate
            if 10 <= x <= 12 and 2 <= y <= 13:
                if y % 2 == 0 and x == 12:
                    c = mix(c, (34, 28, 24), 0.8)
                elif y in (2, 13):
                    c = mix(c, (34, 28, 24), 0.6)
            if x in (0, 15) or y in (0, 15):
                c = mul(c, 0.8)
            im.putpixel((x, y), c)
    # brass frame
    for y in range(16):
        for x in range(16):
            t = vnoise(x, y, 3.5, 103)
            c = ramp([(80, 52, 20), (148, 102, 42), (206, 156, 72), (244, 212, 130)], light(x + 16, y, 20, 4, 16) * 0.8 + t * 0.25)
            im.putpixel((x + 16, y), c)
    # mercury (red spirit)
    for y in range(16):
        for x in range(16):
            c = ramp([(112, 14, 18), (190, 34, 34), (238, 74, 62), (255, 164, 140)],
                     light(x, y + 16, 4, 20, 16) * 0.85 + vnoise(x, y, 4, 105) * 0.15)
            im.putpixel((x, y + 16), c)
    # glass
    for y in range(16):
        for x in range(16):
            c = ramp([(196, 224, 236), (226, 242, 250), (248, 253, 255)], light(x + 16, y + 16, 20, 20, 16))
            im.putpixel((x + 16, y + 16), c)
    return im


# ---------------------------------------------------------------- main

def main():
    os.makedirs(ITEM_OUT, exist_ok=True)
    os.makedirs(EQ_OUT, exist_ok=True)
    os.makedirs(SRC_ITEM, exist_ok=True)

    # --- 2D custom sprites
    sprites = {
        "fur_hide": tex_fur_hide,
        "wool_padding": tex_wool_padding,
        "fabric": tex_fabric,
        "flax": tex_flax,
        "cotton_grass": tex_cotton_grass,
        "thyme": tex_thyme,
        "tea": tex_tea,
        "barometer": tex_barometer,
        "bag": tex_bag,
        "single_elytra": tex_single_elytra,
    }
    for name, fn in sprites.items():
        save(fn(), os.path.join("item", name + ".png"), "item_" + name + ".png")

    # --- 3D item face atlases
    atlases = {
        "warm_stone": tex_atlas_warm_stone,
        "live_coal": tex_atlas_live_coal,
        "hand_warmer": tex_atlas_hand_warmer,
        "hearth_charm": tex_atlas_hearth_charm,
        "thaw_scroll": tex_atlas_thaw_scroll,
        "thermometer": tex_atlas_thermometer,
    }
    for name, fn in atlases.items():
        save(fn(), os.path.join("item", name + ".png"), "atlas_" + name + ".png")

    # --- armour item sprites: re-grade the Frostiful-derived 16x16 shapes.
    # The fur sprite is the shape/trim reference: trim pixels are the grey ones.
    orig_items = {}
    for tier in ("quilted", "fur", "flame"):
        for part in ("helmet", "chestplate", "leggings", "boots"):
            src_copy = os.path.join(SRC_ITEM, f"orig_item_{tier}_{part}.png")
            if os.path.exists(src_copy):
                orig = Image.open(src_copy).convert("RGBA")
            else:
                orig = Image.open(os.path.join(ITEM_OUT, f"{tier}_{part}.png")).convert("RGBA")
                orig.save(src_copy)
            orig_items[(tier, part)] = orig
    for tier in ("quilted", "fur", "flame"):
        for part in ("helmet", "chestplate", "leggings", "boots"):
            orig = orig_items[(tier, part)]
            trim_ref = orig_items[("fur", part)]
            save(recolor_item(orig, tier, trim_ref), os.path.join("item", f"{tier}_{part}.png"),
                 f"item_{tier}_{part}.png")

    # --- worn armour layers (64x32)
    eq_files = {
        "humanoid": ["quilted", "fur", "flame"],
        "humanoid_leggings": ["quilted", "fur", "flame"],
    }
    eq_orig = {}
    for layer, tiers in eq_files.items():
        for tier in tiers:
            rel = os.path.join("entity", "equipment", layer, tier + ".png")
            path = os.path.join(PACK, rel)
            src_copy = os.path.join(SRC, "eq", layer + "_" + tier + "_orig.png")
            if os.path.exists(src_copy):
                orig = Image.open(src_copy).convert("RGBA")
            else:
                orig = Image.open(path).convert("RGBA")
                os.makedirs(os.path.join(SRC, "eq"), exist_ok=True)
                orig.save(src_copy)
            eq_orig[(layer, tier)] = orig
    for layer, tiers in eq_files.items():
        trim_ref = eq_orig[(layer, "fur")]
        for tier in tiers:
            rel = os.path.join("entity", "equipment", layer, tier + ".png")
            save(recolor_equipment(eq_orig[(layer, tier)], tier, trim_ref), rel, None)

    wings_rel = os.path.join("entity", "equipment", "wings", "single_elytra.png")
    wings = Image.open(os.path.join(PACK, wings_rel)).convert("RGBA")
    orig_wings = os.path.join(SRC, "eq", "wings_single_elytra_orig.png")
    if os.path.exists(orig_wings):
        wings = Image.open(orig_wings).convert("RGBA")
    else:
        os.makedirs(os.path.join(SRC, "eq"), exist_ok=True)
        wings.save(orig_wings)
    save(recolor_wings(wings), wings_rel, None)

    print("textures written to", PACK)


if __name__ == "__main__":
    main()
