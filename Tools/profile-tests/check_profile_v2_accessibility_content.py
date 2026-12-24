#!/usr/bin/env python3
"""Verify virtual node cache invalidation for V2 text and ordered-child changes.

AndroidX customview 1.2.0 ExploreByTouchHelper.invalidateRoot /
invalidateVirtualView require these events for changed child/property data.
Source-extracted host fixture (not an Android screen-reader test).
"""
from pathlib import Path
import subprocess
import tempfile
root=Path(__file__).resolve().parents[2]
s=(root/"TMessagesProj/src/main/java/org/telegram/ui/Components/ProfileActionsView.java").read_text()
def method(sig):
    start=s.index(sig);end=s.index("{",start)+1;depth=1
    while depth:
        depth+=(s[end]=="{")-(s[end]=="}");end+=1
    return s[start:end]
methods="\n".join(method(sig) for sig in (
 "private boolean profileV2ActionOrderChanged(",
 "private void dispatchProfileV2AccessibilityStructureChange(",
 "private void notifyProfileV2AccessibilityLabelChange(",
 "private void notifyProfileV2AccessibilityChange(",
 "public void setNotifications(",
))
methods=methods.replace("android.widget.Button.class.getName()", "Button.class.getName()")
draw=method("protected void onDraw(")
apply=method("private void applyVisibleActions(")
assert draw.index("lastAction = newLastAction;") < draw.index("dispatchProfileV2AccessibilityStructureChange();")
assert apply.index("profileV2ActionOrderChanged(out)") < apply.index("a.delete();")
assert apply.index("actions.addAll(out);") < apply.index("pruneProfileV2Accessibility();")
assert s.count("profileV2AccessibilityStructureDirty = true;")==1
assert s.count("dispatchProfileV2AccessibilityStructureChange();")==1
harness=r"""
import java.util.*;
class Button {}
class AccessibilityNodeProvider {static final int HOST_VIEW_ID=-1;}
class AccessibilityEvent{
 static final int TYPE_WINDOW_CONTENT_CHANGED=2048,CONTENT_CHANGE_TYPE_SUBTREE=1,CONTENT_CHANGE_TYPE_TEXT=2;
 int source,changes,type;
 ArrayList<CharSequence> text=new ArrayList<>();
 static AccessibilityEvent obtain(int type){AccessibilityEvent e=new AccessibilityEvent();e.type=type;return e;}
 void setSource(Object self){source=-1;}void setSource(Object self,int id){source=id;}
 void setClassName(CharSequence x){}void setPackageName(CharSequence x){}void setEnabled(boolean x){}
 List<CharSequence> getText(){return text;}
 void setContentChangeTypes(int flags){changes=flags;}
}
class AccessibilityManager{boolean enabled=true;boolean isEnabled(){return enabled;}}
class Context {
 static final String ACCESSIBILITY_SERVICE="accessibility"; AccessibilityManager manager=new AccessibilityManager();
 String getPackageName(){return "fixture";}
 Object getSystemService(String service){return manager;}
}
class TextUtils{static boolean equals(CharSequence a,CharSequence b){return Objects.equals(a,b);}}
class RectF {}
class ProfileA11yContentCheck {
 boolean profileV2=true,profileV2AccessibilityStructureDirty,isNotificationsEnabled;
 static final int KEY_NOTIFICATION=1;
 class Action {
   int key;boolean isDeleted,isDeleting,visible=true;CharSequence accessibilityText;
   Action(int key,String label){this.key=key;accessibilityText=label;}
 }
 ArrayList<Action> actions=new ArrayList<>();
 Set<Integer> allAvailableActions=new HashSet<>();
 final RectF inputBounds=new RectF();
 Context ctx=new Context();
 List<AccessibilityEvent> events=new ArrayList<>();
 Parent parent=new Parent();
 class Parent {
   boolean requestSendAccessibilityEvent(ProfileA11yContentCheck host,AccessibilityEvent event){
     events.add(event);
     // Real event delivery may query us synchronously/reenter before draw finishes.
     // A one-shot dirty flag must already have been consumed.
     dispatchProfileV2AccessibilityStructureChange();
     return true;
   }
 }
 Context getContext(){return ctx;}
 Parent getParent(){return parent;}
 void onInitializeAccessibilityEvent(AccessibilityEvent e){}
 boolean isProfileV2(){return profileV2;}
 boolean actionInputBounds(Action a,RectF b){return a!=null&&a.visible&&!a.isDeleting&&!a.isDeleted;}
 Action find(int key){for(Action a:actions)if(a.key==key&&!a.isDeleting&&!a.isDeleted)return a;return null;}
 void updateNotification(Action a,boolean animated){a.accessibilityText=isNotificationsEnabled?"Mute":"Unmute";}
 void invalidate(){}void applyVisibleActions(){}
""" + methods + r"""
 static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
 void commit(Action... next){
   ArrayList<Action> list=new ArrayList<>(Arrays.asList(next));
   if(isProfileV2()&&profileV2ActionOrderChanged(list))profileV2AccessibilityStructureDirty=true;
   actions.clear();actions.addAll(list);
 }
 void event(int idx,int id,int flags,String text){
   AccessibilityEvent e=events.get(idx);
   check(e.type==AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED&&e.source==id&&e.changes==flags,"event id/flags");
   if(text!=null)check(e.text.size()==1&&text.contentEquals(e.text.get(0)),"current label");
 }
 public static void main(String[] args){
   ProfileA11yContentCheck c=new ProfileA11yContentCheck();
   Action message=c.new Action(0,"Message"),notification=c.new Action(1,"Unmute"),more=c.new Action(18,"More"),gift=c.new Action(3,"Gift");
   c.commit(message,notification,more);
   check(c.events.isEmpty(),"no event before new bounds/layout");
   c.dispatchProfileV2AccessibilityStructureChange();
   c.event(0,-1,AccessibilityEvent.CONTENT_CHANGE_TYPE_SUBTREE,null);
   for(int i=0;i<20;i++)c.dispatchProfileV2AccessibilityStructureChange();
   check(c.events.size()==1,"no draw churn/reentry");
   c.commit(message,notification,more);c.dispatchProfileV2AccessibilityStructureChange();
   check(c.events.size()==1,"same keys no event");
   c.setNotifications(true);
   c.event(1,KEY_NOTIFICATION,AccessibilityEvent.CONTENT_CHANGE_TYPE_TEXT,"Mute");
   c.setNotifications(true);
   check(c.events.size()==2,"same label no event");
   c.setNotifications(false);
   c.event(2,KEY_NOTIFICATION,AccessibilityEvent.CONTENT_CHANGE_TYPE_TEXT,"Unmute");
   c.commit(message,notification,gift,more);
   c.commit(message,notification,more,gift);
   check(c.events.size()==3,"coalesced until next draw");
   c.dispatchProfileV2AccessibilityStructureChange();
   c.event(3,-1,AccessibilityEvent.CONTENT_CHANGE_TYPE_SUBTREE,null);
   gift.isDeleting=true;
   // A departing row is not a virtual child even while its drawing animates.
   c.commit(message,notification,more);
   c.dispatchProfileV2AccessibilityStructureChange();
   check(c.events.size()==4,"already-deleting rows ignored");
   gift.isDeleting=false;c.commit(message,notification,more,gift);c.dispatchProfileV2AccessibilityStructureChange();
   c.event(4,-1,AccessibilityEvent.CONTENT_CHANGE_TYPE_SUBTREE,null);
   c.commit(message,notification,more);c.dispatchProfileV2AccessibilityStructureChange();
   c.event(5,-1,AccessibilityEvent.CONTENT_CHANGE_TYPE_SUBTREE,null);
   Action stop=c.new Action(13,"Stop"),restart=c.new Action(19,"Restart");
   c.commit(message,notification,stop);c.dispatchProfileV2AccessibilityStructureChange();
   c.commit(message,notification,restart);c.dispatchProfileV2AccessibilityStructureChange();
   c.event(6,-1,AccessibilityEvent.CONTENT_CHANGE_TYPE_SUBTREE,null);
   c.event(7,-1,AccessibilityEvent.CONTENT_CHANGE_TYPE_SUBTREE,null);
   notification.visible=false;c.setNotifications(true);
   check(c.events.size()==8,"hidden text change no event");
   notification.visible=true;c.ctx.manager.enabled=false;c.setNotifications(false);
   c.commit(message,notification,more);c.dispatchProfileV2AccessibilityStructureChange();
   check(c.events.size()==8&&!c.profileV2AccessibilityStructureDirty,"disabled service no event/pending churn");
   c.ctx.manager.enabled=true;c.profileV2=false;c.setNotifications(true);
   c.commit(message,notification,gift);c.dispatchProfileV2AccessibilityStructureChange();
   check(c.events.size()==8,"legacy unchanged");
   System.out.println("PASS: exact V2 notification label invalidation, ordered active subtree changes, one post-layout event, reentrancy, hidden/disabled service, legacy");
 }
}
"""
with tempfile.TemporaryDirectory() as tmp:
    f=Path(tmp)/"ProfileA11yContentCheck.java";f.write_text(harness)
    subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main","-d",tmp,str(f)],check=True)
    subprocess.run(["java","-cp",tmp,"ProfileA11yContentCheck"],check=True)
