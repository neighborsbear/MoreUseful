"""The logo: a crossbow loaded with a torch, built out of the game's own pixels, and "+ USEFUL": the plus is the "more".

python3 tools/make_logo.py <folder with crossbow_standby.png, torch.png, flame.png and ascii.png from the game> [big.png]
"""
import sys
import numpy as np
from PIL import Image, ImageFilter

TEXTURES = sys.argv[1]
W = 1600  # drawn this large and scaled down once, so that slanted edges are smooth and pixels stay square


def turn(axis, degrees):
    c, s = np.cos(np.radians(degrees)), np.sin(np.radians(degrees))
    return np.array({'x': [[1, 0, 0], [0, c, -s], [0, s, c]], 'y': [[c, 0, s], [0, 1, 0], [-s, 0, c]], 'z': [[c, -s, 0], [s, c, 0], [0, 0, 1]]}[axis])


class Scene:
    def __init__(self, view, scale, centre):
        self.view, self.scale, self.centre = view, scale, np.array(centre)
        self.color = np.zeros((W, W, 3), np.uint8)
        self.depth = np.full((W, W), -np.inf)
        self.light = np.array([-0.25, 0.62, 0.75])

    def quad(self, corners, color, glow):
        p = corners @ self.view.T
        normal = np.cross(p[1] - p[0], p[3] - p[0])
        if normal[2] <= 1e-9:
            return
        normal /= np.linalg.norm(normal)
        shade = 1 if glow else 0.62 + 0.78 * max(0, normal @ self.light)
        xy = p[:, :2] * [self.scale, -self.scale] + self.centre
        lo, hi = np.maximum(np.floor(xy.min(0)).astype(int), 0), np.minimum(np.ceil(xy.max(0)).astype(int) + 1, W)
        if (hi <= lo).any():
            return
        xs, ys = np.meshgrid(np.arange(lo[0], hi[0]) + 0.5, np.arange(lo[1], hi[1]) + 0.5)
        a, b = xy[1] - xy[0], xy[3] - xy[0]
        det = a[0] * b[1] - a[1] * b[0]
        dx, dy = xs - xy[0][0], ys - xy[0][1]
        u, v = (dx * b[1] - dy * b[0]) / det, (dy * a[0] - dx * a[1]) / det
        z = p[0][2] + u * (p[1][2] - p[0][2]) + v * (p[3][2] - p[0][2])
        box = np.s_[lo[1]:hi[1], lo[0]:hi[0]]
        e = 0.004
        hit = (u >= -e) & (u <= 1 + e) & (v >= -e) & (v <= 1 + e) & (z > self.depth[box])
        self.depth[box][hit] = z[hit]
        self.color[box][hit] = np.clip(np.array(color) * shade, 0, 255)

    def voxels(self, cells, place, glow=False):
        """cells: {(x, y, z): colour}; place: turns a corner of that grid into a point of the scene."""
        for (x, y, z), color in cells.items():
            for side, a, b in (((1, 0, 0), (0, 1, 0), (0, 0, 1)), ((0, 1, 0), (0, 0, 1), (1, 0, 0)), ((0, 0, 1), (1, 0, 0), (0, 1, 0))):
                for way in (1, -1):
                    if (x + side[0] * way, y + side[1] * way, z + side[2] * way) in cells:
                        continue
                    a_, b_ = (np.array(a), np.array(b)) if way > 0 else (np.array(b), np.array(a))
                    at = np.array([x, y, z]) + (np.array(side) if way > 0 else 0)
                    self.quad(np.array([place(at), place(at + a_), place(at + a_ + b_), place(at + b_)], float), color, glow)

    def image(self):
        solid = Image.fromarray(np.where(np.isfinite(self.depth), 255, 0).astype(np.uint8))
        return Image.fromarray(self.color), solid


def pixels(name):
    image = np.array(Image.open(f'{TEXTURES}/{name}.png').convert('RGBA'))
    return {(x, y): tuple(int(c) for c in image[y, x, :3]) for y in range(image.shape[0]) for x in range(image.shape[1]) if image[y, x, 3] > 60}


view = turn('x', 16) @ turn('y', -24) @ turn('z', -6)
SIZE = 70

# The crossbow, mirrored, so that it aims up to the right. It is what sits in the middle, whatever sticks out of it.
bow = {(15 - x, 15 - y, 0): c for (x, y), c in pixels('crossbow_standby').items()}


def in_plane(p):
    return p[0] - 8, p[1] - 8, (p[2] - 0.5) * 1.5


corners = np.array([in_plane((x + i, y + j, z + k)) for x, y, z in bow for i in (0, 1) for j in (0, 1) for k in (0, 1)]) @ view.T
middle = (corners.min(0) + corners.max(0)) / 2
# A little to the left of it: the torch weighs on the right, and this is what looks like the middle.
scene = Scene(view, SIZE, (W * 0.45 - middle[0] * SIZE, W / 2 + middle[1] * SIZE))
scene.voxels(bow, in_plane)

# The torch where the arrow would be, along the stock.
along, across = np.array([1, 1, 0]) / 2 ** 0.5, np.array([-1, 1, 0]) / 2 ** 0.5
up = np.array([0, 0, 1])
torch = pixels('torch')
rod = {(i, j, 15 - row): torch[(7 + (i if j == 0 else 1 - i), row)] for i in range(2) for j in range(2) for row in range(6, 16)}
size, start = 1.15, -3.2
lit = {k: c for k, c in rod.items() if k[2] >= 8}
wood = {k: c for k, c in rod.items() if k[2] < 8}


def on_stock(p):
    return along * (start + p[2] * size) + across * (p[0] - 1) * size + up * (0.75 + p[1] * size)


scene.voxels(wood, on_stock)
scene.voxels(lit, on_stock, glow=True)

# Its flame.
flame = {(x, 7 - y, 0): c for (x, y), c in pixels('flame').items()}
scene.voxels(flame, lambda p: along * (start + 10 * size - 0.6 + p[1] * 0.8) + across * (p[0] - 4) * 0.8 + up * (0.75 + size + (p[2] - 0.5) * 0.9), glow=True)

# Behind it all: evening blue, warm around the flame.
ys, xs = np.mgrid[0:W, 0:W] / W
t = np.clip(np.hypot(xs - 0.5, ys - 0.5) / 0.75, 0, 1)[..., None]
sky = np.array([96, 178, 232]) * (1 - t) + np.array([38, 88, 158]) * t
tip = view @ (along * (start + 13 * size) + up * 2) * scene.scale
glow = np.exp(-((xs * W - scene.centre[0] - tip[0]) ** 2 + (ys * W - scene.centre[1] + tip[1]) ** 2) / (2 * 260 ** 2))[..., None] * 0.85
img = Image.fromarray((sky * (1 - glow) + np.array([255, 190, 84]) * glow).astype(np.uint8))


def put(image, solid, blur=26, drop=(-14, 30)):
    shade = Image.new('L', (W, W), 0)
    shade.paste(solid, drop)
    img.paste((10, 22, 48), (0, 0), shade.filter(ImageFilter.GaussianBlur(blur)).point(lambda v: v * 6 // 10))
    img.paste(image, (0, 0), solid)


put(*scene.image())

# The name in the game's own letters, with the light from above.
sheet = np.array(Image.open(f'{TEXTURES}/ascii.png').convert('RGBA'))[..., 3] > 0


def letter(char):
    row, column = ord(char) // 16 * 8, ord(char) % 16 * 8
    dots = sheet[row:row + 7, column:column + 8]
    return dots[:, :np.nonzero(dots.any(0))[0].max() + 1]


def shaded(char, height):
    top, bottom = ((255, 232, 96), (246, 150, 30)) if char == '+' else ((255, 255, 255), (196, 210, 228))
    return tuple(int(b + (t - b) * height) for t, b in zip(top, bottom))


NAME = '+USEFUL'
name = Scene(turn('x', 14), 35, (W * 0.5, W * 0.85))
left = -(sum(letter(char).shape[1] + 1 for char in NAME) - 1) / 2
for char in NAME:
    dots = letter(char)
    cells = {(x, 6 - y, 0): shaded(char, (6 - y) / 6) for y, x in zip(*np.nonzero(dots))}
    name.voxels(cells, lambda p: (left + p[0], p[1] - 3.5, (p[2] - 0.5) * 1.8))
    left += dots.shape[1] + 1
image, solid = name.image()
put(Image.new('RGB', (W, W), (22, 34, 66)), solid.filter(ImageFilter.MaxFilter(25)), 16, (0, 16))
img.paste(image, (0, 0), solid)

img.resize((400, 400), Image.LANCZOS).save('src/main/resources/logo.png')
if len(sys.argv) > 2:
    img.resize((800, 800), Image.LANCZOS).save(sys.argv[2])
