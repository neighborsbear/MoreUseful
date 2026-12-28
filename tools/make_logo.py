"""Puts the name on the picture that `gradlew runTour -Plogo` takes. python3 tools/make_logo.py <Anton.ttf> [big.png]"""
import sys
from PIL import Image, ImageDraw, ImageFilter, ImageFont

W = 1440
shot = Image.open('run-tour/screenshots/logo.png').convert('RGB')
# Twice the size, every pixel sharp.
img = shot.crop((280, 0, 1000, 720)).resize((W, W), Image.NEAREST)


def line(text, width, bottom, color):
    size = 10
    while ImageFont.truetype(sys.argv[1], size + 4).getbbox(text)[2] < width:
        size += 4
    font = ImageFont.truetype(sys.argv[1], size)
    x0, y0, x1, y1 = font.getbbox(text)
    at = ((W - (x1 - x0)) / 2 - x0, bottom - y1)
    shade = Image.new('L', (W, W), 0)
    ImageDraw.Draw(shade).text((at[0], at[1] + 12), text, font=font, fill=235, stroke_width=14, stroke_fill=235)
    img.paste((30, 18, 10), (0, 0), shade.filter(ImageFilter.GaussianBlur(12)))
    ImageDraw.Draw(img).text(at, text, font=font, fill=color)


line('MORE', 500, 290, (255, 205, 60))
line('USEFUL', 1180, 1400, (242, 242, 242))
img.resize((400, 400), Image.LANCZOS).save('src/main/resources/logo.png')
if len(sys.argv) > 2:
    img.resize((720, 720), Image.LANCZOS).save(sys.argv[2])
