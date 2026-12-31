#!/usr/bin/env python3
"""Actual CompatDrawable and gift constructors, explicit View attach/retire routes.

Synthetic parent listeners/posted queue and synthetic model/pattern only;
no Android account, media requests, native app or real drawable loading.
"""
from tl_fixture_aliases import normalize_tl_fixture_names
from pathlib import Path
import os, re, subprocess, sys, tempfile
root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[2]
java=root/'TMessagesProj/src/main/java/org/telegram/ui'
override=Path(sys.argv[2]).resolve() if len(sys.argv)>2 and sys.argv[2]!='-' else None
mode=sys.argv[3] if len(sys.argv)>3 else 'all'
def read(rel):
 path=java/rel
 return normalize_tl_fixture_names((override/path.name if override else path).read_text())
compat=read('Components/CompatDrawable.java')
sheet=read('Stars/StarGiftSheet.java')
profile=read('Stars/ProfileGiftsView.java')
def block(s,at):
 a=s.index('{',at);i=a+1;d=1
 while d:
  d+=(s[i]=='{')-(s[i]=='}');i+=1
 return s[a:i]
def method(s,needle):
 a=s.find(needle)
 return s[a:s.index('{',a)]+block(s,a) if a>=0 else ''
compat_ctors='\n'.join(method(compat,n) for n in ('public CompatDrawable(View view)', 'protected CompatDrawable(View view, boolean autoAttach)'))
icon=sheet[sheet.index('public static class StarGiftDrawableIcon'):]
constructors=icon[:icon.index('public void setGradient')]
ctors=[]
for m in re.finditer(r'(?m)^\s*(?:public\s+)?StarGiftDrawableIcon\(View view,',constructors):
 a=m.start()
 ctors.append(constructors[a:constructors.index('{',a)]+block(constructors,a))
icon_attach=method(icon,'public void onAttachedToWindow()')
icon_detach=method(icon,'public void onDetachedToWindow()')
icon_dispose=method(icon,'void disposeDetachedProfileGiftModel()')
update=method(profile,'public void update()')
start=update.index('g.starGiftDrawable = new StarGiftSheet.StarGiftDrawableIcon(')
creation=update[start:update.index('\n            }\n        }',start)]
if 'releaseProfileGiftDrawables(oldGift, true);' in update:
 replacement='releaseProfileGiftDrawables(oldGift, true);'
elif 'releaseProfileGiftDrawables(oldGift);' in update:
 replacement='releaseProfileGiftDrawables(oldGift);'
else:
 repl_at=update.index('if (oldGift.starGiftDrawable != null && oldGift.starGiftDrawableAttached)')
 replacement='if (oldGift.starGiftDrawable != null && oldGift.starGiftDrawableAttached) '+block(update,repl_at)
 if 'oldGift.releaseGlassDrawable();' in update[:repl_at]:replacement='oldGift.releaseGlassDrawable();\n'+replacement
prepare=method(profile,'private void prepareGiftFrames()')
leaving='for (Gift gift : finishedLeavingGifts) '+block(prepare,prepare.index('for (Gift gift : finishedLeavingGifts)'))
profile_methods='\n'.join(method(profile,n) for n in ('protected void onAttachedToWindow()', 'protected void onDetachedFromWindow()', 'private void clearGifts()', 'private void retireProfileGiftOwner()', 'private void releaseProfileGiftDrawables('))
if mode=='all':
 assert 'super(view, autoAttach);' in constructors
 assert 'currentAccount, false)' in creation and 'g.starGiftDrawable.onAttachedToWindow();' in creation
 assert 'gifts.set(i, oldGift);' in update
source=r'''
import java.util.*;
@interface NonNull{}
class Check{
 static class View{
  boolean attached;final ArrayList<OnAttachStateChangeListener> listeners=new ArrayList<>();
  final ArrayList<Runnable> queued=new ArrayList<>();
  interface OnAttachStateChangeListener{void onViewAttachedToWindow(View v);void onViewDetachedFromWindow(View v);}
  View(boolean a){attached=a;}
  boolean isAttachedToWindow(){return attached;}
  void addOnAttachStateChangeListener(OnAttachStateChangeListener l){listeners.add(l);}
  boolean post(Runnable r){queued.add(r);return true;}
  void flush(){ArrayList<Runnable> q=new ArrayList<>(queued);queued.clear();for(Runnable r:q)r.run();}
  protected void onAttachedToWindow(){attached=true;for(OnAttachStateChangeListener l:new ArrayList<>(listeners))l.onViewAttachedToWindow(this);}
  protected void onDetachedFromWindow(){attached=false;for(OnAttachStateChangeListener l:new ArrayList<>(listeners))l.onViewDetachedFromWindow(this);}
  void invalidate(){}
 }
 static class Paint{void setShader(RadialGradient s){}}
 static class CompatDrawable{
  final Paint paint=new Paint();
  COMPAT_CTORS
  public void onAttachedToWindow(){}
  public void onDetachedToWindow(){}
 }
 static class ImageReceiver{
  int currentAccount=-1,attachCalls,detachCalls;boolean attached;
  ImageReceiver(View v){}
  void setCurrentAccount(int a){currentAccount=a;}
  void onAttachedToWindow(){attachCalls++;attached=true;}
  void onDetachedFromWindow(){detachCalls++;attached=false;}
  boolean isAttachedToWindow(){return attached;}
  void clearImage(){} // exact per-receiver cancellation tested independently
 }
 static class TLRPC{static class Document{}}
 static class TL_stars{
  static class StarGift{TLRPC.Document sticker=new TLRPC.Document();String title="synthetic";boolean sold_out;int availability_total;List<Object> attributes=new ArrayList<>();}
  static class TL_starGift extends StarGift{}
  static class TL_starGiftUnique extends StarGift{}
  static class starGiftAttributeBackdrop{int pattern_color,center_color,edge_color;}
  static class starGiftAttributeModel{TLRPC.Document document=new TLRPC.Document();}
  static class starGiftAttributePattern{TLRPC.Document document=new TLRPC.Document();}
 }
 static class AnimatedEmojiDrawable{
  static class SwapAnimatedEmojiDrawable{
   int attachCalls,detachCalls;boolean attached;
   SwapAnimatedEmojiDrawable(View v,boolean b,int n){}
   void setCurrentAccount(int a){}void set(TLRPC.Document d,boolean b){}void setColor(int c){}
   void attach(){attachCalls++;attached=true;}void detach(){detachCalls++;attached=false;}
  }
 }
 static class RadialGradient{RadialGradient(float x,float y,float r,int[] c,float[] p,Shader.TileMode m){}}
 static class Shader{enum TileMode{CLAMP}}
 static class Color{static final int WHITE=0xffffffff;}
 static class R{static class string{static int Gift2SoldOutTitle=1;}}
 static class Layout{enum Alignment{ALIGN_CENTER}}
 static class AndroidUtilities{static Object bold(){return null;}}
 static class Text{Text(String s,int n,Object o){}Text(String s,int n){}void setColor(int c){}void setMaxWidth(int w){}void align(Layout.Alignment a){}void multiline(int n){}}
 static class StarsReactionsSheet{static class Particles{static int TYPE_RADIAL=1;Particles(int t,int n){}void setBounds(int a,int b,int c,int d){}void generateGrid(){}}}
 static class ConnectionsManager{static ConnectionsManager getInstance(int a){return new ConnectionsManager();}int getCurrentTime(){return 0;}}
 static class UserConfig{static int selectedAccount=0;}
 static class CountdownTimer{void start(int n){}void stop(){}}
 static class StarGiftSheet{
  static class StarGiftDrawableIcon extends CompatDrawable{
   final int sizeDp;final TL_stars.StarGift starGift;final View view;
   final ImageReceiver imageReceiver;final AnimatedEmojiDrawable.SwapAnimatedEmojiDrawable pattern;
   int profileSymbolColor,startTime,endTime;RadialGradient gradient;Text giftName,giftStatus;
   StarsReactionsSheet.Particles particles;float patternsScale;CountdownTimer countdownTimer;
   ICON_CTORS
   ICON_ATTACH
   ICON_DETACH
   ICON_DISPOSE
   StarGiftDrawableIcon setRounding(int r){return this;}
   void setProfileGiftStickerPlaying(boolean p){}
   static void setGiftImage(ImageReceiver i,TLRPC.Document d,int s){}
   static int dp(float x){return Math.round(x);}
   static float dpf2(float x){return x;}
   static String getString(int s){return "";}
   static String formatPluralString(String s,int a){return "";}
   static <T>T findAttribute(List<Object> attrs,Class<T> c){for(Object a:attrs)if(c.isInstance(a))return c.cast(a);return null;}
  }
 }
 static class ValueAnimator{void cancel(){}}
 static class Gift{
  final TL_stars.TL_starGiftUnique uniqueGift=new TL_stars.TL_starGiftUnique();
  StarGiftSheet.StarGiftDrawableIcon starGiftDrawable;boolean starGiftDrawableAttached;
  void releaseGlassDrawable(){}
 }
 static class ProfileGiftsView extends View{
  final int currentAccount=1;final ArrayList<Gift> gifts=new ArrayList<>(),oldGifts=new ArrayList<>();
  final HashSet<Long> giftIds=new HashSet<>();
  int maxCount=2;Object list=new Object(),musicGrooveListener;ValueAnimator musicClubAnimator;
  boolean profileGiftOwnerRetired,active=true,musicPlaying,framesPrepared;
  float musicClub,musicNight,musicBeat,musicBass,musicEnergy;
  ProfileGiftsView(boolean attached){super(attached);}
  boolean ensureProfileGiftOwnerCurrent(){return !profileGiftOwnerRetired;}
  void registerProfileGiftObservers(){}void unregisterProfileGiftObservers(){}
  boolean cancelProfileGiftGesture(){return false;}
  int shaderReleases;
  void releaseProfileGiftDropShader(){shaderReleases++;} // exact resource state tested separately
  void update(){}int dp(float n){return Math.round(n);}
  Gift bind(){Gift g=new Gift();CREATION gifts.add(g);return g;}
  void replace(Gift oldGift){REPLACEMENT gifts.remove(oldGift);}
  void finish(Gift g){ArrayList<Gift> finishedLeavingGifts=new ArrayList<>();finishedLeavingGifts.add(g);LEAVING}
  PROFILE_METHODS
 }
 static int checks;
 static void req(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
 static void detached(Gift g,String why){req(!g.starGiftDrawable.imageReceiver.attached&&!g.starGiftDrawable.pattern.attached&&!g.starGiftDrawableAttached,why);}
 static void attached(Gift g,String why){req(g.starGiftDrawable.imageReceiver.attached&&g.starGiftDrawable.pattern.attached&&g.starGiftDrawableAttached,why);}
 public static void main(String[] a){
  if(a[0].equals("baseline")||a[0].equals("baseline-reparent")){
   boolean queued=a[0].equals("baseline");ProfileGiftsView p=new ProfileGiftsView(queued);Gift g=p.bind();
   if(!queued)p.onAttachedToWindow();
   p.clearGifts();detached(g,"manual clear detached baseline");
   if(queued)p.flush();else{p.onDetachedFromWindow();p.onAttachedToWindow();}
   detached(g,queued?"retired old drawable reattached by queued parent post":"retired old drawable reattached by retained parent listener");return;
  }
  for(boolean initial:new boolean[]{false,true}){
   for(int route=0;route<4;route++){
    ProfileGiftsView p=new ProfileGiftsView(initial);Gift g=p.bind();
    req(p.listeners.isEmpty()&&p.queued.isEmpty(),"manual path has no parent listener or queued attach");
    req(g.starGiftDrawable.imageReceiver.attachCalls==(initial?1:0)&&g.starGiftDrawable.pattern.attachCalls==(initial?1:0),"exactly one initial attach or none");
    if(!initial)p.onAttachedToWindow();
    attached(g,"active gift attached manually");
    req(g.starGiftDrawable.imageReceiver.attachCalls==1,"one attach after parent opens");
    Gift fresh=null;
    switch(route){case 0:p.clearGifts();break;case 1:p.replace(g);fresh=p.bind();break;case 2:p.finish(g);break;case 3:p.retireProfileGiftOwner();break;}
    detached(g,"retired item detached via actual route "+route);
    req(p.shaderReleases==(route==3?1:0),"whole-owner retirement alone releases shared shader");
    req(g.starGiftDrawable.imageReceiver.detachCalls==1&&g.starGiftDrawable.pattern.detachCalls==1,"one detach per retired item");
    p.flush();p.onDetachedFromWindow();p.onAttachedToWindow();p.flush();
    detached(g,"old item cannot revive after flush and parent reattach");
    req(p.shaderReleases==(route==3?2:1),"each actual detach retires shared shader reference");
    req(g.starGiftDrawable.imageReceiver.attachCalls==1&&g.starGiftDrawable.pattern.attachCalls==1,"retired attach never repeats");
    if(fresh!=null){attached(fresh,"active replacement reattaches");req(fresh.starGiftDrawable.imageReceiver.attachCalls==2&&fresh.starGiftDrawable.imageReceiver.detachCalls==1,"exact active replacement lifecycle");}
   }
   ProfileGiftsView p=new ProfileGiftsView(initial);Gift g=p.bind();if(!initial)p.onAttachedToWindow();
   p.onDetachedFromWindow();detached(g,"valid parent detach");req(p.gifts.contains(g),"same object retained while parent temporarily detached");
   req(p.shaderReleases==1,"ordinary detach releases shared shader once");
   p.onAttachedToWindow();attached(g,"valid parent reattach");req(g.starGiftDrawable.imageReceiver.attachCalls==2&&g.starGiftDrawable.imageReceiver.detachCalls==1,"one attach per actual valid lifecycle");
   // Existing native constructors retain both default implicit parent behaviors.
   for(int mode=4;mode<=5;mode++){
    View v=new View(initial);TL_stars.TL_starGiftUnique gift=new TL_stars.TL_starGiftUnique();
    StarGiftSheet.StarGiftDrawableIcon old=mode==4?new StarGiftSheet.StarGiftDrawableIcon(v,gift,54,.25f):new StarGiftSheet.StarGiftDrawableIcon(v,gift,54,.25f,1);
    req(v.listeners.size()==1&&v.queued.size()==(initial?1:0),"existing native auto-attach remains "+mode);
    req(old.imageReceiver.attachCalls==(initial?1:0),"existing immediate attach remains "+mode);
    if(initial)v.flush();else v.onAttachedToWindow();
    req(old.imageReceiver.attachCalls==(initial?2:1),"existing posted/parent attach remains "+mode);
   }
  }
  System.out.println("PASS: "+checks+" exact constructor/queued/parent/replacement/clear/owner-lifetime assertions; synthetic");
 }
}
'''
source=source.replace('COMPAT_CTORS',compat_ctors).replace('ICON_CTORS','\n'.join(ctors)).replace('ICON_ATTACH',icon_attach).replace('ICON_DETACH',icon_detach).replace('ICON_DISPOSE',icon_dispose).replace('CREATION',creation).replace('REPLACEMENT',replacement).replace('LEAVING',leaving).replace('PROFILE_METHODS',profile_methods)
with tempfile.TemporaryDirectory() as tmp:
 f=Path(tmp)/'Check.java';f.write_text(source)
 subprocess.run([os.environ.get('JAVAC','javac'),'-d',tmp,str(f)],check=True)
 subprocess.run(['java','-cp',tmp,'Check',mode],check=True)
