#!/usr/bin/env python3
"""Exercise actual flying-gift update/clear/click code with synthetic gifts only.

Android render and real native sheet launch are deliberately not performed.
The gesture cancel helper is a contract stand-in, tested independently by the
input lifecycle fixture; Gift draw and controller/cache APIs are synthetic.
"""
from tl_fixture_aliases import normalize_tl_fixture_names
from pathlib import Path
import os
import subprocess
import sys
import tempfile

root = Path(__file__).resolve().parents[2]
path = root / 'TMessagesProj/src/main/java/org/telegram/ui/Stars/ProfileGiftsView.java'
p = normalize_tl_fixture_names(Path(sys.argv[1]).read_text()) if len(sys.argv) > 1 else normalize_tl_fixture_names(path.read_text())
mode = sys.argv[2] if len(sys.argv) > 2 else 'all'

def method(sig):
    a = p.find(sig)
    if a < 0:
        return ''
    b = p.index('{', a) + 1
    depth = 1
    while depth:
        depth += (p[b] == '{') - (p[b] == '}')
        b += 1
    return p[a:b]

sigs = ['public void update()', 'private boolean isLiveOrbitGift(Gift gift)',
        'private void clearGifts()', 'public void onGiftClick(Gift gift)',
        'public void didReceivedNotification(int id, int account, Object... args)',
        'private void releaseProfileGiftDrawables(', 'private boolean isProfileGiftFrameUnavailable()']
methods = '\n'.join(method(s) for s in sigs)
# Real frame preparation starts by clearing previous frame state and then
# performs the actual hidden early return; only the normal continuation is
# abbreviated because the numerical motion is covered by its own fixtures.
prepare = method('private void prepareGiftFrames()')
prepare = prepare[:prepare.index('final float realX')] + 'framePreparations++;\n}'
methods += '\n' + prepare
source = '''
import java.util.*;
class Check {
 static int shown,checks;
 static TL_stars.TL_starGiftUnique shownPayload;
 static int shownAccount; static long shownPeer;
 static class NotificationCenter {
  static final int starUserGiftsLoaded=12,appDidLogout=13;
 }
 static class TLRPC {
  static class EmojiStatus {}
  static class TL_emojiStatusCollectible extends EmojiStatus {long collectible_id;}
  static class User {EmojiStatus emoji_status;}
  static class Chat {EmojiStatus emoji_status;}
  static class Document {long id;Document(long i){id=i;}}
 }
 static class TL_stars {
  static class TL_starGiftUnique {
   long id;int col,version;String slug;TLRPC.Document document;
   TL_starGiftUnique(long i,long d,int c,String s,int v){id=i;document=new TLRPC.Document(d);col=c;slug=s;version=v;}
  }
  static class SavedStarGift {
   boolean unsaved,pinned_to_top=true; Object gift;
   SavedStarGift(Object g){gift=g;}
  }
 }
 static class Val<T>{T v;Val(T x){v=x;}T get(){return v;}}
 static class Config{
  Val<Integer> stargiftsPinnedToTopLimit=new Val<>(3);
  Val<Boolean> enableGiftsInProfile=new Val<>(true);
 }
 static class MessagesController{
  final Config config=new Config();TLRPC.User user=new TLRPC.User();TLRPC.Chat chat=new TLRPC.Chat();
  static MessagesController[] slots={new MessagesController(),new MessagesController()};
  static MessagesController getInstance(int a){return slots[a];}
  TLRPC.User getUser(long id){return user;}TLRPC.Chat getChat(long id){return chat;}
 }
 static class StarsController {
  static class GiftsList{
   final int currentAccount;final long dialogId;
   final ArrayList<TL_stars.SavedStarGift> gifts=new ArrayList<>();
   GiftsList(int a,long d){currentAccount=a;dialogId=d;}
  }
  static StarsController[] slots={new StarsController(),new StarsController()};
  GiftsList list;
  static StarsController getInstance(int a){return slots[a];}
  GiftsList getProfileGiftsList(long d){return list;}
 }
 static class Shader{enum TileMode{CLAMP}}
 static class RadialGradient{RadialGradient(float x,float y,float r,int[] c,float[] s,Shader.TileMode m){}}
 static class Paint{static final int ANTI_ALIAS_FLAG=1;Paint(int f){}void setShader(RadialGradient g){}}
 static class Theme {static int multAlpha(int i,float f){return i;}}
 static class StarGiftSheet{
  final int a;final long d;TL_stars.TL_starGiftUnique p;
  StarGiftSheet(Object context,int a,long d,Object provider){this.a=a;this.d=d;}
  StarGiftSheet set(String slug, TL_stars.TL_starGiftUnique p, StarsController.GiftsList list){this.p=p;return this;}
  void show(){shown++;shownPayload=p;shownAccount=a;shownPeer=d;}
  static class StarGiftDrawableIcon {
   int detachCount,account=-1;StarGiftDrawableIcon(Object v,Object g,int sz,float f){}
   StarGiftDrawableIcon(Object v,Object g,int sz,float f,int currentAccount){account=currentAccount;}
   boolean autoAttach=true;
   StarGiftDrawableIcon(Object v,Object g,int sz,float f,int account,boolean autoAttach){this(v,g,sz,f,account);this.autoAttach=autoAttach;}
   void onAttachedToWindow(){}

   StarGiftDrawableIcon setRounding(float r){return this;}
   void setProfileGiftStickerPlaying(boolean b){}
   void onDetachedToWindow(){detachCount++;}
   void disposeDetachedProfileGiftModel(){} // exact model cancellation tested independently
  }
 }
 static class Bounds{void setEmpty(){}}
 static class ProfileGiftsView {
  final int currentAccount=1;final long dialogId=81;Object resourcesProvider;
  boolean active=true,supported=true,attached=true;
  int canceled,invalidated,framePreparations;Gift pressedGift;boolean spinGesture,framesPrepared;
  float expandProgress=0f,collapseProgress=1f;
  StarsController.GiftsList list;
  final ArrayList<Gift> oldGifts=new ArrayList<>(),gifts=new ArrayList<>();
  final HashSet<Long> giftIds=new HashSet<>();
  int maxCount;
  boolean supportsProfileGiftOrbits(){return supported;}
  boolean ensureProfileGiftOwnerCurrent(){return true;} // owner retirement tested separately
  boolean isAttachedToWindow(){return attached;}
  int dp(float v){return Math.round(v);}
  void invalidate(){invalidated++;}
  Object getContext(){return this;}
  boolean cancelProfileGiftGesture(){boolean had=pressedGift!=null||spinGesture; if(had){canceled++; if(pressedGift!=null)pressedGift.dragging=false;}pressedGift=null;spinGesture=false;return had;}
  class Gift {
   final long id,documentId;final int color;final String slug;
   TL_stars.TL_starGiftUnique uniqueGift;TLRPC.Document document;
   int position=-1;float orbitAngle,orbitOffset,orbitSpeed,presence,presenceVelocity;
   boolean orbitAngleInitialized,leaving,dragging,starGiftDrawableAttached,frameValid,frameDrawn;
   boolean glassAttached,releasedWhilePressed;int glassReleaseCount;
   final Bounds bounds=new Bounds();
   float dragX;int frame;
   RadialGradient gradient;Paint gradientPaint;StarGiftSheet.StarGiftDrawableIcon starGiftDrawable;
   void releaseGlassDrawable(){ // real engine release itself independently tested
    releasedWhilePressed |= pressedGift==this;
    if(glassAttached){glassAttached=false;glassReleaseCount++;}
   }
   Gift(TL_stars.TL_starGiftUnique g){id=g.id;uniqueGift=g;document=g.document;documentId=document.id;color=g.col;slug=g.slug;}
   boolean equals(Gift g){return g!=null&&g.id==id&&g.documentId==documentId&&g.color==color&&Objects.equals(g.slug,slug);}
   // Baseline actual copy excludes drag/bounds/frame/pressed identity.
   void copy(Gift b){position=b.position;orbitAngle=b.orbitAngle;orbitAngleInitialized=b.orbitAngleInitialized;orbitOffset=b.orbitOffset;
    orbitSpeed=b.orbitSpeed;presence=b.presence;presenceVelocity=b.presenceVelocity;leaving=b.leaving;
    gradient=b.gradient;gradientPaint=b.gradientPaint;starGiftDrawable=b.starGiftDrawable;starGiftDrawableAttached=b.starGiftDrawableAttached;}
  }
  METHODS
 }
 static void req(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
 static ProfileGiftsView fresh(int limit){MessagesController.slots[1]=new MessagesController();MessagesController.slots[1].config.stargiftsPinnedToTopLimit.v=limit;
  StarsController.slots[1]=new StarsController();StarsController.slots[1].list=new StarsController.GiftsList(1,81);shown=0;return new ProfileGiftsView();}
 static TL_stars.SavedStarGift gift(long id,int version){return gift(id,100+id,1+version*0,version);}
 static TL_stars.SavedStarGift gift(long id,long doc,int color,int version){return new TL_stars.SavedStarGift(new TL_stars.TL_starGiftUnique(id,doc,color,"synthetic-"+id,version));}
 static void load(ProfileGiftsView p,TL_stars.SavedStarGift... g){
  StarsController.slots[1].list.gifts.clear();Collections.addAll(StarsController.slots[1].list.gifts,g);p.update();
 }
 static ProfileGiftsView.Gift live(ProfileGiftsView p,long id){for(ProfileGiftsView.Gift g:p.gifts)if(g.id==id&&!g.leaving)return g;throw new AssertionError("missing live "+id);}
 static void uniqueSlots(ProfileGiftsView p){HashSet<Integer> used=new HashSet<>();for(ProfileGiftsView.Gift g:p.gifts)if(!g.leaving){
  req(g.position>=0&&g.position<p.maxCount,"active slot in current pinned limit: "+g.position+" limit "+p.maxCount);
  req(used.add(g.position),"duplicate active slot "+g.position);}}
 static void same(){
  ProfileGiftsView p=fresh(3);load(p,gift(1,0),gift(2,0));
  ProfileGiftsView.Gift a=live(p,1);a.dragging=true;a.dragX=42;a.frame=77;p.pressedGift=a;
  TL_stars.SavedStarGift latest=gift(1,1);
  load(p,gift(2,1),latest);
  req(live(p,1)==a&&p.pressedGift==a,"identical refresh replaced held gift object");
  req(!a.starGiftDrawable.autoAttach,"floating constructor opt-out survives identical refresh");
  req(a.dragging&&a.dragX==42&&a.frame==77&&p.canceled==0,"refresh must preserve live drag/frame");
  req(a.uniqueGift==latest.gift&&a.uniqueGift.version==1,"fresh TL payload on retained object");
  req(a.starGiftDrawable.account==p.currentAccount,"retained drawable constructor uses viewing account");
  p.onGiftClick(a);
  req(shown==1&&shownPayload==latest.gift&&shownAccount==1&&shownPeer==81,"fresh explicitly opened owned native sheet route");
  uniqueSlots(p);
 }
 static void slots(){
  ProfileGiftsView p=fresh(2);load(p,gift(1,0),gift(2,0));
  int a=live(p,1).position,b=live(p,2).position;
  load(p,gift(2,1),gift(3,0));int c=live(p,3).position;
  req(c==a&&live(p,2).position==b,"free slot reused as previous leaves");
  load(p,gift(1,2),gift(3,1));
  uniqueSlots(p);
  req(live(p,3).position==c,"active gift keeps slot before resurrected old gift");
 }
 static void removed(){
  ProfileGiftsView p=fresh(2);load(p,gift(1,0),gift(2,0));ProfileGiftsView.Gift a=live(p,1);
  p.pressedGift=a;a.dragging=true;
  load(p,gift(2,1));req(p.pressedGift==null&&p.canceled==1&&a.leaving&&p.gifts.contains(a),"remove cancels press but leaves exit animation");
  p.onGiftClick(a);req(shown==0,"leaving item cannot open sheet");
  ProfileGiftsView.Gift b=live(p,2);p.pressedGift=b;b.dragging=true;load(p,gift(2,222,2,3));
  ProfileGiftsView.Gift replacement=live(p,2);
  req(replacement!=b&&p.pressedGift==null&&p.canceled==2,"materially different gift retires held instance");
  req(b.starGiftDrawable.detachCount==1&&replacement.position==b.position,"retired drawable once, valid slot retained");
  p.onGiftClick(b);req(shown==0,"retired instance cannot open sheet");
  p.onGiftClick(replacement);req(shown==1&&shownPayload.version==3,"fresh replacement native route");
  p.pressedGift=replacement;MessagesController.slots[1].config.enableGiftsInProfile.v=false;p.update();
  req(p.canceled==3&&p.pressedGift==null&&p.gifts.isEmpty()&&p.list==null&&p.maxCount==0,"disabled gifts clear and cancel ownership");
  p.onGiftClick(replacement);req(shown==1,"clear cannot reopen stale gift");
 }
 static void spinReconcile(){
  ProfileGiftsView p=fresh(2); load(p,gift(1,0),gift(2,0));p.spinGesture=true;
  load(p,gift(2,1));req(p.spinGesture&&p.canceled==0,"one live gift preserves background spin");
  load(p);req(!p.spinGesture&&p.canceled==1,"removing last active gift cancels background spin");
  req(!p.gifts.isEmpty()&&p.gifts.stream().allMatch(g->g.leaving),"exit animation retained");
  load(p);req(p.canceled==1,"repeated empty reconciliation does not recancel");
 }
 static void limits(){
  for(int initial=1;initial<=6;initial++)for(int limit=0;limit<=initial;limit++){
   ProfileGiftsView p=fresh(initial);TL_stars.SavedStarGift[] data=new TL_stars.SavedStarGift[initial];
   for(int j=0;j<initial;j++)data[j]=gift(j+1,0);
   load(p,data);uniqueSlots(p);
   Collections.reverse(Arrays.asList(data));
   MessagesController.slots[1].config.stargiftsPinnedToTopLimit.v=limit;load(p,data);uniqueSlots(p);
   for(int j=0;j<limit;j++)live(p,((TL_stars.TL_starGiftUnique)data[j].gift).id);
  }
 }
 static void notifications(){
  ProfileGiftsView p=fresh(2);load(p,gift(1,0));ProfileGiftsView.Gift a=live(p,1);
  StarsController.slots[1].list.gifts.clear();StarsController.slots[1].list.gifts.add(gift(2,0));
  p.didReceivedNotification(NotificationCenter.starUserGiftsLoaded,0,81L);
  p.didReceivedNotification(NotificationCenter.starUserGiftsLoaded,1,90L);
  p.didReceivedNotification(NotificationCenter.starUserGiftsLoaded,1,"81");
  p.didReceivedNotification(NotificationCenter.starUserGiftsLoaded,1);
  req(live(p,1)==a,"foreign/invalid notification cannot update");
  p.didReceivedNotification(NotificationCenter.starUserGiftsLoaded,1,81L);
  ProfileGiftsView.Gift b=live(p,2);
  req(a.leaving,"matching notification reconciles");
  p.active=false;p.onGiftClick(b);req(shown==0,"inactive view cannot open sheet");
  p.active=true;p.attached=false;p.onGiftClick(b);req(shown==0,"detached view cannot open sheet");
  p.attached=true;p.list=new StarsController.GiftsList(0,81);p.onGiftClick(b);req(shown==0,"wrong list account blocked");
  p.list=new StarsController.GiftsList(1,89);p.onGiftClick(b);req(shown==0,"wrong peer list blocked");
  p.list=StarsController.slots[1].list;p.onGiftClick(b);req(shown==1,"current attached explicit native route");
 }
 static void duplicateAndEmoji(){
  ProfileGiftsView p=fresh(4);TLRPC.TL_emojiStatusCollectible e=new TLRPC.TL_emojiStatusCollectible();e.collectible_id=1;MessagesController.slots[1].user.emoji_status=e;
  load(p,gift(1,0),gift(2,0),gift(2,0),gift(3,0));req(p.gifts.size()==2,"emoji excluded and duplicate suppressed");uniqueSlots(p);
 }
 static void hiddenGate(ProfileGiftsView p,int gate){switch(gate){
  case 0:p.active=false;break;
  case 1:p.expandProgress=1f;break;
  default:p.collapseProgress=0f;break;
 }}
 static void hiddenStress(int gate,boolean baseline){
  ProfileGiftsView p=fresh(1);load(p,gift(1,0));
  ProfileGiftsView.Gift previous=live(p,1);previous.glassAttached=true;
  p.pressedGift=previous;previous.dragging=true;
  hiddenGate(p,gate);
  for(int n=2;n<=120;n++){
   load(p,gift(n,n));
   p.prepareGiftFrames();
   if(!baseline){
    req(p.gifts.size()==1&&p.oldGifts.isEmpty(),"hidden pinned updates bounded; obsolete snapshot released gate "+gate+" n "+n);
    req(previous.leaving&&previous.starGiftDrawable.detachCount==1&&!previous.starGiftDrawableAttached,"one retired detached item; no pending exit frame");
    req(!previous.releasedWhilePressed&&!p.gifts.contains(previous),"retired held route canceled before shared release");
    if(n==2)req(p.pressedGift==null&&p.canceled==1&&previous.glassReleaseCount==1,"hidden removal cancels gesture and releases existing glass once");
   }
   previous=live(p,n);
  }
  req(p.framePreparations==0,"actual prepare frame gate does not advance hidden exit");
  if(baseline){
   long attached=p.gifts.stream().filter(g->g.starGiftDrawableAttached).count();
   System.out.println("hidden gate "+gate+": one current pin, "+p.gifts.size()+" retained gifts, "+attached+" attached drawables");
  }
  req(p.gifts.size()==1,"hidden reconciliation must not accumulate undrawn retired gifts, gate "+gate);
 }
 static void visibleAndReappear(){
  for(float expand:new float[]{0f,.99f})for(float collapse:new float[]{1f,.001f}){
   ProfileGiftsView p=fresh(1);p.expandProgress=expand;p.collapseProgress=collapse;
   load(p,gift(1,0));ProfileGiftsView.Gift a=live(p,1);a.glassAttached=true;
   load(p,gift(2,0));ProfileGiftsView.Gift b=live(p,2);
   req(a.leaving&&p.gifts.contains(a)&&a.starGiftDrawableAttached&&a.glassReleaseCount==0,"normal/partial visible exit retained");
   p.prepareGiftFrames();req(p.framePreparations==1,"actual prepare frame available for visible/partial exit");
   load(p,gift(1,1));req(live(p,1)==a&&!a.leaving&&a.starGiftDrawableAttached&&a.glassAttached,"visible reappearance retains exact prior fading model");
   p.expandProgress=1f;
   load(p,gift(1,2));req(live(p,1)==a&&a.glassReleaseCount==0&&a.glassAttached,"hidden equal active gift not disposed");
   req(!p.gifts.contains(b)&&b.starGiftDrawable.detachCount==1,"previous visible leaving retired on later fully hidden reconciliation");
  }
 }
 public static void main(String[] args){switch(args[0]){case "same":same();break;case "slots":slots();break;
 case "hidden0":hiddenStress(0,true);break;case "hidden1":hiddenStress(1,true);break;case "hidden2":hiddenStress(2,true);break;
 default:same();slots();removed();spinReconcile();limits();notifications();duplicateAndEmoji();
 for(int gate=0;gate<3;gate++)hiddenStress(gate,false);
 visibleAndReappear();}
 System.out.println("PASS: "+checks+" exact update/clear/click reconciliation assertions; synthetic data only");}
}
'''.replace('METHODS',methods)
with tempfile.TemporaryDirectory() as tmp:
    f=Path(tmp)/'Check.java'
    f.write_text(source)
    subprocess.run([os.environ.get('JAVAC','javac'),'-d',tmp,str(f)],check=True)
    subprocess.run(['java','-cp',tmp,'Check',mode],check=True)
