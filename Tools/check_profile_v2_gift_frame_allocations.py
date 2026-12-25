#!/usr/bin/env python3
"""Runs actual extracted O1 collision/exit Java on synthetic gifts; no Android data or drawing."""
from pathlib import Path
import subprocess, sys, tempfile
p=Path('TMessagesProj/src/main/java/org/telegram/ui/Stars/ProfileGiftsView.java')
root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[1]
new=(root/p).read_text()
base=Path(sys.argv[2]).resolve() if len(sys.argv)>2 else None

def cut(s,a,b):
    i=s.index(a);return s[i:s.index(b,i)]

def actual(s,name):
    a=s.index('    private void pushGift(');push=s[a:s.index('    private void drawGiftLayer(',a)].strip()
    decl=cut(s,'        final ArrayList<Gift> finishedLeavingGifts' if 'final ArrayList<Gift> finishedLeavingGifts' in s else '        ArrayList<Gift> finishedLeavingGifts', '            if (reduceMotion) {')
    exit_collect=cut(s,'            if (gift.leaving && gift.presence < .02f) {','            float scale =')
    collision=cut(s,'        // The orbit\'s released drops push one another','        framesPrepared = true;')
    body=decl+exit_collect+'        }\n'+collision
    return 'void '+name+'(float orbitDt){\n'+body+'}\n',push

candidate,push=actual(new,'candidate');assert 'new float[' not in candidate and 'ArrayList<Gift> finishedLeavingGifts = null' in candidate
# The original baseline excerpt is reconstructed using only the approved exact
# inverse edits, then optionally cross-checked byte for byte against actual R26.
old=new
pairs=[('ArrayList<Gift> finishedLeavingGifts = null;','final ArrayList<Gift> finishedLeavingGifts = new ArrayList<>();'),('                if (finishedLeavingGifts == null) {\n                    finishedLeavingGifts = new ArrayList<>();\n                }\n',''),('        // Transient per-gift targets avoid two arrays on every animation frame.\n        // Reset every target before accumulating any pair; gift identities may\n        // have been retained, replaced or reordered by the last list refresh.\n        for (int i = 0; i < gifts.size(); i++) {\n            final Gift gift = gifts.get(i);\n            gift.frameSquashTargetX = 0f;\n            gift.frameSquashTargetY = 0f;\n        }','        final float[] squashTargetsX = new float[gifts.size()];\n        final float[] squashTargetsY = new float[gifts.size()];'),('a.frameSquashTargetX += nx * dent;','squashTargetsX[i] += nx * dent;'),('a.frameSquashTargetY += ny * dent;','squashTargetsY[i] += ny * dent;'),('b.frameSquashTargetX -= nx * dent;','squashTargetsX[j] -= nx * dent;'),('b.frameSquashTargetY -= ny * dent;','squashTargetsY[j] -= ny * dent;'),('(gift.frameSquashTargetX - gift.squashX)','(squashTargetsX[i] - gift.squashX)'),('(gift.frameSquashTargetY - gift.squashY)','(squashTargetsY[i] - gift.squashY)'),('        if (finishedLeavingGifts != null) {\n            for (Gift gift : finishedLeavingGifts) {\n                releaseProfileGiftDrawables(gift, true);\n                gifts.remove(gift);\n            }\n        }','        for (Gift gift : finishedLeavingGifts) {\n            releaseProfileGiftDrawables(gift, true);\n            gifts.remove(gift);\n        }'),('        private float frameSquashTargetX, frameSquashTargetY;\n','')]
for a,b in pairs:
    assert old.count(a)==1,a
    old=old.replace(a,b)
if base:
    assert old==(base/p).read_text(),'inverse edits differ from exact original baseline'
original,push_old=actual(old,'original');assert push==push_old
assert len([x for x in original.splitlines() if 'new float[' in x])==2
assert candidate.count('new ArrayList<>')==1
assert 'releaseProfileGiftDrawables(gift, true);\n                gifts.remove(gift);' in candidate
harness=r'''
import java.util.*;
import java.lang.management.ManagementFactory;
class GiftFrameAllocationCheck {
 static long checks; static volatile float blackhole;
 static class Gift {
  int id; boolean launched,dragging,frameValid,leaving,returning;
  float presence,frameOrbitRadius,frameOrbitX,frameOrbitY,frameDepth,offsetVelocityX,offsetVelocityY;
  float frameOrbitAngle,orbitRoll,orbitTilt,orbitRadius,frameOrbitSpeed,orbitSpeed;
  float squashX,squashY,frameSquashX,frameSquashY,frameSquashTargetX,frameSquashTargetY;
  Gift(int id){this.id=id;}
 }
 ArrayList<Gift> gifts=new ArrayList<>(); Gift pressedGift;
 float realW=80f,realH=80f,acx=50f,acy=50f,density=1f;
 int releaseCount; int[] releaseIds=new int[128]; boolean[] presentAtRelease=new boolean[128];
 float dp(float x){return Math.max(1f,(float)Math.ceil(density*x));}
 void releaseProfileGiftDrawables(Gift g,boolean retire){presentAtRelease[releaseCount]=gifts.contains(g)&&retire;releaseIds[releaseCount++]=g.id;}
 ORIGINAL
 CANDIDATE
 PUSH
 static void same(boolean ok,String what){checks++;if(!ok)throw new AssertionError(what);}
 static void eq(float a,float b,String label){same(Float.floatToRawIntBits(a)==Float.floatToRawIntBits(b),label+" "+a+" / "+b);}
 static void update(Gift g,Random r,int frame,boolean allowExit){
  g.frameOrbitRadius=7+r.nextFloat()*30;g.frameOrbitX=r.nextInt(6)*13;g.frameOrbitY=r.nextInt(6)*13;g.frameDepth=r.nextInt(7)*8-24;
  g.launched=r.nextBoolean();g.dragging=r.nextInt(8)==0;g.frameValid=r.nextInt(10)!=0;
  g.leaving=allowExit&&r.nextInt(6)==0;g.presence=r.nextInt(3)==0?0f:r.nextFloat();
  g.frameOrbitAngle=r.nextFloat()*6;g.orbitRoll=r.nextFloat();g.orbitTilt=r.nextFloat();g.orbitRadius=12+r.nextFloat()*120;
  g.frameOrbitSpeed=r.nextFloat()*3;
  // Poison targets; an incomplete reset will diverge from the array baseline.
  g.frameSquashTargetX=4+r.nextFloat();g.frameSquashTargetY=-4-r.nextFloat();
 }
 static void compare(GiftFrameAllocationCheck a,GiftFrameAllocationCheck b){
  same(a.gifts.size()==b.gifts.size(),"remaining size");same(a.releaseCount==b.releaseCount,"release count");
  for(int i=0;i<a.releaseCount;i++){same(a.releaseIds[i]==b.releaseIds[i],"release order");same(a.presentAtRelease[i]&&b.presentAtRelease[i],"release before removal");}
  for(int i=0;i<a.gifts.size();i++){
   Gift x=a.gifts.get(i),y=b.gifts.get(i);same(x.id==y.id,"identity order");eq(x.squashX,y.squashX,"squashX");eq(x.squashY,y.squashY,"squashY");eq(x.frameSquashX,y.frameSquashX,"frameSquashX");eq(x.frameSquashY,y.frameSquashY,"frameSquashY");eq(x.offsetVelocityX,y.offsetVelocityX,"velocityX");eq(x.offsetVelocityY,y.offsetVelocityY,"velocityY");eq(x.orbitSpeed,y.orbitSpeed,"orbitSpeed");same(x.returning==y.returning,"returning state");
  }
 }
 static void parity(){
  Random r=new Random(20031225);Random ra=new Random(741),rb=new Random(741);int next=0;
  GiftFrameAllocationCheck a=new GiftFrameAllocationCheck(),b=new GiftFrameAllocationCheck();
  for(int f=0;f<10000;f++){
   int n=1+r.nextInt(20);while(a.gifts.size()<n){a.gifts.add(new Gift(next));b.gifts.add(new Gift(next++));}while(a.gifts.size()>n){a.gifts.remove(a.gifts.size()-1);b.gifts.remove(b.gifts.size()-1);}
   if(n>1&&f%3==0){int j=r.nextInt(n);Collections.swap(a.gifts,0,j);Collections.swap(b.gifts,0,j);}
   if(f%7==0){int j=r.nextInt(n);a.gifts.set(j,new Gift(next));b.gifts.set(j,new Gift(next++));}
   for(int i=0;i<n;i++){update(a.gifts.get(i),ra,f,true);update(b.gifts.get(i),rb,f,true);}
   int pressed=r.nextInt(n+1);a.pressedGift=pressed<n?a.gifts.get(pressed):null;b.pressedGift=pressed<n?b.gifts.get(pressed):null;
   a.density=b.density=1f+r.nextInt(4);float dt=f%5==0?0f:f%2==0?1f/30:1f/60;
   a.releaseCount=b.releaseCount=0;a.original(dt);b.candidate(dt);compare(a,b);
  }
  System.out.println("PASS 10000 seeded frames, "+checks+" exact float-bit/identity/release-order checks");
 }
 static long measure(com.sun.management.ThreadMXBean bean,GiftFrameAllocationCheck h,boolean opt,int frames){
  long tid=Thread.currentThread().getId();long start=bean.getThreadAllocatedBytes(tid);
  for(int i=0;i<frames;i++){if(opt)h.candidate(1f/60);else h.original(1f/60);blackhole=h.gifts.get(0).squashX;}
  return bean.getThreadAllocatedBytes(tid)-start;
 }
 static void benchmark(){
  if(!(ManagementFactory.getThreadMXBean() instanceof com.sun.management.ThreadMXBean bean)||!bean.isThreadAllocatedMemorySupported()){System.out.println("Host allocation instrumentation unavailable");return;}
  bean.setThreadAllocatedMemoryEnabled(true);
  for(int n:new int[]{1,3,8,12}){
   GiftFrameAllocationCheck h=new GiftFrameAllocationCheck();Random r=new Random(n);
   for(int i=0;i<n;i++){Gift g=new Gift(i);update(g,r,0,false);g.launched=false;h.gifts.add(g);}
   measure(bean,h,false,20000);measure(bean,h,true,20000);
   int frames=60000;long old=measure(bean,h,false,frames),opt=measure(bean,h,true,frames);
   System.out.printf(Locale.ROOT,"n=%d frames=%d old=%,dB (%.2f B/frame) candidate=%,dB (%.2f B/frame)%n",n,frames,old,old/(double)frames,opt,opt/(double)frames);
   same(opt<old,"host allocation reduction");
  }
 }
 public static void main(String[]args){parity();benchmark();}
}
'''.replace('ORIGINAL',original).replace('CANDIDATE',candidate).replace('PUSH',push)
with tempfile.TemporaryDirectory() as t:
    f=Path(t)/'GiftFrameAllocationCheck.java';f.write_text(harness)
    subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-d',t,str(f)],check=True)
    subprocess.run(['java','-XX:-DoEscapeAnalysis','-cp',t,'GiftFrameAllocationCheck'],check=True)
