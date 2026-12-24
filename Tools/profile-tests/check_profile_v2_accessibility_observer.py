#!/usr/bin/env python3
"""Exercise actual V2 screen-reader state observer ownership without layout/draw.

AOSP Android 16 r1 AccessibilityManager.java (official source): default overloads
post callbacks on main handler; dispatch snapshots listener map before posting.
An old queued callback must therefore be rejected after detach/re-attach.
"""
from pathlib import Path
import subprocess
import tempfile

root=Path(__file__).resolve().parents[2]
s=(root/"TMessagesProj/src/main/java/org/telegram/ui/Components/ProfileActionsView.java").read_text()
def extract(sig):
    start=s.index(sig);end=s.index("{",start)+1;depth=1
    while depth:
        depth+=(s[end]=="{")-(s[end]=="}");end+=1
    return s[start:end]
methods="\n".join(extract(sig) for sig in (
 "protected void onAttachedToWindow()",
 "protected void onDetachedFromWindow()",
 "private void startProfileV2AccessibilityObserver()",
 "private void stopProfileV2AccessibilityObserver()",
 "private final class ProfileV2AccessibilityObserver ",
))
harness=r"""
import java.util.*;
class AccessibilityManager {
 interface AccessibilityStateChangeListener{void onAccessibilityStateChanged(boolean enabled);}
 interface TouchExplorationStateChangeListener{void onTouchExplorationStateChanged(boolean enabled);}
 final Set<AccessibilityStateChangeListener> state = new HashSet<>();
 final Set<TouchExplorationStateChangeListener> touch = new HashSet<>();
 boolean enabled=true,exploration=true;
 boolean addAccessibilityStateChangeListener(AccessibilityStateChangeListener x){return state.add(x);}
 boolean addTouchExplorationStateChangeListener(TouchExplorationStateChangeListener x){return touch.add(x);}
 boolean removeAccessibilityStateChangeListener(AccessibilityStateChangeListener x){return state.remove(x);}
 boolean removeTouchExplorationStateChangeListener(TouchExplorationStateChangeListener x){return touch.remove(x);}
 boolean isEnabled(){return enabled;}boolean isTouchExplorationEnabled(){return exploration;}
 void stateChanged(boolean value){enabled=value;for(AccessibilityStateChangeListener x:new HashSet<>(state))x.onAccessibilityStateChanged(value);}
 void explorationChanged(boolean value){exploration=value;for(TouchExplorationStateChangeListener x:new HashSet<>(touch))x.onTouchExplorationStateChanged(value);}
}
class Context {
 static final String ACCESSIBILITY_SERVICE="accessibility";
 AccessibilityManager manager=new AccessibilityManager();
 Object getSystemService(String key){return manager;}
}
class View{
 Context context=new Context(); protected void onAttachedToWindow(){}protected void onDetachedFromWindow(){}
 Context getContext(){return context;}
}
class ObserverCheck extends View {
 boolean v2=true;
 int focus=-1,hover=-1,clears;
 boolean isProfileV2(){return v2;}
 void clearProfileV2Accessibility(){focus=hover=-1;clears++;}
 void resetMenuHighlight(){}
 private ProfileV2AccessibilityObserver profileV2AccessibilityObserver;
""" + methods + r"""
 static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
 public static void main(String[] args){
   ObserverCheck c=new ObserverCheck();AccessibilityManager mgr=c.context.manager;
   c.onAttachedToWindow();check(mgr.state.size()==1&&mgr.touch.size()==1,"register both only once");
   c.onAttachedToWindow();check(mgr.state.size()==1&&mgr.touch.size()==1,"duplicate attach no leak");
   c.focus=1;c.hover=18;
   mgr.explorationChanged(false);
   check(c.focus==-1&&c.hover==-1,"disable exploration clears without draw");
   int cleared=c.clears;
   mgr.explorationChanged(true);check(c.clears==cleared,"enable does not steal focus");
   c.focus=18;c.hover=1;
   mgr.stateChanged(false);check(c.focus==-1&&c.hover==-1,"disable accessibility clears without draw");
   mgr.stateChanged(true);
   c.focus=0;c.hover=0;
   ProfileV2AccessibilityObserver stale=c.profileV2AccessibilityObserver;
   c.onDetachedFromWindow();check(mgr.state.isEmpty()&&mgr.touch.isEmpty()&&c.profileV2AccessibilityObserver==null,"detach unregisters both");
   c.onAttachedToWindow();check(c.profileV2AccessibilityObserver!=stale,"fresh observer identity");
   c.focus=3;c.hover=3;int count=c.clears;
   // Android may already have queued a callback before manager removeListener.
   stale.onAccessibilityStateChanged(false);stale.onTouchExplorationStateChanged(false);
   check(c.focus==3&&c.hover==3&&c.clears==count,"obsolete queued callbacks cannot clear new session");
   c.onDetachedFromWindow();c.onDetachedFromWindow();check(mgr.state.isEmpty()&&mgr.touch.isEmpty(),"idempotent teardown");
   c.v2=false;c.onAttachedToWindow();check(mgr.state.isEmpty()&&mgr.touch.isEmpty(),"legacy not registered");
   c.v2=true;mgr.stateChanged(false);c.focus=1;c.hover=1;c.onAttachedToWindow();
   check(c.focus==-1&&c.hover==-1,"attach already disabled synchronizes state");
   c.onDetachedFromWindow();
   c.context.manager=null;c.onAttachedToWindow();check(c.profileV2AccessibilityObserver==null,"missing service safe");
   System.out.println("PASS: V2 observer both service flags, off/on without draw, duplicate attach, detach exact removal, queued old callback, disabled attach, legacy");
 }
}
"""
with tempfile.TemporaryDirectory() as tmp:
    f=Path(tmp)/"ObserverCheck.java";f.write_text(harness)
    subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main","-d",tmp,str(f)],check=True)
    subprocess.run(["java","-cp",tmp,"ObserverCheck"],check=True)
