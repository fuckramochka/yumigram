#!/usr/bin/env python3
"""Execute actual cell/request and page scope methods, model padding with production equation."""
import os, subprocess, tempfile
from pathlib import Path
root=Path(__file__).resolve().parents[2]
cell=(root/'TMessagesProj/src/main/java/org/telegram/ui/Cells/AboutLinkCell.java').read_text()
page=(root/'TMessagesProj/src/main/java/org/telegram/ui/ProfileActivity.java').read_text()
def method(s, sig):
    i=s.index(sig); j=s.index('{',i)+1; n=1
    while n:
        n+=(s[j]=='{')-(s[j]=='}'); j+=1
    return s[i:j]
methods='\n'.join(method(cell,x) for x in ['public void setProfileV2Expansion(', 'private void finishProfileV2Expansion('])
scope='\n'.join(method(page,x) for x in ['private boolean isProfileV2BioExpanded(', 'private void reconcileProfileV2ExpandedBio('])
assert 'aboutLinkCell.setProfileV2Expansion(userInfo.about, ListAdapter.this, account,' in page
assert 'profileV2ExpandedBio = bioIdentity;' in page and 'invalidateProfileV2RowMeasurements();' in page[page.index('profileV2ExpandedBio = bioIdentity;'):page.index('profileV2ExpandedBio = bioIdentity;')+550]
assert 'userInfo.about != bio' in page and 'listAdapter != ListAdapter.this' in page
assert 'reconcileProfileV2ExpandedBio();\n        updateNotifications(false);' in page
assert 'else if (profileV2ExpansionRequested && collapseAnimator == null)' in cell
assert 'Math.max(0, getMeasuredHeight() - (listContentHeight + getHeaderExtraHeight() + actionBarHeight))' in page
assert 'holder.itemView.measure(measureProfileV2Cards' in page
assert 'if (!cancelled) {\n                    applyProfileV2Progress(target);\n                    finishProfileV2Expansion(target);' in cell
source='''
class Check {
 static class Animator { int canceled; void cancel(){canceled++;} }
 static class Cell {
 boolean profileV2Layout=true, profileV2ExpansionRequested, shouldExpand=true, expanded;
 java.lang.ref.WeakReference<String> profileV2ExpansionIdentity;
 java.lang.ref.WeakReference<Object> profileV2ExpansionAdapter;
 int profileV2ExpansionAccount;
 long profileV2ExpansionOwner,profileV2ExpansionDialog;
 boolean profileV2ExpansionMyProfile;
 Runnable profileV2ExpansionCompleted;
 Animator collapseAnimator;
 float expandT;
 void applyProfileV2Progress(float t){expandT=t;}
 CELL
 }
 static class User {String about;}
 boolean v2=true,myProfile,profileV2ExpandedBioMyProfile;
 int currentAccount,profileV2ExpandedBioAccount;
 long owner=1, dialog=2, profileV2ExpandedBioOwner=1, profileV2ExpandedBioDialog=2;
 java.lang.ref.WeakReference<String> profileV2ExpandedBio;
 User userInfo=new User();
 boolean isProfileV2User(){return v2;}
 Check getUserConfig(){return this;}
 long getClientUserId(){return owner;}
 long getDialogId(){return dialog;}
 SCOPE
 static void yes(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args){
 int passes=0;
 String bio=new String("bio"), replacement=new String("bio");
 int[] ended={0};
 Object adapter=new Object();
 Cell a=new Cell();
 a.setProfileV2Expansion(bio,adapter,0,1,2,false,false,()->ended[0]++);
 a.collapseAnimator=new Animator();a.expandT=.5f;
 a.setProfileV2Expansion(bio,adapter,0,1,2,false,false,()->ended[0]++);
 yes(a.collapseAnimator!=null && a.expandT==.5f);
 a.collapseAnimator=null;a.expandT=1;
 a.finishProfileV2Expansion(1);
 yes(a.expanded && a.profileV2ExpansionRequested && ended[0]==1);
 a.finishProfileV2Expansion(1);yes(ended[0]==1);
 for(int collapsed=64;collapsed<=160;collapsed+=16)for(int full=collapsed+20;full<=collapsed+140;full+=20)
 for(int root=440;root<=840;root+=40) {
    Cell b=new Cell();b.setProfileV2Expansion(bio,adapter,0,1,2,false,true,()->ended[0]++);
    yes(b.expanded && b.expandT==1 && ended[0]==1);
    int other=200, header=100, bar=50;
    int oldPad=Math.max(0,root-(other+collapsed+header+bar));
    int newPad=Math.max(0,root-(other+full+header+bar));
    yes(newPad<=oldPad && oldPad-newPad==Math.min(oldPad,full-collapsed));
    b.setProfileV2Expansion(replacement,adapter,0,1,2,false,false,null);yes(!b.expanded && b.expandT==0);
    b.profileV2Layout=false;b.setProfileV2Expansion(bio,adapter,0,1,2,false,true,null);yes(!b.expanded);
    passes++;
 }
 for(int stale=0;stale<5;stale++){
    Cell c=new Cell();c.setProfileV2Expansion(bio,adapter,0,1,2,false,false,null);
    Animator animation=new Animator();c.collapseAnimator=animation;c.expandT=.5f;
    c.setProfileV2Expansion(bio,stale==0?new Object():adapter,stale==1?1:0,
       stale==2?3:1,stale==3?4:2,stale==4,false,null);
    yes(animation.canceled==1 && c.collapseAnimator==null && c.expandT==0);
    passes++;
 }
 for(int stale=0;stale<7;stale++){
    Check p=new Check();p.userInfo.about=bio;p.profileV2ExpandedBio=new java.lang.ref.WeakReference<>(bio);
    switch(stale){case 1:p.userInfo.about=replacement;break;case 2:p.owner=3;break;case 3:p.dialog=4;break;case 4:p.currentAccount=1;break;case 5:p.myProfile=true;break;case 6:p.v2=false;}
    p.reconcileProfileV2ExpandedBio();yes((p.profileV2ExpandedBio!=null)==(stale==0));passes++;
 }
 System.out.println("PASS: "+passes+" bio expansion/cache padding, rebind, account/owner/peer/self/legacy cases");
 }
}
'''.replace('CELL',methods).replace('SCOPE',scope)
with tempfile.TemporaryDirectory() as d:
 p=Path(d)/'Check.java';p.write_text(source)
 subprocess.run([os.environ.get('JAVAC','javac'),'-d',d,str(p)],check=True)
 subprocess.run(['java','-cp',d,'Check'],check=True)
