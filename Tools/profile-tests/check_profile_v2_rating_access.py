#!/usr/bin/env python3
"""Exact V2 rating eligibility, visibility and native touch policy (host, not Android UI)."""
from tl_fixture_aliases import normalize_tl_fixture_names
from pathlib import Path
import subprocess, tempfile
root=Path(__file__).resolve().parents[2]
p=normalize_tl_fixture_names((root/'TMessagesProj/src/main/java/org/telegram/ui/ProfileActivity.java').read_text())
def method(signature):
    i=p.index(signature); start=p.index('{',i); j=start+1; depth=1
    while depth:
        depth+=(p[j]=='{')-(p[j]=='}'); j+=1
    return p[i:j]
methods='\n'.join(method(x) for x in ('private void checkStarRatingVisible()', 'private boolean isProfileV2RatingCurrent()', 'private void refreshProfileRating()', 'private boolean hitProfileV2RatingInHeader('))
# Real source creation/action/refresh hook checks: no fake rating row or separate sheet.
assert 'private final static int view_rating = 49;' in p
assert 'otherItem.addSubItem(view_rating, R.drawable.filled_rating_crown, getString(R.string.StarRatingTitle));' in p
assert 'if (isProfileV2RatingCurrent()) showStarRatingBottomSheet(null);' in p
assert p.index('avatarContainer2.addView(giftsView,') < p.index('ratingView.bringToFront();')
assert 'this != ratingView || !hitProfileV2RatingInHeader(getX() + event.getX(), getY() + event.getY())' in p
assert '&& hitProfileV2RatingInHeader(ev.getX(), ev.getY())' in p
assert 'view == ratingView && isProfileV2RatingCurrent()' in p
assert p.count('refreshProfileRating();') >= 3
assert 'profileV2RatingOwner = getUserConfig().getClientUserId();' in p and 'profileV2RatingOwner = 0;' in p
assert '&& (isProfileV2User() || imageUpdater == null || setAvatarRow == -1);' in p
assert 'isProfileV2User() && !isProfileV2RatingCurrent())' in method('private void showStarRatingBottomSheet(')
source=r'''
class RatingAccessCheck {
 static int checks;
 static final int view_rating=49;
 static class View {static final int IMPORTANT_FOR_ACCESSIBILITY_YES=1,IMPORTANT_FOR_ACCESSIBILITY_NO=2;}
 static class StarRatingView {
  boolean enabled,clickable,shown=true,focusable; int importance;
  float alpha=1f, factor=1f,x=80,y=160; int width=32,height=32;
  Object data;
  void set(Object o){data=o;}
  void setVisibility(boolean v){enabled=clickable=v && data!=null;}
  void setFocusable(boolean v){focusable=v;}
  void setImportantForAccessibility(int i){importance=i;}
  boolean isEnabled(){return enabled;} boolean isClickable(){return clickable;}
  boolean isShown(){return shown;} float getAlpha(){return alpha;}
  float getVisibilityFactor(){return factor;}
  float getX(){return x;} float getY(){return y;} int getWidth(){return width;} int getHeight(){return height;}
 }
 static class UserFull {long id; Object stars_rating; UserFull(long id,Object rating){this.id=id;this.stars_rating=rating;}}
 static class Menu {boolean exists=true,shown;boolean hasSubItem(int id){return exists && id==49;}void setSubItemShown(int id,boolean show){if(id!=49)throw new AssertionError();shown=show;}}
 static class Account {long owner=42;long getClientUserId(){return owner;}}
 static class Container {int getWidth(){return 320;}}
 final Account config=new Account(); Account getUserConfig(){return config;}
 boolean v2=true,isProfileV2User(){return v2;}
'''.replace(' boolean v2=true,isProfileV2User(){return v2;}',' boolean v2=true; boolean isProfileV2User(){return v2;}')+r'''
 int profileV2RatingAccount=1,currentAccount=1; long profileV2RatingOwner=42,userId=42;
 UserFull userInfo=new UserFull(42,new Object()); StarRatingView ratingView=new StarRatingView(); Menu otherItem=new Menu();
 boolean mediaHeaderVisible,isStarRatingVisible1=true,profileV2DockedTitleClip,openAnimationInProgress,isPulledDown;
 float headerTitlesAlpha=1f,currentExpandAnimatorValue=0f;
 final Container avatarContainer2=new Container();float getProfileV2TitleRoomLeft(){return 90;}float getProfileV2TitleRoomRight(int viewport){return viewport-70;}
 METHODS
 static void check(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
 public static void main(String[] args){
  for(long peer:new long[]{42,99}){
   RatingAccessCheck p=new RatingAccessCheck(); p.userId=peer;p.userInfo=new UserFull(peer,new Object());p.refreshProfileRating();
   check(p.isProfileV2RatingCurrent(),"own or other current server rating");
   check(p.otherItem.shown && p.ratingView.enabled&&p.ratingView.focusable,"menu and badge available");
   check(p.hitProfileV2RatingInHeader(96,176),"actual badge accepts down");
   check(!p.hitProfileV2RatingInHeader(112,176)&&!p.hitProfileV2RatingInHeader(79,176)&&!p.hitProfileV2RatingInHeader(96,192),"outside badge no interception");
   p.mediaHeaderVisible=true;p.refreshProfileRating();
   check(p.otherItem.shown&&!p.ratingView.enabled&&!p.hitProfileV2RatingInHeader(96,176),"collapsed/media native menu fallback, no invisible target");
   p.mediaHeaderVisible=false;p.isStarRatingVisible1=false;p.refreshProfileRating();
   check(p.otherItem.shown&&!p.ratingView.enabled,"hidden title leaves menu route");
   p.isStarRatingVisible1=true;p.refreshProfileRating();p.profileV2DockedTitleClip=true;
   check(!p.hitProfileV2RatingInHeader(84,176)&&p.hitProfileV2RatingInHeader(96,176),"clipping follows badge draw bounds");
   p.openAnimationInProgress=true;check(p.hitProfileV2RatingInHeader(84,176),"transition unclipped");
   p.openAnimationInProgress=false;p.profileV2DockedTitleClip=false;p.ratingView.alpha=0;
   check(!p.hitProfileV2RatingInHeader(96,176),"backward hidden alpha");p.ratingView.alpha=1;p.headerTitlesAlpha=0;
   check(!p.hitProfileV2RatingInHeader(96,176),"hidden titles cannot intercept");p.headerTitlesAlpha=1;p.ratingView.factor=0;
   check(!p.hitProfileV2RatingInHeader(96,176),"invisible animator factor");
   p.ratingView.factor=1;p.ratingView.shown=false;check(!p.hitProfileV2RatingInHeader(96,176),"detached/hidden child");p.ratingView.shown=true;
   p.userInfo.stars_rating=null;p.refreshProfileRating();check(!p.otherItem.shown && !p.ratingView.enabled && p.ratingView.data==null,"server absence is not invented");
   p.userInfo=new UserFull(peer,new Object());p.refreshProfileRating();check(p.otherItem.shown&&p.ratingView.enabled,"late server data reaches existing menu and badge");
   p.userInfo=new UserFull(peer+1,new Object());p.refreshProfileRating();check(!p.otherItem.shown&&p.ratingView.data==null,"other peer not reused");
   p.userInfo=new UserFull(peer,new Object());p.currentAccount=2;p.refreshProfileRating();check(!p.otherItem.shown&&!p.ratingView.enabled,"account slot mismatch");
   p.currentAccount=1;p.config.owner=43;p.refreshProfileRating();check(!p.otherItem.shown&&!p.ratingView.enabled,"retired account owner");
   p.config.owner=42;p.profileV2RatingOwner=0;p.refreshProfileRating();check(!p.otherItem.shown&&!p.ratingView.enabled,"destroyed fragment owner");
  }
  RatingAccessCheck legacy=new RatingAccessCheck();legacy.v2=false;legacy.refreshProfileRating();
  check(legacy.ratingView.enabled&&!legacy.otherItem.shown&&!legacy.hitProfileV2RatingInHeader(96,176),"legacy native rating path unchanged");
  System.out.println("PASS "+checks+" actual extracted rating access checks + source route wiring");
 }
}
'''.replace('METHODS',methods)
with tempfile.TemporaryDirectory() as work:
    java=Path(work)/'RatingAccessCheck.java';java.write_text(source)
    subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-d',work,str(java)],check=True)
    subprocess.run(['java','-cp',work,'RatingAccessCheck'],check=True)

# Test UserFull replacement through music and note notifications using actual source branches.
music = method("else if (id == NotificationCenter.profileMusicUpdated)").split("{",1)[1][:-1]
note = method("if (v2NoteMenu) {\n                        ProfileActivity.this.userInfo = userInfo;")
i = p.index(note) + len(note)
tail = p[i:].lstrip()
assert tail.startswith("else {")
n = tail.index("{") + 1
depth = 1
while depth:
    depth += (tail[n] == "{") - (tail[n] == "}")
    n += 1
note += " " + tail[:n]
refresh_methods = "\n".join(method(x) for x in ("private void checkStarRatingVisible()", "private boolean isProfileV2RatingCurrent()", "private void refreshProfileRating()"))
replacement_source = r'''class ProfileActivity {
 static class View { static final int IMPORTANT_FOR_ACCESSIBILITY_YES=1, IMPORTANT_FOR_ACCESSIBILITY_NO=2; }
 static class StarRatingView { Integer data; boolean enabled, clickable, focusable; int importance; void set(Integer r){data=r;} void setVisibility(boolean v){enabled=clickable=v&&data!=null;} void setFocusable(boolean v){focusable=v;} void setImportantForAccessibility(int v){importance=v;} }
 static class TLRPC { static class UserFull {long id; Integer stars_rating; UserFull(long i,Integer s){id=i;stars_rating=s;} } }
 static class Menu {boolean exists=true,shown;boolean hasSubItem(int id){return exists&&id==view_rating;}void setSubItemShown(int id,boolean v){shown=v;}}
 static class Config {long owner=42;long getClientUserId(){return owner;}}
 static class Controller {TLRPC.UserFull next; TLRPC.UserFull getUserFull(long id){return next;}}
 static class ListView {boolean isComputingLayout(){return false;}void post(Runnable r){r.run();}}
 static class Adapter {int changes,removed;void notifyDataSetChanged(){changes++;}void notifyItemRemoved(int p){removed++;}}
 static final int view_rating=49;
 boolean v2=true,mediaHeaderVisible,isStarRatingVisible1=true;
 int currentAccount=1,profileV2RatingAccount=1,rows,selected,animated;
 long profileV2RatingOwner=42,userId=42;
 Config config=new Config(); Controller controller=new Controller();
 StarRatingView ratingView=new StarRatingView(); Menu otherItem=new Menu(); ListView listView=null; Adapter listAdapter=new Adapter(); TLRPC.UserFull userInfo;
 boolean isProfileV2User(){return v2;}Config getUserConfig(){return config;}Controller getMessagesController(){return controller;}long getDialogId(){return userId;}
 void updateRowsIds(){rows++;}void updateSelectedMediaTabText(){selected++;}void updateListAnimated(boolean b){animated++;}
 METHODS
 void musicEvent(Object... args){MUSIC}
 void noteEvent(boolean v2NoteMenu,TLRPC.UserFull userInfo,int position){NOTE}
 void initial(long peer,Integer rating){userId=peer; userInfo=new TLRPC.UserFull(peer,rating);refreshProfileRating();}
 static boolean eq(Object a,Object b){return java.util.Objects.equals(a,b);}
 static int checkCount, failures;
 static void check(boolean b,String why){checkCount++;if(!b){failures++;System.out.println("FAIL:"+why);}}
 public static void main(String[] args){
   for(long peer:new long[]{42,99}){
    ProfileActivity x=new ProfileActivity();x.initial(peer,null);x.controller.next=new TLRPC.UserFull(peer,7);x.musicEvent(peer);
    check(eq(x.ratingView.data,7)&&x.ratingView.enabled&&x.otherItem.shown,"music absent-to-present "+peer);
    check(x.rows==1&&x.selected==1&&x.listAdapter.changes==1,"music native rows unchanged "+peer);
    x.initial(peer,7);x.controller.next=new TLRPC.UserFull(peer,11);x.musicEvent(peer);check(eq(x.ratingView.data,11)&&x.otherItem.shown,"music changed level "+peer);
    x.initial(peer,11);x.controller.next=new TLRPC.UserFull(peer,null);x.musicEvent(peer);check(x.ratingView.data==null&&!x.ratingView.enabled&&!x.otherItem.shown,"music present-to-absent "+peer);
    x.initial(peer,4);x.controller.next=null;x.musicEvent(peer);check(eq(x.ratingView.data,4)&&x.otherItem.shown,"null fetch preserves prior "+peer);
    x.controller.next=new TLRPC.UserFull(peer,9);x.musicEvent(peer+1);check(eq(x.ratingView.data,4),"wrong notification peer ignored "+peer);
    x.initial(peer,4);x.controller.next=new TLRPC.UserFull(peer+1,9);x.musicEvent(peer);check(x.ratingView.data==null&&!x.otherItem.shown,"wrong fetched peer hides "+peer);
    x.initial(peer,4);x.config.owner=999;x.controller.next=new TLRPC.UserFull(peer,9);x.musicEvent(peer);check(x.ratingView.data==null&&!x.otherItem.shown,"retired owner hides "+peer);x.config.owner=42;
    x.initial(peer,null);x.noteEvent(true,new TLRPC.UserFull(peer,18),4);check(eq(x.ratingView.data,18)&&x.otherItem.shown,"note absent-to-present "+peer);
    x.initial(peer,18);x.noteEvent(true,new TLRPC.UserFull(peer,21),4);check(eq(x.ratingView.data,21)&&x.otherItem.shown,"note changed level "+peer);
    x.initial(peer,21);x.noteEvent(true,new TLRPC.UserFull(peer,null),4);check(x.ratingView.data==null&&!x.otherItem.shown,"note present-to-absent "+peer);
    check(x.animated==3,"v2 note list refresh untouched "+peer);
  }
  ProfileActivity x=new ProfileActivity();x.v2=false;x.initial(42,3);x.controller.next=new TLRPC.UserFull(42,9);x.musicEvent(42L);check(eq(x.ratingView.data,3)&&x.userInfo.stars_rating==9&&!x.otherItem.shown,"legacy music remains original refresh behavior");
  x.noteEvent(false,new TLRPC.UserFull(42,18),4);check(x.listAdapter.removed==1&&x.userInfo.stars_rating==9,"legacy note else unchanged");
  if(failures!=0) throw new AssertionError(failures+" failures");
  System.out.println("PASS "+checkCount+" rating replacement checks");
 }
}'''.replace("METHODS", refresh_methods).replace("MUSIC", music).replace("NOTE", note)
with tempfile.TemporaryDirectory() as work:
    java = Path(work)/"ProfileActivity.java"; java.write_text(replacement_source)
    subprocess.run(["java", "-m", "jdk.compiler/com.sun.tools.javac.Main", "-d", work, str(java)], check=True)
    subprocess.run(["java", "-cp", work, "ProfileActivity"], check=True)
