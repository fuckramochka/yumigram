#!/usr/bin/env python3
"""Execute actual bound V2 image and existing row guard methods, no account or native action."""
from pathlib import Path
import os, subprocess, tempfile
root=Path(__file__).resolve().parents[2]
profile=(root/'TMessagesProj/src/main/java/org/telegram/ui/ProfileActivity.java').read_text()
def method(sig):
    a=profile.index(sig); b=profile.index('{',a)+1; depth=1
    while depth:
        depth+=(profile[b]=='{')-(profile[b]=='}');b+=1
    return profile[a:b]
assert 'bindProfileV2DetailImageClick(detailCell, this, position, true)' in profile
assert 'bindProfileV2DetailImageClick(detailCell, this, position, false)' in profile
assert 'cell.getImageView().callOnClick();' in profile
assert 'isProfileV2User() && (userInfo == null || userInfo.note == null)' in profile
assert 'detailCell.setImage(null);\n                            detailCell.setImageClickListener(null);\n                            detailCell.setTextAndValue("", getString(R.string.ProfileNotes), false);' in profile
source='''
class Scope {
 static class UserConfig {
   static int selectedAccount;
   long uid=1;
   long getClientUserId(){return uid;}
 }
 static class View {
   interface OnClickListener {void onClick(View view);}
   Object parent,tag;
   static final int VISIBLE=0;
   boolean shown=true,clickable=true,enabled=true,focused=true;
   int windowVisibility=VISIBLE;
   float alpha=1f;
   boolean hasWindowFocus(){return focused;}
   int getWindowVisibility(){return windowVisibility;}
   float getAlpha(){return alpha;}
   Object getParent(){return parent;}
   Object getTag(){return tag;}
   boolean isShown(){return shown;}
   boolean isClickable(){return clickable;}
   boolean isEnabled(){return enabled;}
 }
 static class TextDetailCell extends View {
   View image=new View();
   boolean drawable=true;
   TextDetailCell(){image.parent=this;}
   View getImageView(){return image;}
   boolean hasImage(){return drawable;}
 }
 static class ListAdapter {}
 static class RecyclerListView {
   ListAdapter adapter;
   boolean pending,computing,attached=true;
   float alpha=1f;
   float getAlpha(){return alpha;}
   int position=5;
   boolean hasPendingAdapterUpdates(){return pending;}
   boolean isComputingLayout(){return computing;}
   boolean isAttachedToWindow(){return attached;}
   ListAdapter getAdapter(){return adapter;}
   int getChildAdapterPosition(View v){return position;}
 }
 boolean v2=true,myProfile,eligible=true;
 boolean fullyVisible=true,paused,transitionAnimationInProress;
 Object activity=new Object();
 boolean isPaused(){return paused;}
 Object getParentActivity(){return activity;}
 int birthdayRow=5,usernameRow=6,rowCount=9,currentAccount;
 long dialog=7;
 UserConfig config=new UserConfig();
 RecyclerListView listView=new RecyclerListView();
 ListAdapter listAdapter=new ListAdapter();
 int routed,refresh;
 Scope(){listView.adapter=listAdapter;}
 boolean isProfileV2User(){return v2;}
 UserConfig getUserConfig(){return config;}
 long getDialogId(){return dialog;}
 Object getProfileV2GiftInfo(){return this;}
 boolean isProfileV2BirthdayGiftEligible(Object f){return eligible;}
 void refreshProfileV2GiftAvailability(){refresh++;}
 void onTextDetailCellImageClicked(View v){routed++;}
 METHODS
 public static void main(String[] args){
 int count=0;
 for(boolean birthday:new boolean[]{false,true})for(int stale=0;stale<31;stale++){
   Scope p=new Scope(); UserConfig.selectedAccount=0;
   TextDetailCell cell=new TextDetailCell();cell.parent=p.listView;
   int pos=birthday?p.birthdayRow:p.usernameRow;
   cell.tag=pos;p.listView.position=pos;
   View.OnClickListener click=p.bindProfileV2DetailImageClick(cell,p.listAdapter,pos,birthday);
   View actual=cell.image;
   switch(stale){
    case 1: p.config.uid=2;break; // same slot, same row, replaced owner
    case 2: p.currentAccount=1;UserConfig.selectedAccount=1;break;
    case 3: UserConfig.selectedAccount=1;break;
    case 4: p.dialog=8;break;
    case 5: p.listView=new RecyclerListView();break;
    case 6: p.listAdapter=new ListAdapter();break;
    case 7: p.listView.adapter=new ListAdapter();break;
    case 8: p.listView.attached=false;break;
    case 9: p.listView.pending=true;break;
    case 10:p.listView.computing=true;break;
    case 11:cell.parent=new RecyclerListView();break;
    case 12:cell.image.parent=new TextDetailCell();break;
    case 13:cell.tag=4;break;
    case 14:p.listView.position=4;break;
    case 15:cell.image.shown=false;break;
    case 16:cell.image.clickable=false;break;
    case 17:cell.image.enabled=false;break;
    case 18:cell.drawable=false;break;
    case 19:actual=new View();break;
    case 20:if(birthday)p.birthdayRow=4;else p.usernameRow=4;break;
    case 21:p.v2=false;break;
    case 22:p.fullyVisible=false;break;
    case 23:p.paused=true;break; // attached but Activity paused
    case 24:p.activity=null;break;
    case 25:p.transitionAnimationInProress=true;break;
    case 26:cell.image.focused=false;break;
    case 27:cell.image.windowVisibility=8;break;
    case 28:cell.image.alpha=0f;break;
    case 29:cell.alpha=0f;break;
    case 30:p.listView.alpha=0f;break;
   }
   click.onClick(actual);
   if(p.routed!=(stale==0?1:0))throw new AssertionError("stale="+stale+" birthday="+birthday);
   count++;
 }
 Scope p=new Scope();UserConfig.selectedAccount=0;
 TextDetailCell cell=new TextDetailCell();cell.tag=5;cell.parent=p.listView;
 var click=p.bindProfileV2DetailImageClick(cell,p.listAdapter,5,true);
 p.eligible=false;click.onClick(cell.image);
 if(p.routed!=0||p.refresh!=1)throw new AssertionError("stale entitlement");
 p.eligible=true;click.onClick(cell.image);
 if(p.routed!=1)throw new AssertionError("fresh gift");
 // Old gift holder now bound to QR, same numeric row; old listener cannot route it.
 p.birthdayRow=6;p.usernameRow=5;
 click.onClick(cell.image);if(p.routed!=1)throw new AssertionError("role changed, index preserved");
 var qr=p.bindProfileV2DetailImageClick(cell,p.listAdapter,5,false);
 qr.onClick(cell.image);if(p.routed!=2)throw new AssertionError("fresh QR");
 p.myProfile=true;qr.onClick(cell.image);if(p.routed!=2)throw new AssertionError("own QR action");
 p.myProfile=false;p.paused=true;qr.onClick(cell.image);if(p.routed!=2)throw new AssertionError("covered attached pane");
 p.paused=false;p.fullyVisible=false;qr.onClick(cell.image);if(p.routed!=2)throw new AssertionError("hidden pane");
 p.fullyVisible=true;qr.onClick(cell.image);if(p.routed!=3)throw new AssertionError("resumed visible QR route");
 System.out.println("PASS: "+count+" bound image scope cases + stale entitlement, fresh native routes, same-index role recycling, pause/hidden/resume");
 }
}
'''.replace('METHODS',method('private View.OnClickListener bindProfileV2DetailImageClick(')+'\n'+method('private boolean isProfileRowClickValid('))
with tempfile.TemporaryDirectory() as d:
    f=Path(d)/'Scope.java';f.write_text(source)
    subprocess.run([os.environ.get('JAVAC','javac'),'-d',d,str(f)],check=True)
    subprocess.run(['java','-cp',d,'Scope'],check=True)
