#!/usr/bin/env python3
"""Actual gift drag ACTION_MOVE and release projection tested with synthetic pointers."""
from pathlib import Path
import os, subprocess, sys, tempfile
root=Path(__file__).resolve().parents[2]
source=Path(sys.argv[1]) if len(sys.argv)>1 else root/'TMessagesProj/src/main/java/org/telegram/ui/Stars/ProfileGiftsView.java'
p=source.read_text()
def block(sig, offset=0):
    start=p.index(sig,offset)
    i=p.index('{',start)+1
    dep=1
    while dep:
        dep+=(p[i]=='{')-(p[i]=='}');i+=1
    return p[start:i]
move=block('if (gestureDragged) {',p.index('action == MotionEvent.ACTION_MOVE && gestureOwned && pressedGift != null'))
soft=block('private float softenDragAxis(float value, float minimum, float maximum)')
release=block('private void alignGiftToFrontOrbit(Gift gift)')
code=r'''
class Check {
 static class Gift {
   float stretchX,stretchY,dragOffsetX,dragOffsetY,dragX,dragY,velocityX,velocityY;
   float orbitCenterX=160,orbitCenterY=160,orbitRadius=138,orbitRoll=-.1745329f,orbitTilt=.4537856f;
   float orbitOffset,frameOrbitAngle=.6f,frameOrbitSpeed=.35f,offsetX,offsetY,orbitSpeed,offsetVelocityX,offsetVelocityY;
 }
 static class Event{long time;Event(long t){time=t;}long getEventTime(){return time;}}
 Gift pressedGift=new Gift();
 boolean gestureDragged=true;
 float downX,downY,lastX,lastY;
 long lastTouchTime;
 int width=320,height=420;
 float density=1;
 int getWidth(){return width;}int getHeight(){return height;}
 int dp(float n){return (int)Math.ceil(density*n);}
 void invalidate(){}
 SOFT
 RELEASE
 void move(float x,float y,Event event){MOVE}
 static void req(boolean b,String s){if(!b)throw new AssertionError(s);}
 static void close(float a,float b,String s){req(Float.isFinite(a)&&Math.abs(a-b)<=Math.max(.015f,Math.abs(b)*.0001f),s+" got="+a+" want="+b);}
 void seed(float x,float y,float offx,float offy,long t){
    pressedGift=new Gift(); lastX=downX=x; lastY=downY=y; lastTouchTime=t;
    pressedGift.dragOffsetX=offx;pressedGift.dragOffsetY=offy;
    pressedGift.orbitCenterX=width*.5f;pressedGift.orbitCenterY=height*.5f;
    pressedGift.orbitRadius=dp(138);
 }
 void verify(float x,float y,long t){
    float dt=Math.max(.001f,(t-lastTouchTime)/1000f), prevX=lastX,prevY=lastY;
    float ex=(x-prevX)/dt,ey=(y-prevY)/dt;
    Gift g=pressedGift; float edge=dp(27)*.45f;
    float softX=softenDragAxis(x+g.dragOffsetX,edge,width-edge);
    float softY=softenDragAxis(y+g.dragOffsetY,edge,height-edge);
    move(x,y,new Event(t));
    close(g.velocityX,ex,"velocityX must be raw finger coordinate delta");
    close(g.velocityY,ey,"velocityY must be raw finger coordinate delta");
    close(g.dragX,softX,"soft x target preserved");close(g.dragY,softY,"soft y target preserved");
    close(lastX,x,"last pointer position");close(lastY,y,"last pointer position");
    req(lastTouchTime==t,"last sample timestamp");
 }
 public static void main(String[] args){
    Check c=new Check();
    c.seed(500,560,5,-8,1000);
    c.verify(500,560,1016); // pre-fix falsely reports a large negative velocity at both edges
    c.alignGiftToFrontOrbit(c.pressedGift);
    close(c.pressedGift.orbitSpeed+c.pressedGift.frameOrbitSpeed,0,"no spurious ring speed on stationary release");
    close(c.pressedGift.offsetVelocityX,0,"no spurious offset velocityX");
    close(c.pressedGift.offsetVelocityY,0,"no spurious offset velocityY");
    int n=1;
    for(int w:new int[]{240,320,402,874})for(int h:new int[]{200,420,900})
    for(float density:new float[]{1,1.5f,2,3,4})for(float offset:new float[]{-80,-10,0,12,65})
    for(long dt:new long[]{0,1,16,100,1000,2000})for(int mode=0;mode<5;mode++){
      c.width=w;c.height=h;c.density=density;
      float x=mode==0?-80:mode==1?w+90:mode==2?w*.5f:mode==3?w+20:-30;
      float y=mode==0?-100:mode==1?h+100:mode==2?h*.5f:mode==3?h*.5f:h+20;
      c.seed(x,y,offset,-offset,1000);
      float mx=mode==3?-9:mode==4?13:0, my=mode==3?11:mode==4?-7:0;
      c.verify(x+mx,y+my,1000+dt);
      Gift g=c.pressedGift;
      float vx=g.velocityX,vy=g.velocityY;
      c.alignGiftToFrontOrbit(g);
      req(Float.isFinite(g.orbitSpeed)&&Float.isFinite(g.offsetVelocityX)&&Float.isFinite(g.offsetVelocityY),"release finite");
      req(Math.abs(g.orbitSpeed+g.frameOrbitSpeed)<=8.0001f,"ring velocity cap");
      req(Math.hypot(g.offsetVelocityX,g.offsetVelocityY)<=c.dp(1500)+.1f,"radial speed cap");
      if(mx==0&&my==0){
         close(g.orbitSpeed+g.frameOrbitSpeed,0,"stationary release angular");
         close(g.offsetVelocityX,0,"stationary release radial X");
         close(g.offsetVelocityY,0,"stationary release radial Y");
      } else{
         // Unchanged native projection: raw finger velocity gives a legitimate,
         // bounded launch; nonzero motion cannot simply be discarded.
         req(Math.hypot(vx,vy)>0,"raw motion retained");
         req(Math.abs(g.orbitSpeed+g.frameOrbitSpeed)>1e-5f||Math.hypot(g.offsetVelocityX,g.offsetVelocityY)>1e-4f,"real release retained");
      }
      n++;
    }
    System.out.println("PASS: "+n+" drag/release velocity cases");
 }
}
'''.replace('SOFT',soft).replace('RELEASE',release).replace('MOVE',move)
with tempfile.TemporaryDirectory() as d:
    j=Path(d)/'Check.java';j.write_text(code)
    subprocess.run([os.environ.get('JAVAC','javac'),'-d',d,str(j)],check=True)
    subprocess.run(['java','-cp',d,'Check'],check=True)
