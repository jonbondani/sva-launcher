"""Christmas wallpaper: a flat royal-blue pattern of line-drawn festive doodles (trees, mittens,
jumpers, reindeer, holly, gifts...) with white snow dots and sparkles. Drawn at 2x and scaled down
so the lines stay smooth."""
import math
import numpy as np
from PIL import Image, ImageDraw

W, H = 1600, 900
S = 2  # supersample

FILL = (42, 88, 214, 255)
FILL2 = (36, 78, 200, 255)
LINE = (104, 152, 246, 255)
LIGHT = (146, 186, 255, 255)
WHITE = (240, 246, 255, 255)
LW = 5


def tile(size):
    t = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    return t, ImageDraw.Draw(t)


def P(size):
    return lambda x, y: (x * size, y * size)


def poly(d, pts, fill=FILL, outline=LINE, w=LW):
    d.polygon(pts, fill=fill)
    d.line(pts + [pts[0]], fill=outline, width=w, joint="curve")


def i_tree(n):
    t, d = tile(n); p = P(n)
    tiers = [(.50, .08, .30, .40), (.50, .26, .38, .62), (.50, .46, .46, .84)]
    for cx, top, half, base in reversed(tiers):
        pts = [p(cx, top)]
        k = 6
        for i in range(k + 1):
            x = cx + half - 2 * half * i / k
            y = base + (.035 if i % 2 else 0)
            pts.append(p(x, y))
        poly(d, pts)
        # garland wave
        wave = [p(cx - half * .7 + 1.4 * half * j / 12, base - .09 + .025 * math.sin(j * 1.3)) for j in range(13)]
        d.line(wave, fill=LIGHT, width=LW - 1, joint="curve")
    d.rectangle([*p(.45, .86), *p(.55, .97)], fill=FILL2, outline=LINE, width=LW)
    return t


def i_mitten(n):
    t, d = tile(n); p = P(n)
    d.rounded_rectangle([*p(.24, .14), *p(.74, .70)], radius=n * .22, fill=FILL, outline=LINE, width=LW)
    d.ellipse([*p(.62, .36), *p(.86, .56)], fill=FILL, outline=LINE, width=LW)
    d.rectangle([*p(.62, .42), *p(.72, .60)], fill=FILL)
    d.rounded_rectangle([*p(.20, .66), *p(.78, .86)], radius=n * .04, fill=FILL2, outline=LINE, width=LW)
    for i in range(9):
        x = .25 + i * .06
        d.line([p(x, .69), p(x, .83)], fill=LIGHT, width=LW - 1)
    flake(d, p(.47, .40), n * .13, LIGHT, LW - 1)
    for i in range(6):
        x = .30 + i * .07
        d.ellipse([*p(x - .01, .59), *p(x + .01, .61)], fill=LIGHT)
    return t


def i_sweater(n):
    t, d = tile(n); p = P(n)
    pts = [p(.36, .16), p(.64, .16), p(.90, .30), p(.96, .64), p(.82, .66), p(.76, .44),
           p(.76, .88), p(.24, .88), p(.24, .44), p(.18, .66), p(.04, .64), p(.10, .30)]
    poly(d, pts)
    d.arc([*p(.38, .08), *p(.62, .26)], 10, 170, fill=LIGHT, width=LW)
    for row, y in enumerate((.48, .74)):
        zz = [p(.26 + .48 * j / 10, y + (.04 if (j + row) % 2 else 0)) for j in range(11)]
        d.line(zz, fill=LIGHT, width=LW - 1)
    for j in range(5):
        x = .32 + j * .09
        d.ellipse([*p(x - .014, .60), *p(x + .014, .628)], fill=LIGHT)
    d.line([p(.24, .82), p(.76, .82)], fill=LINE, width=LW)
    return t


def i_reindeer(n):
    t, d = tile(n); p = P(n)
    for s in (-1, 1):
        cx = .5 + s * .10
        d.line([p(cx, .42), p(cx + s * .12, .14)], fill=LINE, width=LW + 1)
        d.line([p(cx + s * .05, .30), p(cx + s * .22, .26)], fill=LINE, width=LW)
        d.line([p(cx + s * .08, .22), p(cx + s * .04, .06)], fill=LINE, width=LW)
        d.line([p(cx + s * .10, .18), p(cx + s * .24, .10)], fill=LINE, width=LW)
        d.ellipse([*p(.5 + s * .22 - .09, .40), *p(.5 + s * .22 + .09, .50)], fill=FILL2, outline=LINE, width=LW)
    d.ellipse([*p(.33, .36), *p(.67, .88)], fill=FILL, outline=LINE, width=LW)
    d.ellipse([*p(.42, .54), *p(.46, .58)], fill=LIGHT)
    d.ellipse([*p(.54, .54), *p(.58, .58)], fill=LIGHT)
    d.ellipse([*p(.44, .76), *p(.56, .86)], fill=LIGHT)
    return t


def leaf_pts(p, x0, y0, x1, y1, spikes=4, depth=.05):
    ang = math.atan2(y1 - y0, x1 - x0)
    L = math.hypot(x1 - x0, y1 - y0)
    nx, ny = -math.sin(ang), math.cos(ang)
    up, down = [], []
    for i in range(spikes * 2 + 1):
        f = i / (spikes * 2)
        wid = math.sin(f * math.pi) * L * .28
        wid *= 1.0 if i % 2 == 0 else (1 - depth * 6)
        bx, by = x0 + (x1 - x0) * f, y0 + (y1 - y0) * f
        up.append(p(bx + nx * wid, by + ny * wid))
        down.append(p(bx - nx * wid, by - ny * wid))
    return up + down[::-1]


def i_holly(n):
    t, d = tile(n); p = P(n)
    for (x0, y0, x1, y1) in [(.48, .52, .08, .30), (.52, .52, .88, .22), (.50, .56, .62, .94)]:
        poly(d, leaf_pts(p, x0, y0, x1, y1))
        d.line([p(x0, y0), p(x0 + (x1 - x0) * .85, y0 + (y1 - y0) * .85)], fill=LIGHT, width=LW - 1)
    for (x, y) in [(.44, .48), (.56, .46), (.50, .58)]:
        d.ellipse([*p(x - .07, y - .07), *p(x + .07, y + .07)], fill=WHITE)
    return t


def i_gift(n):
    t, d = tile(n); p = P(n)
    d.rectangle([*p(.16, .40), *p(.84, .90)], fill=FILL, outline=LINE, width=LW)
    d.rectangle([*p(.12, .30), *p(.88, .42)], fill=FILL2, outline=LINE, width=LW)
    d.rectangle([*p(.45, .30), *p(.55, .90)], fill=LIGHT)
    d.ellipse([*p(.24, .10), *p(.50, .32)], outline=LINE, width=LW)
    d.ellipse([*p(.50, .10), *p(.76, .32)], outline=LINE, width=LW)
    return t


def flake(d, c, r, col, w):
    cx, cy = c
    for k in range(6):
        a = k * math.pi / 3
        ex, ey = cx + math.cos(a) * r, cy + math.sin(a) * r
        d.line([(cx, cy), (ex, ey)], fill=col, width=w)
        for f in (.45, .72):
            bx, by = cx + math.cos(a) * r * f, cy + math.sin(a) * r * f
            for s in (-1, 1):
                b = a + s * .7
                d.line([(bx, by), (bx + math.cos(b) * r * .28, by + math.sin(b) * r * .28)], fill=col, width=w)


def i_flake(n):
    t, d = tile(n)
    flake(d, (n / 2, n / 2), n * .42, LINE, LW)
    return t


def i_branch(n):
    t, d = tile(n); p = P(n)
    d.line([p(.10, .90), p(.90, .10)], fill=LINE, width=LW + 1)
    for i in range(1, 15):
        f = i / 15
        bx, by = .10 + .80 * f, .90 - .80 * f
        L = .16 * (1 - f * .5)
        for s in (-1, 1):
            a = -math.pi / 4 + s * .9 + math.pi / 2 * 0
            ex = bx + math.cos(-math.pi / 4 + s * 1.1) * L
            ey = by + math.sin(-math.pi / 4 + s * 1.1) * L
            d.line([p(bx, by), p(ex, ey)], fill=LIGHT if i % 2 else LINE, width=LW - 1)
    return t


def i_ornament(n):
    t, d = tile(n); p = P(n)
    d.ellipse([*p(.18, .24), *p(.82, .88)], fill=FILL, outline=LINE, width=LW)
    d.rectangle([*p(.42, .14), *p(.58, .26)], fill=FILL2, outline=LINE, width=LW)
    d.arc([*p(.44, .04), *p(.56, .16)], 180, 360, fill=LINE, width=LW - 1)
    zz = [p(.22 + .56 * j / 8, .56 + (.05 if j % 2 else -.02)) for j in range(9)]
    d.line(zz, fill=LIGHT, width=LW)
    for j in range(4):
        x = .32 + j * .12
        d.ellipse([*p(x - .02, .40), *p(x + .02, .44)], fill=LIGHT)
    return t


def i_bell(n):
    t, d = tile(n); p = P(n)
    pts = [p(.5, .14)]
    for j in range(13):
        f = j / 12
        a = math.pi * f
        pts.append(p(.5 + .22 * math.cos(math.pi - a) * (1 + .5 * f * 0), .40 - .18 * math.sin(a)))
    pts = [p(.28, .40), p(.36, .20), p(.5, .14), p(.64, .20), p(.72, .40), p(.76, .64), p(.86, .76),
           p(.14, .76), p(.24, .64)]
    poly(d, pts)
    d.ellipse([*p(.44, .74), *p(.56, .86)], fill=LIGHT)
    d.line([p(.20, .66), p(.80, .66)], fill=LIGHT, width=LW - 1)
    return t


def i_cane(n):
    t, d = tile(n); p = P(n)
    d.arc([*p(.30, .08), *p(.70, .44)], 180, 360, fill=LINE, width=int(n * .09))
    d.line([p(.66, .26), p(.66, .92)], fill=LINE, width=int(n * .09))
    for j in range(6):
        y = .34 + j * .1
        d.line([p(.62, y + .04), p(.70, y - .02)], fill=FILL, width=LW)
    return t


def i_mug(n):
    t, d = tile(n); p = P(n)
    d.arc([*p(.62, .42), *p(.86, .70)], 270, 90, fill=LINE, width=LW + 2)
    d.rounded_rectangle([*p(.20, .36), *p(.70, .88)], radius=n * .05, fill=FILL, outline=LINE, width=LW)
    flake(d, p(.45, .62), n * .1, LIGHT, LW - 2)
    for x in (.34, .45, .56):
        wave = [p(x + .03 * math.sin(j * 1.2), .30 - .02 * j) for j in range(9)]
        d.line(wave, fill=LIGHT, width=LW - 1)
    return t


def i_stocking(n):
    t, d = tile(n); p = P(n)
    pts = [p(.34, .26), p(.64, .26), p(.64, .62), p(.82, .74), p(.80, .90), p(.56, .90), p(.36, .70)]
    poly(d, pts)
    d.rectangle([*p(.28, .10), *p(.70, .28)], fill=FILL2, outline=LINE, width=LW)
    for j in range(3):
        y = .40 + j * .09
        d.line([p(.36, y), p(.64, y)], fill=LIGHT, width=LW - 1)
    return t


ICONS = [i_tree, i_mitten, i_sweater, i_reindeer, i_holly, i_gift, i_flake, i_branch,
         i_ornament, i_bell, i_cane, i_mug, i_stocking]


def star5(d, cx, cy, r, col, w):
    pts = []
    for k in range(10):
        a = -math.pi / 2 + k * math.pi / 5
        rr = r if k % 2 == 0 else r * .45
        pts.append((cx + math.cos(a) * rr, cy + math.sin(a) * rr))
    d.line(pts + [pts[0]], fill=col, width=w, joint="curve")


def sparkle(d, cx, cy, r, col):
    pts = []
    for k in range(8):
        a = k * math.pi / 4
        rr = r if k % 2 == 0 else r * .22
        pts.append((cx + math.cos(a) * rr, cy + math.sin(a) * rr))
    d.polygon(pts, fill=col)


def asterisk(d, cx, cy, r, col, w):
    for k in range(4):
        a = k * math.pi / 4
        d.line([(cx - math.cos(a) * r, cy - math.sin(a) * r), (cx + math.cos(a) * r, cy + math.sin(a) * r)], fill=col, width=w)


def christmas(rng):
    w, h = W * S, H * S
    ys = np.linspace(0, 1, h)[:, None]
    top, mid, bot = np.array([34, 84, 214.]), np.array([28, 70, 196.]), np.array([12, 34, 118.])
    col = np.where(ys < .55, top + (mid - top) * (ys / .55), mid + (bot - mid) * ((ys - .55) / .45))
    xs = np.linspace(-1, 1, w)[None, :]
    vig = 1 - .10 * xs ** 2
    arr = (col[:, None, :] * vig[..., None]).astype(np.uint8)
    arr = np.broadcast_to(arr, (h, w, 3)).copy()
    im = Image.fromarray(arr, "RGB").convert("RGBA")

    placed = []
    order = []
    tries = 0
    while len(placed) < 40 and tries < 30000:
        tries += 1
        size = rng.uniform(160, 225) * S
        rad = size * .42
        x, y = rng.uniform(-rad * .5, w + rad * .5), rng.uniform(-rad * .4, h + rad * .2)
        if any(math.hypot(x - px, y - py) < (rad + pr) * .93 for px, py, pr in placed):
            continue
        placed.append((x, y, rad))
    for x, y, rad in placed:
        if not order:
            order = list(rng.permutation(len(ICONS)))
        fn = ICONS[order.pop()]
        ic = fn(int(rad / .42)).rotate(rng.uniform(-22, 22), resample=Image.BICUBIC, expand=True)
        im.alpha_composite(ic, (int(x - ic.width / 2), int(y - ic.height / 2)))

    d = ImageDraw.Draw(im)
    for _ in range(260):
        x, y, rr = rng.uniform(0, w), rng.uniform(0, h), rng.uniform(2.2, 5.5) * S / 2
        d.ellipse([x - rr, y - rr, x + rr, y + rr], fill=(255, 255, 255, int(rng.uniform(170, 255))))
    for _ in range(16):
        sparkle(d, rng.uniform(0, w), rng.uniform(0, h * .9), rng.uniform(12, 24) * S, WHITE)
    for _ in range(12):
        star5(d, rng.uniform(0, w), rng.uniform(0, h * .9), rng.uniform(12, 20) * S, WHITE, 3 * S)
    for _ in range(12):
        asterisk(d, rng.uniform(0, w), rng.uniform(0, h * .9), rng.uniform(9, 15) * S, WHITE, 2 * S)

    im = im.resize((W, H), Image.LANCZOS)
    band = Image.new("RGBA", im.size, (0, 0, 0, 0))
    bd = ImageDraw.Draw(band)
    for k in range(int(H * .18)):
        a = int(110 * (k / (H * .18)) ** 1.4)
        bd.line([(0, int(H * .82) + k), (W, int(H * .82) + k)], fill=(8, 20, 70, a))
    im.alpha_composite(band)
    return im
