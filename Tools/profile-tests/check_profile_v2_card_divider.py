#!/usr/bin/env python3
"""Source-bound V2 0.66dp filled separator, exact real helper + synthetic Canvas/Paint.
Actual Android raster test is separate and must be selected on a real offline APK.
"""
from pathlib import Path
import os, subprocess, tempfile, sys
root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[2]
cells=root/'TMessagesProj/src/main/java/org/telegram/ui/Cells'
helper=cells/'ProfileV2CardDivider.java'
s=helper.read_text()
assert 'ownedPaint.set(ink);' in s and 'ownedPaint.setStyle(Paint.Style.FILL);' in s
assert 'canvas.drawRect(start, top(height, density), end, height, ownedPaint);' in s
for name in ('TextDetailCell.java','AboutLinkCell.java','ProfileV2ActionCell.java'):
    source=(cells/name).read_text()
    assert source.count('ProfileV2CardDivider.draw(')==1, name
    assert 'getPaint(Theme.key_paint_divider)' in source and 'Theme.dividerPaint' in source, name
    # The original need-divider rules and insets are retained, including the
    # specialized icon offset for action rows.
    if name=='TextDetailCell.java':
        assert 'if (needDivider) {' in source and 'if (profileV2Layout) {\n                ProfileV2CardDivider.draw(' in source
        assert 'canvas.drawLine(LocaleController.isRTL ? 0 : dp(20), getMeasuredHeight() - 1,' in source
        assert 'dp(16), getMeasuredWidth() - dp(16), getMeasuredHeight()' in source
    elif name=='AboutLinkCell.java':
        assert 'if (profileV2Divider) {' in source and 'dp(16), getWidth() - dp(16), getHeight()' in source
    else:
        assert 'if (!profileDivider) return;' in source
        assert 'start, end, getMeasuredHeight()' in source
paint='''package android.graphics;
public class Paint {
 public enum Style {FILL,STROKE};
 public int color; public float stroke; public Style style; public boolean aa; public Object filter;
 public void set(Paint other){color=other.color;stroke=other.stroke;style=other.style;aa=other.aa;filter=other.filter;}
 public void setStyle(Style s){style=s;} public void setAntiAlias(boolean b){aa=b;}
}
'''
canvas='''package android.graphics;
public class Canvas {
 public int count; public float x,y,r,b; public Paint paint;
 public void drawRect(float x,float y,float r,float b,Paint p){count++;this.x=x;this.y=y;this.r=r;this.b=b;paint=p;}
}
'''
checks='''package org.telegram.ui.Cells;
import android.graphics.*;
class Check {
 static int n;
 static void yes(boolean b){n++;if(!b)throw new AssertionError();}
 public static void main(String[] args){
  Paint ink=new Paint();ink.style=Paint.Style.STROKE;ink.stroke=1;ink.color=0x66ffffff;ink.filter=new Object();
  Paint owned=new Paint();Canvas canvas=new Canvas();
  for(float density:new float[]{.75f,1f,1.5f,2f,2.625f,3f,3.5f,4f})
   for(int height=0;height<120;height+=3)
    for(int width=0;width<420;width+=7){
     int start=(int)Math.ceil(16*density),end=width-start,before=canvas.count;
     ProfileV2CardDivider.draw(canvas,owned,ink,start,end,height,density);
     if(end<=start||height<=0){yes(canvas.count==before);continue;}
     yes(canvas.count==before+1);yes(canvas.paint==owned && owned!=ink);
     yes(Math.abs(canvas.y-Math.max(0f,height-.66f*density))<.0001f);
     yes(canvas.x==start&&canvas.r==end&&canvas.b==height);
     yes(owned.color==ink.color&&owned.filter==ink.filter&&owned.style==Paint.Style.FILL&&owned.aa);
     yes(ink.style==Paint.Style.STROKE&&ink.stroke==1&&!ink.aa&&ink.color==0x66ffffff);
    }
  int before=canvas.count;
  ProfileV2CardDivider.draw(canvas,owned,ink,0,10,10,Float.NaN);
  ProfileV2CardDivider.draw(canvas,owned,ink,0,10,10,0f);
  yes(canvas.count==before);
  // A changed source theme colour is copied each draw, no stale holder paint.
  ink.color=0xff741638;ProfileV2CardDivider.draw(canvas,owned,ink,3,20,12,3f);
  yes(owned.color==0xff741638&&ink.style==Paint.Style.STROKE);
  System.out.println(n+" actual V2 divider bounds/height/ink/legacy/degenerate checks passed");
 }
}
'''
with tempfile.TemporaryDirectory() as td:
    tmp=Path(td); (tmp/'Paint.java').write_text(paint); (tmp/'Canvas.java').write_text(canvas); (tmp/'Check.java').write_text(checks)
    subprocess.run([os.environ.get('JAVAC','javac'),'-d',td,str(tmp/'Paint.java'),str(tmp/'Canvas.java'),str(helper),str(tmp/'Check.java')],check=True)
    subprocess.run(['java','-cp',td,'org.telegram.ui.Cells.Check'],check=True)
