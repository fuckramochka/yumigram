#!/usr/bin/env python3
"""Run the actual badge touch and accessibility state machines without Android/Gradle."""
from pathlib import Path
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parent.parent
source = (ROOT / "TMessagesProj/src/main/java/com/exteragram/messenger/badges/UserBadgeSpan.java").read_text()
tap = source.split("    public static final class Tap {", 1)[1].split("    private UserBadgeSpan(", 1)[0]
access_members = "    private static final int BADGE_ACTION_NAMESPACE " + source.split("    private static final int BADGE_ACTION_NAMESPACE ", 1)[1].split("    private final int badge;", 1)[0]
access_methods = "    public boolean isCurrentFor" + source.split("    public boolean isCurrentFor", 1)[1].split("    public static void showInfo(", 1)[0]
check = r"""
public class BadgeTapCheck {
    static class RectF {
        float l, t, r, b;
        void setEmpty(){ set(0,0,0,0); }
        boolean isEmpty(){return l>=r||t>=b;}
        void set(float l,float t,float r,float b){this.l=l;this.t=t;this.r=r;this.b=b;}
        boolean contains(float x,float y){return x>=l&&x<r&&y>=t&&y<b;}
    }
    static class Canvas {}
    static class Paint {}
    static class View {
        boolean attached = true;
        boolean isAttachedToWindow(){return attached;}
    }
    static class AccessibilityNodeInfo {
        record AccessibilityAction(int id, CharSequence label) {}
        final java.util.ArrayList<AccessibilityAction> actions=new java.util.ArrayList<>();
        void addAction(AccessibilityAction action){actions.add(action);}
    }
    static class LocaleController {
        static String getString(int id){return "About badge";}
    }
    static class R { static class string { static final int YumigramBadgeAboutAction=1; } }
    record MotionEvent(int action, float x, float y, int point) {
        static final int ACTION_DOWN=0, ACTION_UP=1, ACTION_MOVE=2, ACTION_CANCEL=3, ACTION_POINTER_UP=6;
        int getActionMasked(){return action;}
        int getActionIndex(){return 0;}
        int getPointerId(int index){return point;}
        int findPointerIndex(int id){return point==id?0:-1;}
        float getX(){return x;}
        float getY(){return y;}
        float getX(int i){return x;}
        float getY(int i){return y;}
    }
    static class UserBadges {
        static final java.util.Map<Long,Integer> assignments=new java.util.HashMap<>();
        static int badgeFor(long id){return assignments.getOrDefault(id,0);}
    }
    static class UserBadgeSpan {
        final long userId;
        final int badge;
        final java.lang.ref.WeakReference<View> host;
        UserBadgeSpan(long id,int n){userId=id;badge=n;host=new java.lang.ref.WeakReference<>(HOST);}
        ACCESS_TO_TEST
        int height(Paint p){return 20;}
        int width(Paint p){return 20;}
        void drawAt(Canvas c,float x,float y,Paint p){}
        void open(View host){showInfo(host,badge);}
        static void showInfo(View host,int badge){lastOpened=badge;openCount++;}
        TAP_TO_TEST
    }
    static int lastOpened,openCount;
    static final View HOST=new View();
    static final Canvas CANVAS=new Canvas();
    static final Paint PAINT=new Paint();
    static void draw(UserBadgeSpan.Tap tap,UserBadgeSpan badge){
        tap.clear();
        tap.draw(badge,CANVAS,20,20,PAINT);
    }
    static void require(boolean actual,String label){
        if(!actual) throw new AssertionError(label);
    }
    static boolean event(UserBadgeSpan.Tap tap,int action,float x,int pointer){
        return tap.handle(HOST,new MotionEvent(action,x,20,pointer));
    }
    public static void main(String[] args){
        UserBadges.assignments.put(11L,1);
        UserBadges.assignments.put(22L,2);
        var first=new UserBadgeSpan(11L,1);
        var second=new UserBadgeSpan(22L,2);
        var tap=new UserBadgeSpan.Tap();
        draw(tap,first);
        require(event(tap,0,25,0),"start first tap");
        draw(tap,second);
        require(event(tap,1,25,0),"consume release after rebind");
        require(openCount==0,"recycled row must not open second user's badge");
        draw(tap,first);
        require(event(tap,0,25,0),"start normal tap");
        draw(tap,first);
        require(event(tap,1,25,0),"release after animation redraw");
        require(openCount==1&&lastOpened==1,"normal redraw must keep the first tap");
        require(event(tap,0,25,0),"start drag");
        require(event(tap,2,44,0),"track drag out");
        require(event(tap,2,25,0),"track drag back");
        require(event(tap,1,25,0),"consume drag release");
        require(openCount==1,"dragging across the badge isn't a tap");
        require(event(tap,0,25,0),"start takedown case");
        UserBadges.assignments.remove(11L);
        require(event(tap,1,25,0),"release before revoke redraw");
        require(openCount==1,"revoked assignment cannot open stale badge");
        draw(tap,second);
        require(event(tap,0,25,2),"initial finger");
        require(event(tap,6,25,2),"initial finger lifted");
        require(event(tap,1,25,3),"consume final finger");
        require(openCount==1,"a different finger cannot open the badge");
        require(!event(tap,0,70,0),"outside touch remains the list row's");
        require(event(tap,0,25,0),"start before same-user relayout");
        tap.reset();
        draw(tap,second);
        require(event(tap,1,25,0),"consume stale release after layout changes");
        require(openCount==1,"old press must not open an identical badge after relayout");
        tap.reset();
        require(!event(tap,0,25,0),"old hit box absent immediately after rebind");
        System.out.println("Badge tap: rebind, normal redraw, drag, revoke and pointer checks passed");
        UserBadges.assignments.put(11L,1);
        var firstNode=new AccessibilityNodeInfo();
        first.addAccessibilityAction(firstNode,11L);
        require(firstNode.actions.size()==1,"only one badge action");
        var firstAction=firstNode.actions.get(0);
        require(UserBadgeSpan.isBadgeAccessibilityAction(firstAction.id()),"recognized as badge action");
        require(firstAction.label().equals("About badge"),"readable action label");
        require(first.performBadgeAccessibilityAction(HOST,11L,firstAction.id()),"opens current assignment");
        require(openCount==2&&lastOpened==1,"opens the badge description, not the row");
        var secondNode=new AccessibilityNodeInfo();
        second.addAccessibilityAction(secondNode,22L);
        require(!second.performBadgeAccessibilityAction(HOST,22L,firstAction.id()),"stale action fails on recycled row");
        require(!first.performBadgeAccessibilityAction(HOST,22L,firstAction.id()),"wrong current owner fails even before redraw");
        require(!first.performBadgeAccessibilityAction(new View(),11L,firstAction.id()),"wrong host fails");
        require(!UserBadgeSpan.isBadgeAccessibilityAction(16),"ordinary click is not intercepted");
        HOST.attached=false;
        require(!first.performBadgeAccessibilityAction(HOST,11L,firstAction.id()),"detached host cannot open dialog");
        HOST.attached=true;
        UserBadges.assignments.put(11L,3);
        require(!first.performBadgeAccessibilityAction(HOST,11L,firstAction.id()),"reassignment invalidates an advertised action");
        UserBadges.assignments.remove(11L);
        require(!first.performBadgeAccessibilityAction(HOST,11L,firstAction.id()),"revocation invalidates an advertised action");
        var revokedNode=new AccessibilityNodeInfo();
        first.addAccessibilityAction(revokedNode,11L);
        require(revokedNode.actions.isEmpty(),"don't advertise a revoked badge");
        require(openCount==2,"invalid and stale actions never open a dialog");
        System.out.println("Badge accessibility action: label, owner, host, rebind and revocation checks passed");
    }
}
"""
with tempfile.TemporaryDirectory() as tmp:
    test = Path(tmp) / "BadgeTapCheck.java"
    test.write_text(check.replace("TAP_TO_TEST", "public static final class Tap {" + tap).replace("ACCESS_TO_TEST", access_members + access_methods))
    subprocess.run(["java", str(test)], check=True)
