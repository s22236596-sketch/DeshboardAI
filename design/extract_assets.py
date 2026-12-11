#!/usr/bin/env python3
"""Crops icons/hero art from the mockups and samples exact colours.
Usage: extract_assets.py <mockups_dir> <out_dir>
Coordinates are in ORIGINAL mockup pixels (1440x2560)."""
import sys, os, json, warnings
warnings.filterwarnings("ignore")
from PIL import Image
src, out = sys.argv[1], sys.argv[2]
os.makedirs(out, exist_ok=True)
S = 1440/819.0  # factor from 819px-wide preview coordinates to real pixels
def box(x0,y0,x1,y1): return tuple(int(round(v*S)) for v in (x0,y0,x1,y1))
def img(n): return Image.open(os.path.join(src,n)).convert("RGB")
home, chat, mods, det, side, sett = [img(f"deshboard_{n}.png") for n in
    ("home","chat","modules","module_detail","sidebar","settings")]
crops = {
 "hero_desk.png":      (home, box(452,141,793,570)),
 "logo_leaf.png":      (home, box(117,42,187,110)),
 "logo_robot.png":     (mods, box(46,40,118,92)),
 "logo_sparkle.png":   (side, box(32,80,95,144)),
 "mod_gemma.png":      (mods, box(66,502,180,614)),
 "mod_phi.png":        (mods, box(66,812,180,925)),
 "mod_llama.png":      (mods, box(66,1087,180,1198)),
 "mod_gemma_big.png":  (det,  box(323,167,497,340)),
}
for name,(im,b) in crops.items():
    im.crop(b).save(os.path.join(out,name)); print("crop",name,b)
def px(im,x,y):
    X,Y=int(x*S),int(y*S); return "#%02X%02X%02X"%im.getpixel((X,Y))
def darkest(im,x0,y0,x1,y1):
    c=im.crop(box(x0,y0,x1,y1)); best=None
    for p in c.getdata():
        if best is None or sum(p)<sum(best): best=p
    return "#%02X%02X%02X"%best
def reddest(im,x0,y0,x1,y1):
    c=im.crop(box(x0,y0,x1,y1)); best=None
    for p in c.getdata():
        if best is None or p[1]+p[2]<best[1]+best[2]: best=p
    return "#%02X%02X%02X"%best
colors = {
 "background":      px(chat,400,1000),
 "primary_orange":  px(home,100,670),
 "primary_btn":     px(mods,150,1255),
 "primary_btn_end": px(det,60,1013),
 "user_bubble":     px(chat,240,320),
 "bot_bubble":      px(chat,400,600),
 "avatar_tint":     px(chat,50,170),
 "text_primary":    darkest(home,50,230,430,370),
 "text_secondary":  darkest(home,45,395,447,420),
 "text_hint":       darkest(chat,160,1350,470,1385),
 "text_timestamp":  darkest(chat,598,452,672,470),
 "card_surface":    px(home,300,1170),
 "card_border":     darkest(home,18,690,40,710),
 "online_green":    px(home,219,98),
 "ready_chip_bg":   px(home,60,490),
 "ready_chip_fg":   darkest(home,118,480,170,500),
 "delete_bg":       px(mods,600,690),
 "delete_fg":       reddest(mods,545,695,610,718),
 "loaded_chip_bg":  px(mods,228,612),
 "loaded_chip_fg":  darkest(mods,258,603,335,622),
 "scrim":           px(side,700,600),
 "sidebar_sel_bg":  px(side,300,360),
 "sidebar_sel_fg":  reddest(side,118,365,230,390),
 "warn_card_bg":    px(det,300,1380),
 "warn_text":       reddest(det,148,1335,590,1385),
 "detail_pill_bg":  px(det,455,455),
 "detail_pill_fg":  reddest(det,410,450,500,472),
 "toggle_on":       px(sett,690,520),
 "toggle_knob":     px(sett,727,518),
 "quick_icon_bg":   px(home,70,880),
 "dark_tile":       px(det,340,200),
 "divider":         darkest(det,70,518,750,524),
 "filter_chip_border": darkest(mods,168,405,180,440),
 "import_bg":       px(mods,120,330),
 "import_border":   reddest(mods,40,283,780,290),
}
json.dump(colors, open(os.path.join(out,"colors.json"),"w"), indent=2)
print(json.dumps(colors, indent=1))
