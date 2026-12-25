#!/usr/bin/env python3
"""Exact V2 rating eligibility, visibility and native touch policy (host, not Android UI)."""
from pathlib import Path
import subprocess, tempfile
root=Path(__file__).resolve().parents[2]
p=(root/'TMessagesProj/src/main/java/org/telegram/ui/ProfileActivity.java').read_text()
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
