#!/usr/bin/env python3
"""Draws the app icon (orange tile + white 4-point sparkle) into mipmap-* folders."""
import sys, os
from PIL import Image, ImageDraw
res = sys.argv[1]
def icon(size):
    S = size*4
    im = Image.new("RGBA",(S,S),(0,0,0,0)); d = ImageDraw.Draw(im)
    d.rounded_rectangle((0,0,S-1,S-1), radius=int(S*0.24), fill=(0xF0,0x7C,0x4A,255))
    c = S/2; r = S*0.30
    corners = [(c,c-r),(c+r,c),(c,c+r),(c-r,c)]
    pts = []
    for i in range(4):
        a, b = corners[i], corners[(i+1)%4]
        mid = ((a[0]+b[0])/2, (a[1]+b[1])/2)
        ctl = (c+(mid[0]-c)*0.12, c+(mid[1]-c)*0.12)
        for k in range(41):
            t = k/40
            pts.append(((1-t)**2*a[0]+2*(1-t)*t*ctl[0]+t*t*b[0], (1-t)**2*a[1]+2*(1-t)*t*ctl[1]+t*t*b[1]))
    d.polygon(pts, fill=(255,255,255,255))
    return im.resize((size,size), Image.LANCZOS)
for name,px in (("mdpi",48),("hdpi",72),("xhdpi",96),("xxhdpi",144),("xxxhdpi",192)):
    p = os.path.join(res, f"mipmap-{name}"); os.makedirs(p, exist_ok=True)
    icon(px).save(os.path.join(p,"ic_launcher.png"))
print("launcher icons written")
