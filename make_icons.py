import numpy as np
from PIL import Image
import os

SRC = r"C:\Users\YOGA\.dsh\attachments\v1\objects\2e\2e354a7f9a58f81aceccf0b1ebdf515e225aba7872e5d9f0030503ab9cc3abf1"
OUT = r"C:\Users\YOGA\Desktop\02_项目代码\评课助手\eval-helper\app\src\main\res"

img = Image.open(SRC).convert("RGB")
arr = np.asarray(img).astype(np.int16)
h, w = arr.shape[:2]

# 背景色取四角平均
corners = np.concatenate([arr[0:20, 0:20].reshape(-1,3), arr[0:20, -20:].reshape(-1,3),
                          arr[-20:, 0:20].reshape(-1,3), arr[-20:, -20:].reshape(-1,3)])
bg = tuple(int(v) for v in corners.mean(axis=0))
print("bg", bg)

import colorsys
hsv = np.asarray(img.convert('HSV')).astype(np.int16)
V = hsv[...,2]; S = hsv[...,1]
mask = (V < 190) | (S > 100)
ys, xs = np.where(mask)
print("bbox", xs.min(), xs.max(), ys.min(), ys.max())
x0, x1, y0, y1 = xs.min(), xs.max(), ys.min(), ys.max()
pad = int(max(x1-x0, y1-y0) * 0.10)
x0 = max(0, x0-pad); y0 = max(0, y0-pad); x1 = min(w, x1+pad); y1 = min(h, y1+pad)
emblem = img.crop((x0, y0, x1, y1))
print("emblem", emblem.size)

def square(img, ratio, bgc, size, mode="RGB"):
    side = int(max(img.size) / ratio)
    canvas = Image.new(mode, (side, side), bgc if mode == "RGB" else (0,0,0,0))
    im = img
    if mode == "RGBA":
        im = img.convert("RGBA")
        # 去掉接近背景色的像素，让自适应图标背景透出来
        a = np.asarray(im).astype(np.int16)
        d = np.abs(a[..., :3] - np.array(bgc)).sum(axis=2)
        alpha = np.where(d > 40, 255, 0).astype(np.uint8)
        a[..., 3] = alpha
        im = Image.fromarray(a.astype(np.uint8), "RGBA")
    canvas.paste(im, ((side - im.width)//2, (side - im.height)//2),
                 im if mode == "RGBA" else None)
    return canvas.resize((size, size), Image.LANCZOS)

dens = {"mdpi":48, "hdpi":72, "xhdpi":96, "xxhdpi":144, "xxxhdpi":192}
for d, s in dens.items():
    p = os.path.join(OUT, "mipmap-" + d)
    os.makedirs(p, exist_ok=True)
    square(emblem, 0.92, bg, s).save(os.path.join(p, "ic_launcher.png"))
    square(emblem, 0.58, bg, int(s*2.25), "RGBA").save(os.path.join(p, "ic_launcher_foreground.png"))
    print("wrote", d)

os.makedirs(os.path.join(OUT, "mipmap-anydpi-v26"), exist_ok=True)
xml = '''<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@color/icon_bg" />
    <foreground android:drawable="@mipmap/ic_launcher_foreground" />
</adaptive-icon>
'''
open(os.path.join(OUT, "mipmap-anydpi-v26", "ic_launcher.xml"), "w", encoding="utf-8").write(xml)

col = '#%02X%02X%02X' % bg
open(os.path.join(OUT, "values", "colors.xml"), "w", encoding="utf-8").write(
    '<?xml version="1.0" encoding="utf-8"?>\n<resources>\n    <color name="icon_bg">%s</color>\n</resources>\n' % col)
print("done", col)

