"""Puts two item icons and the name on the pictures that `gradlew runTour -Plogo` takes.

python3 tools/make_logo.py <Anton.ttf> <folder with lead.png, torch.png, crossbow_standby.png from the game> <lead|torch> <big.png>
"""
import sys
from PIL import Image, ImageDraw, ImageFilter, ImageFont

FONT, TEXTURES, SCENE, BIG = sys.argv[1:5]
W = 1440
CROP = {'lead': (280, 0, 1000, 720), 'torch': (330, 120, 930, 720)}[SCENE]
img = Image.open(f'run-tour/screenshots/logo-{SCENE}.png').convert('RGB').crop(CROP).resize((W, W), Image.NEAREST)


def paste(mask, layer):
    """With a soft shadow, to stand out from the scene."""
    shade = Image.new('L', (W, W), 0)
    shade.paste(mask, (0, 10))
    shade = shade.filter(ImageFilter.MaxFilter(21)).filter(ImageFilter.GaussianBlur(10)).point(lambda v: v * 9 // 10)
    img.paste((24, 16, 10), (0, 0), shade)
    img.paste(layer, (0, 0), mask)


def text(words, width, middle, bottom, color):
    size = 10
    while ImageFont.truetype(FONT, size + 4).getbbox(words)[2] < width:
        size += 4
    font = ImageFont.truetype(FONT, size)
    x0, y0, x1, y1 = font.getbbox(words)
    mask = Image.new('L', (W, W), 0)
    ImageDraw.Draw(mask).text((middle - (x0 + x1) / 2, bottom - y1), words, font=font, fill=255)
    paste(mask, Image.new('RGB', (W, W), color))


def icon(name, scale, middle, top):
    item = Image.open(f'{TEXTURES}/{name}.png').convert('RGBA')
    item = item.crop(item.getbbox())
    item = item.resize((item.width * scale, item.height * scale), Image.NEAREST)
    layer = Image.new('RGBA', (W, W))
    layer.paste(item, (middle - item.width // 2, top - item.height // 2))
    paste(layer.getchannel('A'), layer.convert('RGB'))


icon(SCENE, 22 if SCENE == 'lead' else 30, 430, 250)
text('+', 150, 720, 330, (255, 255, 255))
icon('crossbow_standby', 22, 1010, 250)
text('MORE USEFUL', 1330, 720, 1390, (255, 205, 60))
img.resize((400, 400), Image.LANCZOS).save('src/main/resources/logo.png')
img.resize((720, 720), Image.LANCZOS).save(BIG)
