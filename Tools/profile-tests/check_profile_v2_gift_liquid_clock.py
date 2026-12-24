#!/usr/bin/env python3
"""Run actual extracted ProfileGiftsView liquid tracker with a synthetic uptime.
No Android renderer, real profile, media or network. Exercises geometry samples
that receive no positive physics step, long gaps and uninterrupted 60/90/120 Hz.
"""
import os
from pathlib import Path
import sys
import tempfile
import subprocess

root = Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[2]
path = root/'TMessagesProj/src/main/java/org/telegram/ui/Stars/ProfileGiftsView.java'
text=path.read_text()
start=text.index('private void stepProfileGiftLiquidPull(')
end=text.index('{',start)+1
nesting=1
while nesting:
    nesting += (text[end]=='{')-(text[end]=='}')
    end+=1
method=text[start:end]
assert "stepProfileGiftLiquidPull(cx, cy, dropRadius, frameHomeX, frameHomeY, dragging || this == pressedGift)" in text
harness = r"""
class Check {
    static class SystemClock {static long now; static long uptimeMillis(){return now;}}
    static float dp(float x){return x;}
    long liquidMotionTime;
    float liquidLastX, liquidLastY, liquidVelocityX, liquidVelocityY;
    float liquidPullX, liquidPullY, liquidPullVelocityX, liquidPullVelocityY;
    METHOD
    void frame(long t,float x,float y,float radius) {
        SystemClock.now=t;stepProfileGiftLiquidPull(x,y,radius,x,y,false);
    }
    static boolean near(float a,float b) {
      return Math.abs(a-b)<=Math.max(.0001f,Math.abs(b)*.00002f);
    }
    static int tests,failed;
    static void expect(boolean pass,String msg) {
        tests++; if(!pass){failed++;System.err.println("FAIL: "+msg);}
    }
    static boolean still(Check c){
        return near(c.liquidVelocityX,0f)&&near(c.liquidVelocityY,0f)
          &&near(c.liquidPullX,0f)&&near(c.liquidPullY,0f)
          &&near(c.liquidPullVelocityX,0f)&&near(c.liquidPullVelocityY,0f);
    }
    public static void main(String[] args) {
      for(int hz:new int[]{60,90,120}) {
        int step=(int)Math.round(1000.0/hz);
        for(float displacement:new float[]{-240f,100f,360f}) {
          Check duplicate=new Check();
          duplicate.frame(1000,0,0,27);
          duplicate.frame(1000,displacement,-displacement/2,27);
          expect(near(duplicate.liquidLastX,displacement)
              &&near(duplicate.liquidLastY,-displacement/2),"duplicate-uptime geometry rebased @"+hz);
          duplicate.frame(1000+step,displacement,-displacement/2,27);
          expect(still(duplicate),"duplicate-uptime layout jump produces no fake pull @"+hz);
          for(int i=2;i<10;i++)duplicate.frame(1000+step*i,displacement,-displacement/2,27);
          expect(still(duplicate),"stationary follow-up frames stay calm @"+hz);

          Check tiny=new Check();
          tiny.frame(1000,0,0,0);
          tiny.frame(1000+step,displacement/2,-displacement/4,.5f);
          tiny.frame(1000+step*2,displacement,-displacement/2,1f);
          expect(near(tiny.liquidLastX,displacement)&&near(tiny.liquidLastY,-displacement/2),
              "zero/tiny radius samples rebase position @"+hz);
          tiny.frame(1000+step*3,displacement,-displacement/2,27);
          expect(still(tiny),"fresh present gift has no artificial hidden-radius fling @"+hz);
        }

        // Ordinary motion is unchanged for intervals below the integrator cap.
        // Compare real state against the existing first-order velocity smoothing
        // and spring, iterated on the same elapsed intervals as the samples.
        Check positive = new Check();
        positive.frame(1000,0f,0f,27);
        float vX=0,vY=0,pX=0,pY=0,pvX=0,pvY=0;
        long previous=1000;
        float lastX=0,lastY=0;
        for(int i=1;i<=hz;i++) {
          long now=1000+Math.round(i*1000.0/hz);
          float x=(now-1000)*.3f,y=-(now-1000)*.17f;
          float dt=(now-previous)/1000f;
          float k=1f-(float)Math.exp(-dt/.05f);
          vX+=((x-lastX)/dt-vX)*k;vY+=((y-lastY)/dt-vY)*k;
          pvX+=(170f*(-vX*.03f-pX)-9f*pvX)*dt;pvY+=(170f*(-vY*.03f-pY)-9f*pvY)*dt;
          pX+=pvX*dt;pY+=pvY*dt;
          positive.frame(now,x,y,27);
          expect(near(positive.liquidVelocityX,vX)&&near(positive.liquidVelocityY,vY)
            &&near(positive.liquidPullX,pX)&&near(positive.liquidPullY,pY),
            "continuous physically positive motion @"+hz+" frame "+i);
          previous=now;lastX=x;lastY=y;
        }
      }
      for(long gap:new long[]{34,50,120,500,5000}) {
        Check c=new Check();c.frame(1000,0,0,27);
        c.frame(1000+gap,200f,-50f,27);
        float elapsed=gap/1000f,dt=Math.min(1f/30f,elapsed);
        float blend=1f-(float)Math.exp(-dt/.05f);
        float vx=200f/elapsed*blend,vy=-50f/elapsed*blend;
        expect(near(c.liquidVelocityX,vx)&&near(c.liquidVelocityY,vy),
            "extended gap raw velocity uses actual elapsed "+gap+" ms");
        expect(near(c.liquidPullVelocityX,170f*(-vx*.03f)*dt)
            &&near(c.liquidPullVelocityY,170f*(-vy*.03f)*dt)
            &&near(c.liquidPullX,c.liquidPullVelocityX*dt)
            &&near(c.liquidPullY,c.liquidPullVelocityY*dt),
            "extended gap retains capped spring step "+gap+" ms");
      }
      // A real held drop still has its independent home-directed tension.
      Check held=new Check();held.frame(1000,0,0,27);
      SystemClock.now=1016;
      held.stepProfileGiftLiquidPull(100,0,27,0,0,true);
      expect(held.liquidPullX < 0f && held.liquidVelocityX>0f,"real held motion/tension retained");
      if(failed>0)throw new AssertionError(failed+" failures of "+tests+" liquid tracker cases");
      System.out.println("PASS: "+tests+" actual extracted liquid clock/rebase, 60/90/120 Hz, hidden-gap checks");
    }
}
""".replace("METHOD",method)
with tempfile.TemporaryDirectory() as d:
    j=Path(d)/'Check.java'
    j.write_text(harness)
    subprocess.run([os.environ.get('JAVAC','javac'),'-d',d,str(j)],check=True)
    subprocess.run(['java','-cp',d,'Check'],check=True)
