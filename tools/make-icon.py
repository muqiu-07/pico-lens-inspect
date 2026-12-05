"""生成 1024x1024 应用图标：暖白卡纸底 + 双同心圆缺口（光圈叶片意象）。

要点：缺口不做「底色覆盖」（会留下光晕），而是把外环直接画成带缺口的弧，
红色短弧精确填在缺口内、且比环带细一档。
"""

from PIL import Image, ImageDraw, ImageFilter
import math

S = 1024
SS = 4
W = S * SS

SLATE = (20, 24, 30)
WINE = (158, 27, 50)

# 1) 暖白渐变底
img = Image.new("RGB", (W, W), (255, 254, 251))
top, bot = (255, 254, 251), (240, 234, 224)
px = img.load()
for y in range(W):
    t = y / (W - 1)
    row = (
        int(top[0] + (bot[0] - top[0]) * t),
        int(top[1] + (bot[1] - top[1]) * t),
        int(top[2] + (bot[2] - top[2]) * t),
    )
    for x in range(W):
        px[x, y] = row

# 2) 右上极淡高光
glow = Image.new("L", (W, W), 0)
ImageDraw.Draw(glow).ellipse([W * 0.50, -W * 0.28, W * 1.30, W * 0.52], fill=64)
glow = glow.filter(ImageFilter.GaussianBlur(W * 0.11))
img = Image.composite(Image.new("RGB", (W, W), (255, 255, 255)), img, glow)

d = ImageDraw.Draw(img, "RGBA")
cx = cy = W // 2

R_OUT = W * 0.325
W_OUT = W * 0.052
GAP_START = -66.0
GAP_SPAN = 58.0


def arc_band(radius, band_w, color, start, end, alpha=255):
    box = [cx - radius, cy - radius, cx + radius, cy + radius]
    d.arc(box, start=start, end=end, fill=color + (alpha,), width=int(band_w))


# 3) 外环：只画缺口以外的部分
arc_band(R_OUT, W_OUT, SLATE, GAP_START + GAP_SPAN, GAP_START + 360)

# 4) 红色短弧：落在缺口内，比环带细
arc_band(R_OUT, W_OUT * 0.60, WINE, GAP_START + 3, GAP_START + GAP_SPAN - 3)

# 5) 内环：细环，闭合
arc_band(W * 0.205, W * 0.022, SLATE, 0, 360, alpha=205)

# 6) 中心实心点 + 五枚刻度（对应五个磨损分区）
r_dot = W * 0.030
d.ellipse([cx - r_dot, cy - r_dot, cx + r_dot, cy + r_dot], fill=SLATE)

r_tick = W * 0.128
for i in range(5):
    ang = math.radians(-90 + i * 72)
    tx = cx + r_tick * math.cos(ang)
    ty = cy + r_tick * math.sin(ang)
    tr = W * 0.0102
    d.ellipse([tx - tr, ty - tr, tx + tr, ty + tr], fill=SLATE + (145,))

img.resize((S, S), Image.LANCZOS).save(
    r"C:\Users\hopeautumn\Documents\Trae-CN\default\pico-lens-inspect\docs\store\icon-1024.png"
)
print("saved icon-1024.png")
