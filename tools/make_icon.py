"""Sinh icon Xoay Giỏi: khối 3x3 nhìn chéo, tầng trên xoay dở, sticker bo góc, ánh sáng trên-trái.
Xuất VectorDrawable cho Android (nền, hình, đơn sắc, logo trong app) và SVG để xem trước."""
import math, os, sys
import numpy as np

OUT = sys.argv[1] if len(sys.argv) > 1 else "."
TWIST = math.radians(21)
ELEV = math.radians(28)
AZ = math.radians(45)
cam = np.array([math.cos(ELEV) * math.sin(AZ), math.sin(ELEV), math.cos(ELEV) * math.cos(AZ)])
fwd = -cam
right = np.cross(fwd, [0, 1, 0]); right /= np.linalg.norm(right)
up = np.cross(right, fwd)
LIGHT = np.array([-0.45, 1.0, 0.55]); LIGHT /= np.linalg.norm(LIGHT)

def proj(p):
    return np.array([p @ right, -(p @ up)])  # y xuống như toạ độ ảnh

def roty(p, a):
    c, s = math.cos(a), math.sin(a)
    return np.array([c * p[0] + s * p[2], p[1], -s * p[0] + c * p[2]])

STICKER = {"U": (255, 214, 64), "F": (22, 196, 120), "R": (255, 128, 44)}
BODY = (24, 27, 36)

def shade(rgb, n):
    k = 0.80 + 0.21 * max(0.0, float(n @ LIGHT))
    return tuple(min(255, int(c * k)) for c in rgb)

def hexc(rgb, a=255):
    return "#%02X%02X%02X%02X" % (a, *rgb)

def rounded_rect(m, r, seg=5):
    """Hình vuông bo góc trong ô [0,1]², lề m, bán kính r."""
    pts = []
    corners = [(1 - m - r, 1 - m - r, 0), (m + r, 1 - m - r, 90), (m + r, m + r, 180), (1 - m - r, m + r, 270)]
    for cx, cy, a0 in corners:
        for i in range(seg + 1):
            a = math.radians(a0 + 90 * i / seg)
            pts.append((cx + r * math.cos(a), cy + r * math.sin(a)))
    return pts

polys = []  # (tên lớp, danh sách điểm 2D, màu, độ sâu)

def face(origin, eu, ev, normal, cols, rows, color_key, twist, depth_bias=0.0, sticker=True):
    """Mặt hình chữ nhật origin + s*eu + t*ev, chia ô cols x rows."""
    o = np.array(origin, float); eu = np.array(eu, float); ev = np.array(ev, float); n = np.array(normal, float)
    if twist:
        o = roty(o, TWIST); eu = roty(eu, TWIST); ev = roty(ev, TWIST); n = roty(n, TWIST)
    if n @ cam <= 0:
        return
    quad = [o, o + eu, o + eu + ev, o + ev]
    depth = float(np.mean([q @ cam for q in quad])) + depth_bias
    polys.append(("body", [proj(q) for q in quad], shade(BODY, n), depth))
    if not sticker:
        return
    for i in range(cols):
        for j in range(rows):
            pts = []
            for (u, v) in rounded_rect(0.075, 0.18):
                p = o + eu * ((i + u) / cols) + ev * ((j + v) / rows) + n * 0.002
                pts.append(proj(p))
            polys.append(("sticker", pts, shade(STICKER[color_key], n), depth + 0.0005))

H = 1.5
# khối dưới: y từ -1.5 đến 0.5 (2 tầng)
face((-H, -H, H), (3, 0, 0), (0, 2, 0), (0, 0, 1), 3, 2, "F", False, -10)
face((H, -H, H), (0, 0, -3), (0, 2, 0), (1, 0, 0), 3, 2, "R", False, -10)
face((-H, 0.5, H), (3, 0, 0), (0, 0, -3), (0, 1, 0), 3, 3, "U", False, -9, sticker=False)
# tầng trên xoắn: y từ 0.5 đến 1.5 (hở 0.04 cho rõ khe)
y0 = 0.54
face((-H, y0, H), (3, 0, 0), (0, 1.5 - y0, 0), (0, 0, 1), 3, 1, "F", True, 0)
face((H, y0, H), (0, 0, -3), (0, 1.5 - y0, 0), (1, 0, 0), 3, 1, "R", True, 0)
face((-H, y0, -H), (0, 0, 3), (0, 1.5 - y0, 0), (-1, 0, 0), 3, 1, "F", True, 0)
face((H, y0, -H), (-3, 0, 0), (0, 1.5 - y0, 0), (0, 0, -1), 3, 1, "R", True, 0)
face((-H, 1.5, H), (3, 0, 0), (0, 0, -3), (0, 1, 0), 3, 3, "U", True, 5)

# lớp khối dưới vẽ trước, tầng trên sau; trong cùng lớp theo độ sâu
polys.sort(key=lambda t: t[3])

# Đưa vào khung 108dp: cạnh lớn nhất ~60dp, tâm (54, 53)
allp = np.array([p for _, pts, _, _ in polys for p in pts])
mn, mx = allp.min(0), allp.max(0)
size = (mx - mn).max()
def fit(scale_to, cx, cy):
    s = scale_to / size
    c = (mn + mx) / 2
    return lambda p: ((p[0] - c[0]) * s + cx, (p[1] - c[1]) * s + cy)

def path_of(pts, f):
    q = [f(p) for p in pts]
    return "M" + " L".join("%.2f,%.2f" % t for t in q) + "Z"

def foreground(scale_to, cx, cy, with_shadow=True):
    f = fit(scale_to, cx, cy)
    items = []
    if with_shadow:
        bottom = max(f(p)[1] for p in allp)
        items.append(("shadow", cx, bottom - 1.5, scale_to * 0.46, scale_to * 0.09))
    for kind, pts, rgb, _ in polys:
        stroke = kind == "body"
        items.append((kind, path_of(pts, f), rgb, stroke))
    return items

def vector_xml(items, w=108, mono=False, logo=False):
    out = ['<vector xmlns:android="http://schemas.android.com/apk/res/android" xmlns:aapt="http://schemas.android.com/aapt"',
           '    android:width="%ddp" android:height="%ddp" android:viewportWidth="%d" android:viewportHeight="%d">' % (w, w, w, w)]
    for it in items:
        if it[0] == "shadow":
            if mono or logo: continue
            _, cx, cy, rx, ry = it
            out.append('    <path android:pathData="M%.2f,%.2f a%.2f,%.2f 0 1,0 %.2f,0 a%.2f,%.2f 0 1,0 %.2f,0Z">' % (cx - rx, cy, rx, ry, 2 * rx, rx, ry, -2 * rx))
            out.append('        <aapt:attr name="android:fillColor"><gradient android:type="radial" android:centerX="%.2f" android:centerY="%.2f" android:gradientRadius="%.2f">' % (cx, cy, rx))
            out.append('            <item android:offset="0" android:color="#55000000"/><item android:offset="1" android:color="#00000000"/></gradient></aapt:attr>')
            out.append('    </path>')
            continue
        kind, d, rgb, stroke = it
        if mono:
            if kind != "sticker": continue
            out.append('    <path android:fillColor="#FFFFFFFF" android:pathData="%s"/>' % d)
        else:
            extra = ' android:strokeColor="%s" android:strokeWidth="1.6" android:strokeLineJoin="round"' % hexc(rgb) if stroke else ""
            out.append('    <path android:fillColor="%s"%s android:pathData="%s"/>' % (hexc(rgb), extra, d))
    out.append('</vector>')
    return "\n".join(out) + "\n"

BG_XML = '''<vector xmlns:android="http://schemas.android.com/apk/res/android" xmlns:aapt="http://schemas.android.com/aapt"
    android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">
    <path android:pathData="M0,0h108v108h-108z">
        <aapt:attr name="android:fillColor"><gradient android:type="linear" android:startX="0" android:startY="0" android:endX="108" android:endY="108">
            <item android:offset="0" android:color="#FF5266FF"/><item android:offset="0.55" android:color="#FF3341D6"/><item android:offset="1" android:color="#FF1C1F7A"/></gradient></aapt:attr>
    </path>
    <path android:pathData="M54,-10a64,64 0 1,0 0.1,0Z">
        <aapt:attr name="android:fillColor"><gradient android:type="radial" android:centerX="30" android:centerY="22" android:gradientRadius="62">
            <item android:offset="0" android:color="#33FFFFFF"/><item android:offset="1" android:color="#00FFFFFF"/></gradient></aapt:attr>
    </path>
</vector>
'''

fg = foreground(58, 54, 53)
res = os.path.join(OUT, "app/src/main/res/drawable")
open(os.path.join(res, "ic_launcher_foreground.xml"), "w").write(vector_xml(fg))
open(os.path.join(res, "ic_launcher_background.xml"), "w").write(BG_XML)
open(os.path.join(res, "ic_launcher_monochrome.xml"), "w").write(vector_xml(foreground(58, 54, 54, False), mono=True))
open(os.path.join(res, "ic_logo.xml"), "w").write(vector_xml(foreground(100, 54, 54, False), logo=True))

# SVG xem trước (nền + hình, cắt khung tròn và vuông bo góc)
def svg(items, shape):
    s = ['<svg xmlns="http://www.w3.org/2000/svg" width="432" height="432" viewBox="0 0 108 108"><defs>',
         '<linearGradient id="bg" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#5266FF"/><stop offset="0.55" stop-color="#3341D6"/><stop offset="1" stop-color="#1C1F7A"/></linearGradient>',
         '<radialGradient id="hl" cx="30" cy="22" r="62" gradientUnits="userSpaceOnUse"><stop offset="0" stop-color="#fff" stop-opacity="0.2"/><stop offset="1" stop-color="#fff" stop-opacity="0"/></radialGradient>',
         '<clipPath id="m">%s</clipPath></defs><g clip-path="url(#m)"><rect width="108" height="108" fill="url(#bg)"/><rect width="108" height="108" fill="url(#hl)"/>' % shape]
    for it in items:
        if it[0] == "shadow":
            _, cx, cy, rx, ry = it
            s.append('<radialGradient id="sh" cx="%.2f" cy="%.2f" r="%.2f" gradientUnits="userSpaceOnUse" gradientTransform="translate(0 %.2f) scale(1 %.3f) translate(0 %.2f)"><stop offset="0" stop-color="#000" stop-opacity="0.33"/><stop offset="1" stop-color="#000" stop-opacity="0"/></radialGradient>' % (cx, cy, rx, cy, ry / rx, -cy))
            s.append('<ellipse cx="%.2f" cy="%.2f" rx="%.2f" ry="%.2f" fill="url(#sh)"/>' % (cx, cy, rx, ry))
            continue
        kind, d, rgb, stroke = it
        st = ' stroke="#%02X%02X%02X" stroke-width="1.6" stroke-linejoin="round"' % rgb if stroke else ""
        s.append('<path d="%s" fill="#%02X%02X%02X"%s/>' % (d.replace("Z", "Z "), *rgb, st))
    s.append("</g></svg>")
    return "".join(s)

open("/tmp/icon_circle.svg", "w").write(svg(fg, '<circle cx="54" cy="54" r="36"/>'.replace('r="36"', 'r="54"')))
open("/tmp/icon_squircle.svg", "w").write(svg(fg, '<rect x="9" y="9" width="90" height="90" rx="22"/>'))
print("ok", len(polys), "đa giác")
