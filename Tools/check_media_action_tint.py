#!/usr/bin/env python3
"""Exact MediaActionDrawable color setters and RadialProgress2 tint path; synthetic drawables, no media or Android GPU."""
from pathlib import Path
import sys, tempfile, subprocess
p=Path('TMessagesProj/src/main/java/org/telegram/ui/Components/MediaActionDrawable.java');q=p.with_name('RadialProgress2.java');root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[1];s=(root/p).read_text();r=(root/q).read_text()
def cut(t,a,b):
    i=t.index(a);return t[i:t.index(b,i)]
fields=cut(s,'    private ColorFilter colorFilter;','    private final ColorFilter whiteColorFilter')
setter=cut(s,'    public void setColor(int value) {','    public void setBackColor(')
external=cut(s,'    public void setColorFilter(ColorFilter colorFilter) {','    public void setColor(int value) {')
back=cut(s,'    public void setBackColor(int value) {','    public int getColor()')
old_field='    private ColorFilter colorFilter;\n'
old_setter=setter[:setter.index('        // RadialProgress2 may set')]+'        colorFilter = new PorterDuffColorFilter(value, PorterDuff.Mode.MULTIPLY);\n    }\n\n'
if len(sys.argv)>2:
    orig=(Path(sys.argv[2])/p).read_text();assert s.replace(fields,old_field).replace(setter,old_setter)==orig, 'inverse edits differ from exact baseline'
assert setter.count('paint.setColor(value | 0xff000000);')==1 and setter.count('paint2.setColor(value | 0xff000000);')==1 and setter.count('paint3.setColor(value | 0xff000000);')==1 and setter.count('textPaint.setColor(value | 0xff000000);')==1
assert s.count('colorFilter = nextFilter;')==1 and 'previousColorFilter = colorFilter;' in setter
radial=cut(r,'        if (isPressedMini && circleCrossfadeColorKey < 0) {','        if ((drawMiniIcon || circleCrossfadeColorKey >= 0) && miniDrawCanvas != null) {')
over=cut(r,'        if (overlayImageView.hasBitmapImage()) {','        int restore = Integer.MIN_VALUE;')
icons=cut(s,'        if (previousDrawable != null && previousDrawable != nextDrawable) {','        if (previousPath != null && previousPath != nextPath) {')
h=r'''
import java.util.*;
class Check {
 static List<String> trace;static long multiplyAllocations,checks;
 static void event(String s){trace.add(s);}
 static class PorterDuff{enum Mode{MULTIPLY,SRC_IN}}
 static class ColorFilter{final int c;final PorterDuff.Mode m;ColorFilter(int c,PorterDuff.Mode m){this.c=c;this.m=m;}String key(){return c+":"+m;}}
 static class PorterDuffColorFilter extends ColorFilter{PorterDuffColorFilter(int c,PorterDuff.Mode m){super(c,m);if(m==PorterDuff.Mode.MULTIPLY)multiplyAllocations++;}}
 static class Paint{int c;ColorFilter filter;final String id;Paint(String id){this.id=id;}void setColor(int c){this.c=c;event(id+":color:"+c);}void setColorFilter(ColorFilter f){filter=f;event(id+":filter:"+(f==null?"null":f.key()));}void setAlpha(int n){event(id+":alpha:"+n);}}
 static class Drawable{final String id;ColorFilter filter;int alpha;Drawable(String id){this.id=id;}int getIntrinsicWidth(){return 21;}int getIntrinsicHeight(){return 18;}void setColorFilter(ColorFilter f){filter=f;event(id+":filter:"+(f==null?"null":f.key()));}void setAlpha(int n){alpha=n;event(id+":alpha:"+n);}void setBounds(int a,int b,int c,int d){event(id+":bounds:"+a+":"+b+":"+c+":"+d);}void draw(Canvas c){event(id+":draw");}}
 static class Canvas{}
 static class Color{static int red(int v){return v>>>16&255;}static int green(int v){return v>>>8&255;}static int blue(int v){return v&255;}static int alpha(int v){return v>>>24;}static int argb(int a,int r,int g,int b){return a<<24|r<<16|g<<8|b;}}
 static class AndroidUtilities{static int getOffsetColor(int a,int b,float x,float y){return a^b^(int)((x+y)*31);}}
 static class Base {Paint paint=new Paint("paint"),paint2=new Paint("paint2"),paint3=new Paint("paint3"),textPaint=new Paint("text"),backPaint=new Paint("back");Drawable previousDrawable=new Drawable("previous"),nextDrawable=new Drawable("next");int currentIcon,nextIcon,cx=30,cy=-12;float transitionProgress=.35f,previowsDrawableScale=.9f,drawableScale=.85f;
 boolean isCustomFileIcon(int icon){return icon==3;}void drawTintedDrawable(Canvas c,Drawable d,int x,int y,float scale,int alpha){event("custom:"+d.id+":"+x+":"+y+":"+scale+":"+alpha);}
 void setColor(int v){throw new AssertionError();}void setColorFilter(ColorFilter f){throw new AssertionError();}void setBackColor(int v){throw new AssertionError();}void drawIcons(Canvas c){throw new AssertionError();}ColorFilter current(){throw new AssertionError();}
 }
 static class Original extends Base{
 OLD_FIELDS
 OLD_SETTER
 EXTERNAL
 BACK
 ColorFilter current(){return colorFilter;}
 void drawIcons(Canvas canvas){ICONS}
 }
 static class Candidate extends Base{
 FIELDS
 SETTER
 EXTERNAL
 BACK
 ColorFilter current(){return colorFilter;}
 void drawIcons(Canvas canvas){ICONS}
 }
 static class Overlay{boolean active;float currentAlpha;boolean hasBitmapImage(){return active;}float getCurrentAlpha(){return currentAlpha;}void setImageCoords(int x,int y,int w,int h){event("overlay:"+x+":"+y+":"+w+":"+h);}}
 static class Radial {Base miniMediaActionDrawable,mediaActionDrawable;Paint circleMiniPaint=new Paint("circleMini"),circlePaint=new Paint("circle"),overlayPaint=new Paint("overlay");Overlay overlayImageView=new Overlay();boolean isPressedMini,isPressed;int circleCrossfadeColorKey=-1,iconPressedColorKey=-1,circlePressedColorKey=-1,iconColorKey=-1,circleColorKey=-1;int iconPressedColor=0x12345678,circlePressedColor=0x8899abcd,iconColor=0x00abcdef,circleColor=0x7788aabb;int themeSeed;float circleCrossfadeColorProgress=.2f,circleCheckProgress=.5f,wholeAlpha=.7f,overrideAlpha=.6f;int centerX=50,centerY=70,circleRadius=22;boolean drawCircle=true;
 Radial(boolean candidate){miniMediaActionDrawable=candidate?new Candidate():new Original();mediaActionDrawable=candidate?new Candidate():new Original();}
 int getThemedColor(int k){return themeSeed ^ (k*0x1256ad19);}
 void actual(Canvas canvas){RADIAL OVERLAY mediaActionDrawable.drawIcons(canvas);miniMediaActionDrawable.drawIcons(canvas);}
 }
 static void yes(boolean p,String m){checks++;if(!p)throw new AssertionError(m);}
 static void sameFilter(ColorFilter a,ColorFilter b){yes((a==null&&b==null)||(a!=null&&b!=null&&a.key().equals(b.key())),"tint value parity");}
 static void inputs(Radial t, int i, int theme, int flags, int color, float alpha){t.isPressed=(flags&1)!=0;t.isPressedMini=(flags&2)!=0;t.circleCrossfadeColorKey=(flags&4)!=0?3:-1;t.iconPressedColorKey=(flags&8)!=0?4:-1;t.circlePressedColorKey=(flags&16)!=0?5:-1;t.iconColorKey=(flags&32)!=0?6:-1;t.circleColorKey=(flags&64)!=0?7:-1;t.themeSeed=theme;t.iconColor=color;t.overlayImageView.active=(flags&128)!=0;t.overlayImageView.currentAlpha=alpha;t.mediaActionDrawable.currentIcon=i%4;t.mediaActionDrawable.nextIcon=(i+1)%4;t.miniMediaActionDrawable.currentIcon=(i+2)%4;t.miniMediaActionDrawable.nextIcon=i%4;}
 static List<String> frame(Radial r){trace=new ArrayList<>();r.actual(new Canvas());return trace;}
 static void verify(){Random r=new Random(6281);Radial a=new Radial(false),b=new Radial(true);int theme=0,flags=0,color=0;float alpha=0;long old=0,opt=0;
 for(int i=0;i<12000;i++){if(i%9==0){theme=r.nextInt();flags=r.nextInt(256);color=r.nextInt();alpha=r.nextInt(9)/8f;}inputs(a,i,theme,flags,color,alpha);inputs(b,i,theme,flags,color,alpha);if(i%13==0){trace=new ArrayList<>();ColorFilter ex=new ColorFilter(r.nextInt(),PorterDuff.Mode.SRC_IN);a.mediaActionDrawable.setColorFilter(ex);b.mediaActionDrawable.setColorFilter(ex);a.mediaActionDrawable.paint.setColor(123);b.mediaActionDrawable.paint.setColor(123);a.mediaActionDrawable.paint2.setAlpha(19);b.mediaActionDrawable.paint2.setAlpha(19);}
 long p=multiplyAllocations;List<String>x=frame(a);old+=multiplyAllocations-p;p=multiplyAllocations;List<String>y=frame(b);opt+=multiplyAllocations-p;yes(x.equals(y),"actual radial/icon draw sequence");sameFilter(a.mediaActionDrawable.current(),b.mediaActionDrawable.current());sameFilter(a.miniMediaActionDrawable.current(),b.miniMediaActionDrawable.current());sameFilter(a.mediaActionDrawable.paint.filter,b.mediaActionDrawable.paint.filter);yes(a.mediaActionDrawable.paint.c==b.mediaActionDrawable.paint.c,"external paint rewrite");}
 System.out.printf(Locale.ROOT,"12000 theme/pressed/crossfade/overlay/external paint draws, filters %,d -> %,d%n",old,opt);
 Candidate c=new Candidate();trace=new ArrayList<>();c.setColor(0x00123456);ColorFilter f=c.current();c.setColor(0x80123456);ColorFilter g=c.current();yes(f!=g&&f.c==0x00123456&&g.c==0x80123456,"raw ARGB not opaque collapsed");c.setColor(0x00123456);yes(c.current()==f,"previous hit");c.setColor(0x7f123456);ColorFilter h=c.current();yes(h!=f&&h!=g,"third allocated");c.setColor(0x00123456);yes(c.current()==f,"recent retained");c.setColor(0x80123456);yes(c.current()!=g,"old third evicted");yes(f.c==0x00123456,"outer captured filter unchanged after later setters");
 for(boolean overlay:new boolean[]{false,true}){Radial u=new Radial(true);inputs(u,0,0,overlay?128:0,0x88123456,.5f);frame(u);long p=multiplyAllocations;for(int i=0;i<3000;i++)frame(u);yes(multiplyAllocations==p,"stable visible progress no new filter");System.out.printf("stable overlay=%s: %d targeted filter objects/draw -> 0 after warm-up%n",overlay,overlay?3:2);}
 System.out.printf("PASS %,d exact trace/value/cache bound/alpha/external paint/reentry checks%n",checks);
 }
 public static void main(String[] a){verify();}
}
'''.replace('OLD_FIELDS',old_field).replace('OLD_SETTER',old_setter).replace('EXTERNAL',external).replace('BACK',back).replace('FIELDS',fields).replace('SETTER',setter).replace('ICONS',icons).replace('RADIAL',radial).replace('OVERLAY',over)
with tempfile.TemporaryDirectory() as t:
    f=Path(t)/'Check.java';f.write_text(h)
    subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-d',t,str(f)],check=True)
    subprocess.run(['java','-cp',t,'Check'],check=True)
