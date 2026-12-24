#!/usr/bin/env python3
"""Exercise actual gift layer clipping + DOWN spin acquisition; no Android GPU or account."""
from pathlib import Path
import subprocess,sys,tempfile,re
root=Path(__file__).resolve().parents[2]
path=Path(sys.argv[1]) if len(sys.argv)>1 else root/'TMessagesProj/src/main/java/org/telegram/ui/Stars/ProfileGiftsView.java'
p=path.read_text()
def method(sig):
 a=p.find(sig)
 if a<0:return ''
 b=p.index('{',a)+1
 depth=1
 while depth:
  depth+=(p[b]=='{')-(p[b]=='}');b+=1
 return p[a:b]
sigs=['private void drawGiftLayer(', 'private boolean isGiftBodyInClip(', 'private boolean hasRenderedLiveOrbitGift(']
methods='\n'.join(method(s) for s in sigs)
acquire=re.search(r'spinGesture = pressedGift == null[^;]+;',method('public boolean onTouchEvent('))
assert acquire
assert 'gift.frameDrawn = false;' in method('private void prepareGiftFrames(')
source=r'''
import java.util.*;
@interface NonNull{}
class SpinScopeCheck {
 static class RectF {
  float l,t,r,b;
  void set(float a,float c,float d,float e){l=a;t=c;r=d;b=e;}
  void setEmpty(){set(0,0,0,0);}
  boolean isEmpty(){return l>=r||t>=b;}
  float centerX(){return (r+l)*.5f;}float centerY(){return (b+t)*.5f;}
  float width(){return r-l;}float height(){return b-t;}
 }
 static class Canvas{
  int saves,restores;float x1,y1,x2,y2;
  int save(){return ++saves;}
  void clipRect(float a,float b,float c,float d){x1=a;y1=b;x2=c;y2=d;}
  void restoreToCount(int c){if(c!=saves)throw new AssertionError("canvas restore");restores++;}
 }
 static class Gift{
  boolean frameValid=true,frameDrawn,frameFront=true,frameBodyVisible,leaving;
  int frameFrontDrawOrder;
  float frameX,frameY,frameScale=1,stretchX=1,stretchY=1,frameRotation,frameAlpha=1,frameNight,frameDepth;
  final RectF bounds=new RectF();
  Gift(float x,float y,boolean front){frameX=x;frameY=y;frameFront=front;}
  void draw(Canvas c,float x,float y,float scale,float sx,float sy,float r,float alpha,float ga,float n){
    if(alpha<=0){bounds.setEmpty();return;}
    bounds.set(x-27*scale*sx,y-27*scale*sy,x+27*scale*sx,y+27*scale*sy);
  }
 }
 static class Event {float y;Event(float y){this.y=y;}float getY(){return y;}}
 final ArrayList<Gift> gifts=new ArrayList<>();
 int width=320,height=220;float expandY=180,spinAreaBottom=150;
 int getWidth(){return width;}int getHeight(){return height;}
 METHODS
 boolean acquire(Event event,Gift pressedGift){
  boolean spinGesture;
  ACQUIRE
  return spinGesture;
 }
 void render(Gift g){gifts.clear();gifts.add(g);Canvas c=new Canvas();drawGiftLayer(c,false);drawGiftLayer(c,true);req(c.restores==2,"balanced canvas save");}
 static void req(boolean b,String why){if(!b)throw new AssertionError(why);}
 public static void main(String[]args){
  SpinScopeCheck v=new SpinScopeCheck();Gift departing=new Gift(100,100,true);departing.leaving=true;v.render(departing);
  req(!v.acquire(new Event(100),null),"leaving-only visible body must not acquire a header spin");
  int count=1;
  for(int w:new int[]{240,320,402,874})for(int h:new int[]{130,250,402})for(float exp:new float[]{0,100,190,500})for(boolean front:new boolean[]{false,true}){
   v.width=w;v.height=h;v.expandY=exp;float clip=Math.min(h,exp);
   for(int location=0;location<6;location++)for(int mask=0;mask<16;mask++){
    float x=w*.5f,y=clip*.5f;
    boolean visible=clip>0;
    switch(location){
      case 1:x=-40;visible=false;break;
      case 2:x=-10;break;
      case 3:y=clip+40;visible=false;break;
      case 4:y=clip+10;break;
      case 5:x=w+40;visible=false;break;
    }
    Gift g=new Gift(x,y,front);
    g.leaving=(mask&1)!=0;g.frameValid=(mask&2)==0;
    g.frameAlpha=(mask&4)==0?1:.005f;g.frameScale=(mask&8)==0?1:0;
    v.render(g);
    boolean expected=visible&&mask==0;
    req(v.acquire(new Event(100),null)==expected,"clip/live/rendered frame "+location+" mask "+mask);
    if(!front)req(g.bounds.isEmpty(),"back touch bounds stay cleared");
    req(!v.acquire(new Event(-1),null)&&!v.acquire(new Event(151),null),"same spin area");
    req(!v.acquire(new Event(100),g),"direct tap not replaced");
    count++;
   }
  }
  System.out.println("PASS "+count+" actual extracted gift-layer/clip/spin acquisition cases");
 }
}
'''.replace('METHODS',methods).replace('ACQUIRE',acquire.group())
with tempfile.TemporaryDirectory() as tmp:
 f=Path(tmp)/'SpinScopeCheck.java';f.write_text(source)
 subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-d',tmp,str(f)],check=True)
 subprocess.run(['java','-cp',tmp,'SpinScopeCheck'],check=True)
