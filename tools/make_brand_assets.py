"""Launcher icons and splash pieces from the brand images in design/brand/.

    python -I tools/make_brand_assets.py

Inputs: design/brand/app-icon-set.webp (sheet of six icon ideas; the launcher icon is the bell with a capsule),
design/brand/logo-clean.png (1254x1254 logo, leaf tips under the swoosh removed) for the symbol,
design/brand/logo-source.webp (same logo, leaves whole) for the wordmark.
Crop boxes are in those images' pixels; change them if the artwork changes.
"""
import os
from PIL import Image, ImageDraw

R = 'app/src/main/res'
ICON_BOX = (1032, 538, 1448, 954)       # inside of the bell-and-capsule tile, clear of its rounded corners
SYMBOL_BOX = (180, 135, 1115, 868)      # calendar + pill + bell + swoosh, no wordmark
WORDMARK_BOX = (120, 830, 1130, 1118)   # "TakeWell" with its whole leaves (a bit of swoosh is cleaned off)
LETTERS_TOP = 905                       # rows above this keep only the leaves


def keep_only_leaves_above(im, top):
    """Above the letters, whiten everything that is not leaf green (the swoosh is teal, the leaves yellow-green)."""
    im = im.copy(); px = im.load(); w, _ = im.size
    for y in range(top):
        for x in range(w):
            r, g, b = px[x, y][:3]
            leaf = g > 120 and g > r + 30 and r > b + 15
            if not leaf: px[x, y] = (255, 255, 255)
    return im


def white_to_alpha(im):
    """Logo art drawn on white -> the same art on transparent (colour-to-alpha against white)."""
    im = im.convert('RGBA'); px = im.load(); w, h = im.size
    for y in range(h):
        for x in range(w):
            r, g, b, _ = px[x, y]
            a = max(255 - r, 255 - g, 255 - b)
            if a == 0:
                px[x, y] = (255, 255, 255, 0); continue
            f = 255 / a
            px[x, y] = tuple(max(0, min(255, round(255 - (255 - c) * f))) for c in (r, g, b)) + (a,)
    return im


def trim(im):
    return im.crop(im.getchannel('A').point(lambda v: 255 if v > 12 else 0).getbbox())


def fit(img, canvas, frac):
    c = Image.new('RGBA', (canvas, canvas), (0, 0, 0, 0)); s = canvas * frac / max(img.size)
    r = img.resize((round(img.size[0] * s), round(img.size[1] * s)), Image.LANCZOS)
    c.alpha_composite(r, ((canvas - r.size[0]) // 2, (canvas - r.size[1]) // 2)); return c


def masked(img, n, frac, shape):
    base = Image.new('RGBA', (n, n), (255, 255, 255, 255)); base.alpha_composite(fit(img, n, frac))
    m = Image.new('L', (n, n), 0); d = ImageDraw.Draw(m)
    if shape == 'round': d.ellipse((0, 0, n - 1, n - 1), fill=255)
    else: d.rounded_rectangle((0, 0, n - 1, n - 1), radius=round(n * 0.22), fill=255)
    out = Image.new('RGBA', (n, n), (0, 0, 0, 0)); out.paste(base, (0, 0), m); return out


def width(im, w):
    return im.resize((w, round(im.size[1] * w / im.size[0])), Image.LANCZOS)


def main():
    logo = Image.open('design/brand/logo-clean.png').convert('RGB')
    symbol = trim(white_to_alpha(logo.crop(SYMBOL_BOX)))
    src = Image.open('design/brand/logo-source.webp').convert('RGB')
    word = trim(white_to_alpha(keep_only_leaves_above(src.crop(WORDMARK_BOX), LETTERS_TOP - WORDMARK_BOX[1])))
    icon = Image.open('design/brand/app-icon-set.webp').convert('RGBA').crop(ICON_BOX)
    for d, k in {'mdpi': 1, 'hdpi': 1.5, 'xhdpi': 2, 'xxhdpi': 3, 'xxxhdpi': 4}.items():
        os.makedirs(f'{R}/mipmap-{d}', exist_ok=True)
        n108 = round(108 * k)
        # the tile fills (a bit more than) the 72dp the launcher shows; the white background layer is around it
        fg = Image.new('RGBA', (n108, n108), (0, 0, 0, 0))
        inner = round(76 * k)
        fg.alpha_composite(icon.resize((inner, inner), Image.LANCZOS), ((n108 - inner) // 2,) * 2)
        fg.save(f'{R}/mipmap-{d}/ic_launcher_foreground.png')
        # themed (monochrome) icon: the saturated blue parts (bell, rings, capsule)
        mono = Image.new('RGBA', (n108, n108), (0, 0, 0, 0)); mp = mono.load(); fp = fg.load()
        for y in range(n108):
            for x in range(n108):
                r, g, b, _ = fp[x, y]
                a = max(0, min(255, (b - r) * 2 - 120)) if g < 170 else 0  # skip the pale wave
                if (n108 - inner) // 2 < x < (n108 + inner) // 2 and (n108 - inner) // 2 < y < (n108 + inner) // 2:
                    mp[x, y] = (0, 0, 0, a)
        mono.save(f'{R}/mipmap-{d}/ic_launcher_monochrome.png')
        n = round(48 * k)
        for shape, name in (('square', 'ic_launcher'), ('round', 'ic_launcher_round')):
            m = Image.new('L', (n, n), 0); dr = ImageDraw.Draw(m)
            if shape == 'round': dr.ellipse((0, 0, n - 1, n - 1), fill=255)
            else: dr.rounded_rectangle((0, 0, n - 1, n - 1), radius=round(n * 0.22), fill=255)
            out = Image.new('RGBA', (n, n), (0, 0, 0, 0)); out.paste(icon.resize((n, n), Image.LANCZOS), (0, 0), m)
            out.save(f'{R}/mipmap-{d}/{name}.png')
    os.makedirs(f'{R}/mipmap-anydpi-v26', exist_ok=True)
    xml = ('<?xml version="1.0" encoding="utf-8"?>\n'
           '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
           '    <background android:drawable="@color/ic_launcher_background" />\n'
           '    <foreground android:drawable="@mipmap/ic_launcher_foreground" />\n'
           '    <monochrome android:drawable="@mipmap/ic_launcher_monochrome" />\n'
           '</adaptive-icon>\n')
    for f in ('ic_launcher.xml', 'ic_launcher_round.xml'):
        open(f'{R}/mipmap-anydpi-v26/{f}', 'w').write(xml)
    os.makedirs(f'{R}/drawable-nodpi', exist_ok=True)
    width(symbol, 900).save(f'{R}/drawable-nodpi/splash_symbol.png')
    width(word, 1000).save(f'{R}/drawable-nodpi/splash_wordmark.png')


if __name__ == '__main__':
    main()
