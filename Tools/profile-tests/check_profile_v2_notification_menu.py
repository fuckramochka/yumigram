#!/usr/bin/env python3
"""Run actual notification popup construction with the V2 menu visibility state.

Requires the ProfileV2MenuHighlight part of the preceding More-menu patch.
"""
from pathlib import Path
import re
import subprocess
import tempfile

root = Path(__file__).resolve().parents[2]
components = root / "TMessagesProj/src/main/java/org/telegram/ui/Components"
source = (components / "ChatNotificationsPopupWrapper.java").read_text()
profile = (components.parent / "ProfileActivity.java").read_text()
assert re.search(r"if \(fromActions && isProfileV2User\(\) && actionsView != null\)\s*\{.*?source\.highlightOpenMenuAction\(ProfileActionsView\.KEY_NOTIFICATION,\s*chatNotificationsPopupWrapper\.showAsOptions\(ProfileActivity\.this, view, x, y, true,\s*source::refreshMenuHighlight\)\);", profile, re.S)
assert "chatNotificationsPopupWrapper.showAsOptions(ProfileActivity.this, view, x, y, fromActions);" in profile
# The direct unmute/no-popup branch must return before any V2 menu highlight.
assert re.search(r"if \(fromActions && \(isTopic \|\| isCurrentMuted\)\)\s*\{.*?actionsView\.setNotifications\(!newMuted\);\s*return;", profile, re.S)

def method(signature):
    start = source.index(signature)
    end = start + len(signature)
    depth = 1
    while depth:
        ch = source[end]
        depth += (ch == "{") - (ch == "}")
        end += 1
    return source[start:end]

old_method = method("    public void showAsOptions(BaseFragment parentFragment, View anchorView, float touchedX, float touchedY, boolean fromProfileActions) {")
new_method = method("    public BooleanSupplier showAsOptions(BaseFragment parentFragment, View anchorView, float touchedX, float touchedY,\n                                         boolean fromProfileActions, Runnable onMenuDismissed) {")

fixture = """
package org.telegram.ui.Components;
import java.util.function.BooleanSupplier;
public class ProfileV2NotificationMenuCheck {
    static class View {
        View parent;
        float x,y;
        View(){}
        View(View parent,float x,float y){this.parent=parent;this.x=x;this.y=y;}
        View getParent(){return parent;}
        float getX(){return x;}
        float getY(){return y;}
        void setFocusableInTouchMode(boolean v){}
        static class MeasureSpec {
            static final int AT_MOST=1;
            static int makeMeasureSpec(int size,int mode){return size;}
        }
    }
    static class WindowLayout extends View {
        void measure(int x,int y){}
        int getMeasuredWidth(){return 100;}
        int getMeasuredHeight(){return 50;}
    }
    static class BaseFragment {
        final View view;
        BaseFragment(View view){this.view=view;}
        View getFragmentView(){return view;}
    }
    static final class LayoutHelper { static final int WRAP_CONTENT=-2; }
    static class AndroidUtilities {
        static int dp(float n){return Math.round(n);}
        static float dpf2(float n){return n;}
    }
    static class R { static class style { static final int PopupContextAnimation=1; } }
    static class ActionBarPopupWindow {
        static final int INPUT_METHOD_NOT_NEEDED=2;
        static boolean failNext;
        boolean shown;
        int x,y, listenerSets;
        Runnable listener;
        final View content;
        ActionBarPopupWindow(View view,int w,int h){content=view;}
        void setPauseNotifications(boolean b){}
        void setDismissAnimationDuration(int d){}
        void setOutsideTouchable(boolean b){}
        void setClippingEnabled(boolean b){}
        void setAnimationStyle(int t){}
        void setFocusable(boolean b){}
        void setInputMethodMode(int m){}
        View getContentView(){return content;}
        void setOnDismissListener(Runnable callback){listenerSets++;listener=callback;}
        void showAtLocation(View parent,int gravity,int x,int y){
            this.x=x;this.y=y;
            shown=!failNext; failNext=false;
        }
        void dimBehind(){}
        boolean isShowing(){return shown;}
        void dismiss(){
            if(!shown)return;
            shown=false;
            if(listener!=null) listener.run();
        }
    }
    WindowLayout windowLayout = new WindowLayout();
    ActionBarPopupWindow popupWindow;
""" + old_method + "\n" + new_method + """
    static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
    static void ink(ProfileV2MenuHighlight state,int key,float value,String message){
        check(Math.abs(state.alphaFor(key,true)-value)<.001,message);
    }
    public static void main(String[] args){
        ProfileV2NotificationMenuCheck wrapper=new ProfileV2NotificationMenuCheck();
        ProfileV2MenuHighlight state=new ProfileV2MenuHighlight();
        View root=new View();
        BaseFragment fragment=new BaseFragment(root);
        View action=new View(root,30,40), orphan=new View();
        int[] dismisses={0};
        Runnable dismiss=()->{dismisses[0]++;state.clearIfClosed();};
        check(!wrapper.showAsOptions(null,action,10,20,true,dismiss).getAsBoolean(),"missing parent");
        check(!wrapper.showAsOptions(fragment,orphan,10,20,true,dismiss).getAsBoolean(),"detached anchor");
        ActionBarPopupWindow.failNext=true;
        BooleanSupplier failed=wrapper.showAsOptions(fragment,action,10,20,true,dismiss);
        check(!failed.getAsBoolean(),"failed popup visibility");
        state.show(1,failed);
        ink(state,0,1f,"failed popup does not dim");
        BooleanSupplier first=wrapper.showAsOptions(fragment,action,10,20,true,dismiss);
        ActionBarPopupWindow one=wrapper.popupWindow;
        check(first.getAsBoolean() && one.listenerSets==1,"first actual popup listener");
        check(one.x==32 && one.y==44,"existing profile menu anchoring unchanged");
        state.show(1,first);
        ink(state,1,1f,"selected mute ink");
        ink(state,0,.3f,"sibling dim");
        BooleanSupplier second=wrapper.showAsOptions(fragment,action,10,20,true,dismiss);
        ActionBarPopupWindow two=wrapper.popupWindow;
        state.show(1,second);
        check(two!=one && first.getAsBoolean() && second.getAsBoolean(),"signals bound to their own popup");
        one.dismiss();
        check(!first.getAsBoolean() && second.getAsBoolean() && dismisses[0]==1,"old popup dismiss");
        ink(state,0,.3f,"stale dismissal cannot clear replacement");
        two.dismiss();
        check(!second.getAsBoolean() && dismisses[0]==2,"actual active popup dismissed");
        ink(state,0,1f,"active close restores ink");
        wrapper.showAsOptions(fragment,action,10,20,false);
        check(wrapper.popupWindow.isShowing() && wrapper.popupWindow.listenerSets==0,"legacy wrapper untouched");
        check(wrapper.popupWindow.x==-10 && wrapper.popupWindow.y==35,"existing ordinary row anchoring unchanged");
        wrapper.popupWindow.dismiss();
        check(dismisses[0]==2,"legacy dismiss callback inert");
        System.out.println("PASS: notification popup visibility/dismissal, failed open, actual instance, old-dismiss replacement, ordinary caller");
    }
}
"""

with tempfile.TemporaryDirectory() as temp:
    java = Path(temp) / "ProfileV2NotificationMenuCheck.java"
    java.write_text(fixture)
    subprocess.run(["java", "-m", "jdk.compiler/com.sun.tools.javac.Main", "-d", temp,
                    str(components / "ProfileV2MenuHighlight.java"), str(java)], check=True)
    subprocess.run(["java", "-cp", temp, "org.telegram.ui.Components.ProfileV2NotificationMenuCheck"], check=True)
