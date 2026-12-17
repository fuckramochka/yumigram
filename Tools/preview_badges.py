#!/usr/bin/env python3
"""Raster preview of real badge SVG assets; not a screenshot from an installed APK.

Run with Python 3, Pillow and Inkscape:
  python3 Tools/preview_badges.py /tmp/yumi-badges.png
Each unreadjusted size is one pixel per dp, including 14/18/24px. This sheet
approximates the Java drawable's settled frame and role colors; it does not
claim to match Android Skia antialiasing exactly.
"""
import io
from pathlib import Path
import subprocess
import sys
import tempfile
import xml.etree.ElementTree as ET
from PIL import Image, ImageDraw, ImageFont

ASSETS = Path(__file__).resolve().parents[1] / "TMessagesProj/src/main/assets"
ORIGINALS = ASSETS / "yumigram/badges"
SIZES = (14, 16, 18, 20, 24)
NS = "http://www.w3.org/2000/svg"
ET.register_namespace("", NS)
TYPE = ("frame", "layers", "pixel")

def rgb(s):
    s = s.lstrip("#")
    return tuple(int(s[i:i+2],16) for i in (0,2,4))

def hexcolor(c):
    return "#%02x%02x%02x" % tuple(c)

def from_theme(name, key, fallback):
    for row in (ASSETS / (name+".attheme")).read_bytes().splitlines():
        if row.startswith(key.encode()+b"="):
            try:
                return rgb(f"{int(row.split(b'=',1)[1]) & 0xffffff:06x}")
            except ValueError:
                break
    return rgb(fallback)

def light(c):
    out = [v/255 for v in c]
    linear = [v/12.92 if v<=.04045 else ((v+.055)/1.055)**2.4 for v in out]
    return sum(x*y for x,y in zip(linear,(.2126,.7152,.0722)))

def contrast(c,d):
    lo,hi=sorted((light(c),light(d)))
    return (hi+.05)/(lo+.05)

def blend(c,d,w):
    return tuple(int(a*(1-w)+b*w) for a,b in zip(c,d))

def badge_tint(c, accent, dark):
    result=blend(c,accent,.18)
    return blend(result,(255,255,255),.35) if dark else result

def cut_color(plate, text, adaptive):
    if not adaptive or contrast(plate,text)>=4.5:
        return text
    return max(((0,0,0),(255,255,255)),key=lambda c:contrast(c,plate))

cases = [
    ("Day / profile", "day", "windowBackgroundWhite", "#ffffff", "#4e8fd2", False),
    ("Night / dialog", "night", "windowBackgroundWhite", "#18212a", "#58a6e5", True),
    ("Arctic / outgoing role", "arctic", "chat_outBubble", "#3470d4", "#54a9eb", False),
]
def preview(path, adaptive):
    cols=(150,194,238,282,326)
    width,height=850,428
    image = Image.new("RGB",(width,height),"#edf0f2")
    painter=ImageDraw.Draw(image)
    text=ImageFont.truetype("DejaVuSans.ttf",13)
    title=ImageFont.truetype("DejaVuSans-Bold.ttf",18)
    small=ImageFont.truetype("DejaVuSans.ttf",11)
    painter.text((18,12),"YUMIGRAM / BADGE RASTER QA",font=title,fill="#1b2732")
    painter.text((19,38),("Adaptive interior contrast" if adaptive else "Current drawable tint policy") + " · real SVG geometry, 1px/dp · raster preview, not APK",font=small,fill="#374757")
    for i,size in enumerate(SIZES):
        painter.text((cols[i],58),str(size)+"dp",font=small,fill="#44576a")
    painter.text((380,58),"18dp in a nickname row",font=small,fill="#44576a")
    painter.text((687,58),"Layers interior / plate",font=small,fill="#44576a")
    with tempfile.TemporaryDirectory() as tmp:
        input_path=Path(tmp)/"mark.svg"
        for k,(role,name,key,fb,accent_fb,dark) in enumerate(cases):
            y=77+k*110
            accent=from_theme(name,"featuredStickers_addButton",accent_fb)
            role_fg=from_theme(name,"chat_messageTextOut", "#ffffff") if key=="chat_outBubble" else from_theme(name,"windowBackgroundWhiteBlackText","#222222")
            title_fg=from_theme(name,"windowBackgroundWhiteBlackText","#222222")
            bg=from_theme(name,key,fb)
            painter.rounded_rectangle((14,y,width-14,y+102),10,fill=bg)
            painter.text((25,y+6),role,font=small,fill=role_fg)
            for j,kind in enumerate(TYPE):
                top=y+24+j*24
                painter.text((25,top+3),kind,font=small,fill=role_fg)
                painter.text((383,top+2),"Long display name  ·  17:38",font=text,fill=role_fg)
                for i,size in enumerate(SIZES):
                    root=ET.parse(ORIGINALS / ("yumi-"+kind+".svg")).getroot()
                    root.set("width",str(size));root.set("height",str(size))
                    root.set("stroke-linecap","round");root.set("stroke-linejoin","round")
                    plate=badge_tint(rgb("#6850db"),accent,dark)
                    cut=cut_color(plate,title_fg,adaptive)
                    for part in root:
                        attr="stroke" if part.get("stroke") else "fill"
                        color=rgb(part.get(attr))
                        part.set(attr,hexcolor(cut if color==(255,255,255) else badge_tint(color,accent,dark)))
                    ET.ElementTree(root).write(input_path,encoding="utf8")
                    raw=subprocess.run(["inkscape",str(input_path),"--export-type=png","--export-filename=-"],stdout=subprocess.PIPE,stderr=subprocess.PIPE,check=True).stdout
                    tile=Image.open(io.BytesIO(raw)).convert("RGBA")
                    image.paste(tile,(cols[i],top+(24-size)//2),tile)
                    if size==18:image.paste(tile,(599,top+3),tile)
                if kind=="layers":
                    label=f"{contrast(plate,cut):.2f}:1 · {hexcolor(cut)}"
                    painter.text((690,top+4),label,font=small,fill=role_fg)
    image.save(path)

if __name__=="__main__":
    out=sys.argv[1] if len(sys.argv)>1 else "/tmp/yumi-badges.png"
    preview(out,"--adaptive" in sys.argv)
