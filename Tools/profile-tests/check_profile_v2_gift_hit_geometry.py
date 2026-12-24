#!/usr/bin/env python3
"""Exercise actual gift touch selection against synthetic frame geometry, no account or media."""
from pathlib import Path
import os, subprocess, sys, tempfile
root = Path(__file__).resolve().parents[2]
source = Path(sys.argv[1]) if len(sys.argv)>1 else root/'TMessagesProj/src/main/java/org/telegram/ui/Stars/ProfileGiftsView.java'
p=source.read_text()
start=p.index('public Gift getGiftUnder(float x, float y)')
i=p.index('{',start)+1
depth=1
while depth:
    depth+=(p[i]=='{')-(p[i]=='}'); i+=1
method=p[start:i]
code=r'''
import java.util.*;
class Check {
 static class RectF {
  float l,t,r,b;
  RectF(float l,float t,float r,float b){this.l=l;this.t=t;this.r=r;this.b=b;}
  float centerX(){return (l+r)*.5f;} float centerY(){return (t+b)*.5f;}
  float width(){return r-l;} float height(){return b-t;}
  boolean isEmpty(){return l>=r || t>=b;}
 }
 static class Gift {
  boolean leaving,frameFront=true,frameValid=true,frameDrawn=true;
  float presence=1,frameAlpha=1,frameDepth=1;
  int frameFrontDrawOrder;
  RectF bounds;
  Gift(float x,float y,float rx,float ry){bounds=new RectF(x-rx,y-ry,x+rx,y+ry);}
 }
 ArrayList<Gift> gifts=new ArrayList<>();
 float expandY=250;
 int width=320,height=320;
 int getWidth(){return width;} int getHeight(){return height;}
 boolean isProfileGiftOwnerCurrent(){return true;} // geometry-only; owner retirement separate
 METHOD
 static void req(boolean ok,String why){if(!ok)throw new AssertionError(why);}
 void set(Gift...v){gifts.clear();gifts.addAll(Arrays.asList(v));}
 public static void main(String[] args){
   Check c=new Check();
   Gift g=new Gift(0,0,0,0);c.set(g);
   req(c.getGiftUnder(.25f,.25f)==null,"empty prepared bounds must not acquire origin touch");
   int n=1;
   for(int w:new int[]{240,320,360,402,874}) for(int h:new int[]{120,220,402})
   for(float exp:new float[]{0,100,250,500}) for(boolean rtl:new boolean[]{false,true}){
     c.width=w;c.height=h;c.expandY=exp;float H=Math.min(h,exp);
     Gift visible=new Gift(w*.5f,Math.max(0,H*.5f),20,15);c.set(visible);
     req((c.getGiftUnder(w*.5f,H*.5f)==visible)==(H>0),"valid visible center");
     req(c.getGiftUnder(-.1f,H*.5f)==null&&c.getGiftUnder(w,H*.5f)==null,"horizontal clip");
     req(c.getGiftUnder(w*.5f,H)==null&&c.getGiftUnder(w*.5f,-.1f)==null,"vertical clip");
     if(H>40){
       for(int mask=0;mask<64;mask++){
         Gift probe=new Gift(w*.5f,H*.5f,20,15);
         probe.leaving=(mask&1)!=0;probe.frameFront=(mask&2)==0;
         probe.frameValid=(mask&4)==0;probe.frameDrawn=(mask&8)==0;
         probe.frameAlpha=(mask&16)==0?1:.01f;probe.presence=(mask&32)==0?1:.5f;
         c.set(probe);req((c.getGiftUnder(w*.5f,H*.5f)==probe)==(mask==0),"frame eligibility");n++;
       }
       float edge=rtl?w:0, sign=rtl?-1:1;
       Gift partial=new Gift(edge-sign*10,H*.5f,20,15);c.set(partial);
       req(c.getGiftUnder(edge+sign*.5f,H*.5f)==partial,"partially clipped visible ring remains tappable");
       Gift fully=new Gift(edge-sign*21,H*.5f,20,15);c.set(fully);
       req(c.getGiftUnder(edge+sign*.5f,H*.5f)==null,"fully offscreen ring enlarged hit must not steal touch");
       Gift diag=new Gift(edge-sign*16,-12,20,15);c.set(diag);
       req(c.getGiftUnder(edge+sign*.1f,.1f)==null,"ellipse misses viewport corner despite bounds intersection");
       Gift first=new Gift(w*.5f,H*.5f,20,15),second=new Gift(w*.5f,H*.5f,20,15);
       second.frameDepth=2;c.set(first,second);
       req(c.getGiftUnder(w*.5f,H*.5f)==second,"frontmost depth wins");
       second.frameDrawn=false;req(c.getGiftUnder(w*.5f,H*.5f)==first,"hidden nearer ring cannot steal tap");
       c.set(first);
       req(c.getGiftUnder(w*.5f+21,H*.5f)==first,"native enlarged visible hit");
       first.bounds=new RectF(w*.25f-20,H*.5f-15,w*.25f+20,H*.5f+15);
       req(c.getGiftUnder(w*.5f,H*.5f)==null&&c.getGiftUnder(w*.25f,H*.5f)==first,"current moved bounds only");n+=7;
     }
     n+=3;
   }
   System.out.println("PASS: "+n+" gift hit geometry cases");
 }
}
'''.replace('METHOD',method)
with tempfile.TemporaryDirectory() as d:
    j=Path(d)/'Check.java'; j.write_text(code)
    subprocess.run([os.environ.get('JAVAC','javac'),'-d',d,str(j)],check=True)
    subprocess.run(['java','-cp',d,'Check'],check=True)
