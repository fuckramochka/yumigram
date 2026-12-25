#!/usr/bin/env python3
"""Execute the actual Android shared-spin and per-drop orbit phase, plus release.
Synthetic gift state only; no Android renderer, account, media or network.
"""
import os
import sys
from pathlib import Path
import tempfile
import subprocess

root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[2]
text=(root/'TMessagesProj/src/main/java/org/telegram/ui/Stars/ProfileGiftsView.java').read_text()

def method(sig):
    a=text.index(sig)
    b=text.index('{',a)+1
    d=1
    while d:
        d+=(text[b]=='{')-(text[b]=='}')
        b+=1
    return text[a:b]

prepare=method('private void prepareGiftFrames()')
spin_a=prepare.index('        final float spinOffsetBeforeStep = spinOffset;') if 'final float spinOffsetBeforeStep = spinOffset;' in prepare else prepare.index('        if (!spinning && !spinGesture && Math.abs(spinVelocity)')
# The local exit list may be initialized lazily. Stop before its declaration.
spin_b=prepare.rfind('\n',spin_a,prepare.index('ArrayList<Gift> finishedLeavingGifts',spin_a))+1
phase_a=prepare.index('            final float groove = visibleGroove;')
phase_b=prepare.index('            gift.orbitRadius = orbitRadius;',phase_a)
spin=prepare[spin_a:spin_b]
phase=prepare[phase_a:phase_b]
release="\n".join(method(sig) for sig in ('private void alignGiftToFrontOrbit(', 'private void beginGiftReturn(', 'private void cancelGiftDrag('))
assert "pressedGift = null;" in method('public boolean onTouchEvent(')
assert "alignGiftToFrontOrbit(pressedGift);" in method('public boolean onTouchEvent(')

harness=r"""
class Check {
 static class Gift {
  float orbitAngle,orbitOffset,orbitSpeed,frameOrbitAngle,frameOrbitSpeed;
  boolean orbitAngleInitialized,dragging,returning,launched;
  float orbitCenterX,orbitCenterY,orbitRadius=176f,orbitRoll=(float)Math.toRadians(6),orbitTilt=(float)Math.toRadians(22);
  float dragX,dragY,offsetX,offsetY,velocityX,velocityY,offsetVelocityX,offsetVelocityY;
 }
 float spinOffset,spinVelocity;
 boolean spinning,spinGesture;
 Gift pressedGift;
 static float dp(float x){return x;}
 RELEASE
 void step(float orbitDt,float spinDt,float visibleGroove,float musicEnergy, boolean reduceMotion,Gift... gifts){
  boolean animateVisibleGifts=false;
  if(reduceMotion) spinVelocity=0f;
  SPIN
  for(int i=0;i<gifts.length;i++){
    Gift gift=gifts[i];
    final int orbitPosition=i+2,orbitSlot=orbitPosition%3;
    PHASE
  }
 }
 static float homeX(Gift g,float a){
  return g.orbitCenterX+(float)(Math.cos(a)*g.orbitRadius*Math.cos(g.orbitRoll)
    -Math.sin(a)*g.orbitRadius*Math.sin(g.orbitTilt)*Math.sin(g.orbitRoll));
 }
 static float homeY(Gift g,float a){
  return g.orbitCenterY+(float)(Math.cos(a)*g.orbitRadius*Math.sin(g.orbitRoll)
    +Math.sin(a)*g.orbitRadius*Math.sin(g.orbitTilt)*Math.cos(g.orbitRoll));
 }
 static boolean near(float a,float b){return Math.abs(a-b)<.0003f;}
 static int checks,failed;
 static void yes(boolean ok,String label){
  checks++;if(!ok){failed++;System.err.println("FAIL: "+label);}
 }
 static Gift fresh(float initialImpulse){Gift g=new Gift();g.orbitSpeed=initialImpulse;return g;}
 public static void main(String[]args){
  for(int hz:new int[]{30,60,90,120})for(float impulse:new float[]{0f,4f,-3f})
  for(float spin:new float[]{0f,4f,-4f})for(boolean dragging:new boolean[]{false,true}){
   float dt=1f/hz;
   Check test=new Check(),control=new Check();
   Gift held=fresh(impulse),other=fresh(.8f),ref=fresh(impulse),otherRef=fresh(.8f);
   test.step(0,0,0,0,false,held,other);
   control.step(0,0,0,0,false,ref,otherRef);
   final float heldAngle=held.frameOrbitAngle;
   final float hx=homeX(held,heldAngle),hy=homeY(held,heldAngle);
   // Pressed gift may still be before touchSlop or actively dragged.
   test.pressedGift=held;held.dragging=dragging;test.spinVelocity=control.spinVelocity=spin;
   boolean phaseStable=true,otherUnchanged=true;
   for(int i=0;i<hz*2;i++){
    float groove=(i&1)==0?0f:1f,energy=(i&2)==0?0f:.8f;
    test.step(dt,dt,groove,energy,false,held,other);
    control.step(dt,dt,groove,energy,false,ref,otherRef);
    phaseStable &= near(held.frameOrbitAngle,heldAngle)
      &&Math.hypot(homeX(held,held.frameOrbitAngle)-hx,homeY(held,held.frameOrbitAngle)-hy)<.06f;
    otherUnchanged &= near(other.frameOrbitAngle,otherRef.frameOrbitAngle)
      &&near(other.orbitSpeed,otherRef.orbitSpeed)&&near(test.spinOffset,control.spinOffset);
   }
   yes(phaseStable,"held phase stable before/after touchSlop "+hz+" impulse="+impulse+" spin="+spin);
   yes(otherUnchanged,"other gifts/shared spin unchanged "+hz);
   yes(near(held.orbitSpeed,-held.frameOrbitSpeed),"held actual angular speed zero "+hz);

   if(dragging){
    held.dragX=145f;held.dragY=73f;held.velocityX=-320f;held.velocityY=180f;
    test.alignGiftToFrontOrbit(held);test.beginGiftReturn(held);
    float a=held.orbitAngle+test.spinOffset+held.orbitOffset;
    yes(Math.hypot(homeX(held,a)+held.offsetX-held.dragX,homeY(held,a)+held.offsetY-held.dragY)<.06f,
      "existing release alignment preserves dragged position "+hz);
    float releaseSpeed=held.orbitSpeed;
    test.pressedGift=null;held.dragging=false;
    test.step(dt,dt,0,0,false,held,other);
    yes(near(held.orbitSpeed,releaseSpeed*(float)Math.exp(-dt/.9f)),
      "explicit tangent release speed not overwritten by hold "+hz);
   }else{
    test.spinVelocity=0f; // normal tap release, no residual global gesture
    // Last loop may have music; first resumed source step uses same base.
    test.pressedGift=null;
    float a=held.frameOrbitAngle;
    float prev=held.frameOrbitSpeed;
    float energy=(prev-.35f)/.1225f;
    test.step(dt,dt,1f,energy,false,held,other);
    yes(near(held.frameOrbitAngle,a),"stationary release begins at zero angular speed "+hz);
   }
   // After a release, speed must return to cruise; no persistent held flag or
   // velocity cancellation in the live path.
   test.spinVelocity=0f;
   for(int i=0;i<6*hz;i++)test.step(dt,dt,0,0,false,held,other);
   yes(Math.abs(held.orbitSpeed)<.012f,"released gift converges to cruise "+hz);
  }

  // Drag flag alone, reduced motion and cancellation remain deterministic.
  for(boolean reduced:new boolean[]{false,true}){
   Check c=new Check();Gift g=fresh(4f);
   c.step(0,0,0,0,reduced,g);
   g.dragging=true;
   float a=g.frameOrbitAngle;
   for(int i=0;i<60;i++)c.step(1f/60f,1f/60f,0f,0f,reduced,g);
   yes(near(a,g.frameOrbitAngle),"explicit drag phase held; reduced="+reduced);
   c.pressedGift=g;
   g.dragX=120;g.dragY=80;g.velocityX=200;g.velocityY=-200;
   c.cancelGiftDrag(g);c.pressedGift=null;
   yes(!g.dragging&&!g.launched&&g.returning&&near(g.orbitSpeed,-g.frameOrbitSpeed)
     &&near(g.offsetVelocityX,0)&&near(g.offsetVelocityY,0),"existing cancellation return semantics");
   for(int i=0;i<360;i++)c.step(1f/60f,1f/60f,0,0,reduced,g);
   yes(Math.abs(g.orbitSpeed)<.012f,"cancelled gift not left stuck after release");
  }
  if(failed>0)throw new AssertionError(failed+" failed of "+checks+" held orbit cases");
  System.out.println("PASS: "+checks+" actual held phase, shared spin, normal/drag release and cancel tests");
 }
}
""".replace('RELEASE',release).replace('SPIN',spin).replace('PHASE',phase)
with tempfile.TemporaryDirectory() as d:
    p=Path(d)/'Check.java'
    p.write_text(harness)
    subprocess.run([os.environ.get('JAVAC','javac'),'-d',d,str(p)],check=True)
    subprocess.run(['java','-cp',d,'Check'],check=True)
