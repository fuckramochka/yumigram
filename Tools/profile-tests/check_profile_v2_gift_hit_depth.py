#!/usr/bin/env python3
"""Compare actual frame painting and gift hit depth at overlapping synthetic drops."""
from pathlib import Path
import os,subprocess,sys,tempfile
root=Path(__file__).resolve().parents[2]
source=Path(sys.argv[1]) if len(sys.argv)>1 else root/'TMessagesProj/src/main/java/org/telegram/ui/Stars/ProfileGiftsView.java'
p=source.read_text()
def block(sig):
    if sig not in p:return ''
    start=p.index(sig)
    i=p.index('{',start)+1
    d=1
    while d:
        d+=(p[i]=='{')-(p[i]=='}');i+=1
    return p[start:i]
draw=block('private void drawGiftLayer(@NonNull Canvas canvas, boolean front)')
hit=block('public Gift getGiftUnder(float x, float y)')
helper=block('private boolean isGiftBodyInClip(RectF bounds)')
assert draw and hit
code=r'''
import java.util.*;
class Check{
 @interface NonNull{}
 static class RectF{
  float l,t,r,b;
  float centerX(){return (l+r)*.5f;}float centerY(){return (t+b)*.5f;}
  float width(){return r-l;}float height(){return b-t;}
  boolean isEmpty(){return l>=r||t>=b;}
  void set(float l,float t,float r,float b){this.l=l;this.t=t;this.r=r;this.b=b;}
  void setEmpty(){set(0,0,0,0);}
 }
 static class Canvas{
  ArrayList<Gift> drawn=new ArrayList<>();
  int save(){return 1;}void clipRect(float l,float t,float r,float b){}void restoreToCount(int n){}
 }
 static class Gift{
  boolean frameFront=true,frameValid=true,frameDrawn,frameBodyVisible,leaving;
  float presence=1,frameAlpha=1,frameScale=1,stretchX=1,stretchY=1,frameRotation=0,frameNight=0;
  float frameDepth,frameX,frameY;
  int frameFrontDrawOrder;
  RectF bounds=new RectF();
  Gift(float depth,float x,float y){frameDepth=depth;frameX=x;frameY=y;frameFront=depth>=0;}
  void draw(Canvas c,float x,float y,float scale,float sx,float sy,float rotation,float alpha,float gradient,float night){
     bounds.set(x-20,y-20,x+20,y+20);c.drawn.add(this);
  }
 }
 ArrayList<Gift> gifts=new ArrayList<>();
 int width=320,height=320;
 float expandY=200;
 int getWidth(){return width;}int getHeight(){return height;}
 boolean isProfileGiftOwnerCurrent(){return true;}
 DRAW
 HELPER
 HIT
 static void req(boolean b,String why){if(!b)throw new AssertionError(why);}
 void set(Gift...v){gifts.clear();gifts.addAll(Arrays.asList(v));}
 Canvas paint(){for(Gift g:gifts)g.frameDrawn=false;Canvas c=new Canvas();drawGiftLayer(c,false);drawGiftLayer(c,true);return c;}
 void expect(float x,float y,Gift want,String why){
    Canvas c=paint();
    // Independently find the last visibly drawn eligible ellipse at this sample.
    Gift top=null;
    for(Gift g:c.drawn){
      if(!g.frameFront||!g.frameValid||!g.frameDrawn||g.leaving||g.presence<=.5f||g.frameAlpha<=.01f||g.bounds.isEmpty())continue;
      if(Math.hypot(x-g.frameX,y-g.frameY)<=22f)top=g;
    }
    req(top==want,"test setup expected painting order: "+why);
    req(getGiftUnder(x,y)==top,"touch must match visually topmost eligible gift: "+why);
 }
 public static void main(String[] args){
    Check c=new Check();Gift a=new Gift(50,160,80),b=new Gift(50,160,80);
    c.set(a,b);c.expect(160,80,b,"equal-depth later draw top"); // baseline returns a
    int n=1;
    for(int w:new int[]{240,320,360,402,874})for(boolean reversed:new boolean[]{false,true})
    for(float d1:new float[]{-30,0,10,50,500})for(float d2:new float[]{-30,0,10,50,500})
    for(int mode=0;mode<5;mode++){
      c.width=w;float x=w*.5f,y=80;
      a=new Gift(d1,x,y);b=new Gift(d2,x,y);
      if(reversed)c.set(b,a);else c.set(a,b);
      if(mode==1)b.frameValid=false;
      if(mode==2)b.frameAlpha=.01f;
      if(mode==3)b.leaving=true;
      if(mode==4)b.frameX=x+90;
      Gift want=null;
      boolean ea=d1>=0,eb=d2>=0&&mode==0;
      if(ea&&eb)want=d1>d2?a:d2>d1?b:reversed?a:b;
      else if(ea)want=a;
      else if(eb)want=b;
      c.expect(x,y,want,"depth/order/visibility/moved gift");n++;
    }
    // Same gifts may cross depth between frames; the hit must follow draw ordering.
    a=new Gift(1,100,80);b=new Gift(2,100,80);c.set(a,b);
    c.expect(100,80,b,"before crossover");
    a.frameDepth=2;c.expect(100,80,b,"exact crossover tie");
    a.frameDepth=3;c.expect(100,80,a,"after crossover");
    a.frameDepth=-3;a.frameFront=false;c.expect(100,80,b,"back crossover no new back-layer taps");
    n+=4;
    // R17 update reuses the live Gift objects, so the list can reorder without
    // changing last-drawn bounds, depths or frameDrawn until a new frame.
    for(int w:new int[]{240,320,402,874})for(boolean rev:new boolean[]{false,true})
    for(float ad:new float[]{0,25,500})for(float bd:new float[]{0,25,500}){
      c.width=w;float x=w*.5f;
      a=new Gift(ad,x,80);b=new Gift(bd,x,80);
      if(rev)c.set(b,a);else c.set(a,b);
      Canvas last=c.paint();Gift prior=last.drawn.get(last.drawn.size()-1);
      req(c.getGiftUnder(x,80)==prior,"initial painted tie/unequal");
      if(rev)c.set(a,b);else c.set(b,a); // no repaint
      req(c.getGiftUnder(x,80)==prior,"pin reorder must not replace last painted top before render");
      Canvas next=c.paint();Gift current=next.drawn.get(next.drawn.size()-1);
      req(c.getGiftUnder(x,80)==current,"next paint updates same-depth rank");
      req(c.getGiftUnder(x,80)==(ad>bd?a:bd>ad?b:rev?b:a),"new paint order remains depth-first");
      current.frameDrawn=false;
      req(c.getGiftUnder(x,80)==(current==a?b:a),"rank cannot bypass frameDrawn invalidation");
      n+=5;
    }
    System.out.println("PASS: "+n+" actual draw/hit overlapping depth cases");
 }
}
'''.replace('DRAW',draw).replace('HELPER',helper).replace('HIT',hit)
with tempfile.TemporaryDirectory() as d:
    j=Path(d)/'Check.java';j.write_text(code)
    subprocess.run([os.environ.get('JAVAC','javac'),'-d',d,str(j)],check=True)
    subprocess.run(['java','-cp',d,'Check'],check=True)
