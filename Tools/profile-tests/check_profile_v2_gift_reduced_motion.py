#!/usr/bin/env python3
"""Run actual V2 settle and sticker-stop methods through an Android-free state harness."""
from pathlib import Path
import subprocess
import tempfile
import os

root=Path(__file__).resolve().parents[2]
ui=root/'TMessagesProj/src/main/java/org/telegram/ui'
gift=(ui/'Stars/ProfileGiftsView.java').read_text()
sheet=(ui/'Stars/StarGiftSheet.java').read_text()

def method(text, marker):
    start=text.index(marker)
    end=text.index('{',start)+1
    depth=1
    while depth:
        depth+=(text[end]=='{')-(text[end]=='}')
        end+=1
    return text[start:end]

settle=method(gift,'private void settleReducedProfileV2Motion(boolean held)')
stop=method(sheet,'public void stopProfileGiftStickerAnimation()')
start=method(sheet,'public void setProfileGiftStickerPlaying(boolean playing)')
bounds=method(gift,'public void setBounds(float left, float right, float cy, boolean animated, int maxExpandY)')
prep=method(gift,'private void prepareGiftFrames()')
draw=method(gift,'public void draw(')
# The test uses the actual caller branch as well as actual reset bodies. The
# V2 selector is the split-layer attachment established only for USER_V2.
begin=prep.index('            final float dragScaleTarget')
end=prep.index('            final float orbitRadius;',begin)
call=prep[begin:end]
assert 'final boolean staticProfileV2Motion = profileV2SplitLayerParent != null && reduceMotion;' in prep
assert 'if (staticProfileV2Motion) {' in call
assert 'gift.frameRotation = staticProfileV2Motion ? 0f : gift.tilt + musicTilt;' in prep
assert 'gift.frameNight = staticProfileV2Motion ? 0f : musicNight;' in prep
assert 'staticProfileV2Motion ? 0f : musicBeat' in draw
assert 'staticProfileV2Motion ? 0f : musicBass' in draw
assert 'staticProfileV2Motion ? 0f : musicClub' in draw
assert 'staticProfileV2Motion ? 1f : bounce.getScale(0.1f)' in draw
assert '!staticProfileV2Motion && (dragging || this == pressedGift)' in draw
profile=(ui/'ProfileActivity.java').read_text()
assert 'if (isProfileV2User() && allowGiftOrbits) {\n                giftsView.setProfileV2SplitLayerParent(avatarContainer2);' in profile

harness=r'''
class ReducedGiftCheck {
 Object profileV2SplitLayerParent;
 float left,right,cy,maxExpandY;
 int invalidates;
 static class AnimatedFloat {void set(float n,boolean force){}}
 final AnimatedFloat rightAnimated=new AnimatedFloat();
 void invalidate(){invalidates++;}
 BOUNDS
 static class ImageReceiver {
   boolean startAnimation=true,startLottie=true;
   int stops;
   void setAutoRepeatCount(int n){}
   void setAllowStartAnimation(boolean on){startAnimation=on;}
   void setAllowStartLottieAnimation(boolean on){startLottie=on;}
   void stopAnimation(){stops++;}
 }
 static class Sticker {
   final ImageReceiver imageReceiver=new ImageReceiver();
   START
   STOP
 }
 static class Gift {
  float offsetX=50,offsetY=-31,stretchX=1.5f,stretchY=1.4f,dragScale=3.2f,dragScaleVelocity=20;
  float offsetVelocityX=99,offsetVelocityY=-54,orbitSpeed=4,tilt=14;
  float squashX=.3f,squashY=.1f,frameSquashX=.2f,frameSquashY=.1f;
  long liquidMotionTime=500;
  float liquidVelocityX=50,liquidVelocityY=29,liquidPullX=20,liquidPullY=-4;
  float liquidPullVelocityX=21,liquidPullVelocityY=-7;
  float sparkleStepTime=3f,sparkleVelocityCenterX=1f,sparkleVelocityCenterY=3f;
  float sparkleAccelerationX=5f,sparkleAccelerationY=10f,sparkleStir=.7f;
  final float[] sparkleVelocityX={1f,-2f},sparkleVelocityY={3f,-4f};
  boolean dragging,returning=true,launched=true,profileStickerPlaying=true;
  long profileStickerReleasedAt=200;
  Sticker starGiftDrawable=new Sticker();
  Sticker reducedMotionStoppedDrawable;
  SETTLE
 }
 Gift pressedGift;
 void frame(Gift gift,boolean profileV2, boolean reduceMotion,float orbitDt) {
  final boolean staticProfileV2Motion=profileV2&&reduceMotion;
  CALL
 }
 static void yes(boolean ok,String why){if(!ok)throw new AssertionError(why);}
 static void calm(Gift g){
  yes(g.offsetVelocityX==0&&g.offsetVelocityY==0&&g.orbitSpeed==0&&g.dragScaleVelocity==0&&g.tilt==0,"motion impulses cleared");
  yes(g.squashX==0&&g.squashY==0&&g.frameSquashX==0&&g.frameSquashY==0,"shape dents cleared");
  yes(g.liquidMotionTime==0&&g.liquidVelocityX==0&&g.liquidVelocityY==0&&g.liquidPullX==0&&g.liquidPullY==0&&g.liquidPullVelocityX==0&&g.liquidPullVelocityY==0,"liquid rebase");
  yes(Float.isNaN(g.sparkleStepTime)&&g.sparkleVelocityCenterX==0&&g.sparkleVelocityCenterY==0&&g.sparkleAccelerationX==0&&g.sparkleAccelerationY==0&&g.sparkleStir==0,"sparkle rebase");
  yes(g.sparkleVelocityX[0]==0&&g.sparkleVelocityX[1]==0&&g.sparkleVelocityY[0]==0&&g.sparkleVelocityY[1]==0,"particle velocity reset");
  yes(!g.profileStickerPlaying&&g.profileStickerReleasedAt==0&&!g.starGiftDrawable.imageReceiver.startAnimation&&!g.starGiftDrawable.imageReceiver.startLottie&&g.starGiftDrawable.imageReceiver.stops==1,"actual stop not just future-start flags");
 }
 public static void main(String[] args){
  ReducedGiftCheck c=new ReducedGiftCheck();
  int scenarios=0;
  for(float dt:new float[]{0f,1f/120f,1f/60f,1f/30f}){
   // Retain the old drag state as input; assert the very first sampled
   // reduced frame is settled, even when there will be no next idle draw.
   Gift g=new Gift(); c.frame(g,true,true,dt);
   yes(g.offsetX==0&&g.offsetY==0&&g.stretchX==1&&g.stretchY==1&&g.dragScale==1&&!g.returning&&!g.launched,"first-frame return to ring dt="+dt);
   calm(g);
   c.frame(g,true,true,dt); calm(g); // already-disabled receiver is not repeatedly stopped
   // A previously released (flag=false) receiver may still be playing;
   // the UI's old allowStart(false) setter never stops an active animation.
   Gift f=new Gift();f.profileStickerPlaying=false;c.frame(f,true,true,0);calm(f);
   // A replacement model during reduced motion must also be stopped once.
   f.starGiftDrawable=new Sticker();c.frame(f,true,true,0);calm(f);
   c.frame(f,true,false,0);
   yes(f.reducedMotionStoppedDrawable==null,"leaving reduction rearms a future static stop");
   scenarios+=5;
   // Direct movement stays responsive and is not teleported during a finger drag.
   Gift h=new Gift();h.dragging=true;c.pressedGift=h;
   c.frame(h,true,true,dt);
   yes(h.offsetX==50&&h.offsetY==-31&&h.stretchX==1.5f&&h.stretchY==1.4f&&h.dragScale==3,"held geometry preserved; decorative inertia disabled");
   calm(h);
   h.dragging=false;c.pressedGift=null;c.frame(h,true,true,0);
   yes(h.offsetX==0&&h.offsetY==0&&h.dragScale==1&&!h.returning&&!h.launched,"release same timestamp settles");
   calm(h);scenarios+=2;
   // Legacy channel and non-reduced USER_V2 use the original spring.
   for(boolean[] variant:new boolean[][]{{false,true},{false,false},{true,false}}){
    Gift legacy=new Gift();c.frame(legacy,variant[0],variant[1],dt);
    yes(legacy.offsetX==50&&legacy.offsetY==-31&&legacy.returning&&legacy.launched&&legacy.orbitSpeed==4,"non-V2/reduction path intact");
    yes(legacy.profileStickerPlaying&&legacy.starGiftDrawable.imageReceiver.stops==0,"normal sticker animation retained");
    scenarios++;
   }
  }
  // A multiline title can change only the header height without moving the
  // action-bar controls. Static V2 has no incidental animation redraw, so
  // the newly computed orbit anchor must invalidate explicitly.
  c.profileV2SplitLayerParent=new Object();
  c.setBounds(40,290,25,false,200);
  int initial=c.invalidates;
  c.setBounds(40,290,25,false,230);
  yes(c.invalidates==initial+1&&c.maxExpandY==255,"V2 height-only layout invalidates orbit");
  c.setBounds(40,290,25,false,230);
  yes(c.invalidates==initial+1,"unchanged bounds no redundant invalidation");
  c.profileV2SplitLayerParent=null;
  c.setBounds(40,290,25,false,250);
  yes(c.invalidates==initial+1&&c.maxExpandY==275,"legacy height-only behavior not changed");
  scenarios+=3;
  System.out.println("PASS: "+scenarios+" reduced-profile-V2 motion/release/lifecycle cases");
 }
}
'''
for what,body in [('SETTLE',settle),('START',start),('STOP',stop),('CALL',call),('BOUNDS',bounds)]:
    harness=harness.replace(' '+what,' '+body)
with tempfile.TemporaryDirectory() as directory:
    path=Path(directory)/'ReducedGiftCheck.java';path.write_text(harness)
    compiler=os.environ.get('JAVAC','javac')
    subprocess.run([compiler,'-d',directory,str(path)],check=True)
    subprocess.run(['java','-cp',directory,'ReducedGiftCheck'],check=True)
print("PASS: USER_V2-only caller, static render pulse/rotation and explicit receiver stop wiring")
