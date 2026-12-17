#!/usr/bin/env python3
"""Exercise production inline-badge lifecycle code without Gradle or a device."""
from pathlib import Path
import subprocess
import sys
import tempfile

p = Path("TMessagesProj/src/main/java/com/exteragram/messenger/badges/UserBadgeSpan.java")
root = Path(__file__).resolve().parent.parent
source = (root / p).read_text() if len(sys.argv) <= 1 else subprocess.check_output(
    ["git", "show", f"{sys.argv[1]}:{p}"], cwd=root, text=True
)
snippet = "    private void startAnimationIfNeeded()" + source.split(
    "    private void startAnimationIfNeeded()", 1
)[1].rsplit("}", 1)[0]
harness = """
public class BadgeMotionCheck {
    static final class Rect { void setEmpty(){} }
    interface ViewParent { ViewParent getParent(); }
    static class RecyclerView implements ViewParent {
        static final int SCROLL_STATE_IDLE=0;
        int scrollState=SCROLL_STATE_IDLE;
        int getScrollState(){return scrollState;}
        public ViewParent getParent(){return null;}
    }
    static final class View {
        static final int VISIBLE=0, INVISIBLE=4;
        boolean attached=true,shown=true,visible=true,focus=true;
        int window=VISIBLE,motion=2,redraw;
        Runnable delayed;
        final RecyclerView parent=new RecyclerView();
        boolean isAttachedToWindow(){return attached;}
        boolean isShown(){return shown;}
        boolean getGlobalVisibleRect(Rect ignored){return visible;}
        boolean hasWindowFocus(){return focus;}
        int getWindowVisibility(){return window;}
        ViewParent getParent(){return parent;}
        View getContext(){return this;}
        View getSharedPreferences(String name,int args){return this;}
        int getInt(String key,int fallback){return motion;}
        void postDelayed(Runnable task,long delay){delayed=task;}
        void uiRetry(){Runnable callback=delayed;delayed=null;if(callback!=null)callback.run();}
        void invalidate(){redraw++;}
    }
    static class UiStyleManager {
        static boolean systemDisabled, appReduced;
        static boolean isReducedMotionEnabled(){return systemDisabled||appReduced;}
    }
    static class android {
        static class view {
            static class animation {
                static class LinearInterpolator {}
            }
        }
    }
    static final class ValueAnimator {
        java.util.function.Consumer<ValueAnimator> listener;
        boolean running;
        int value=530;
        static ValueAnimator ofInt(int a,int b){return new ValueAnimator();}
        void setDuration(int n){}
        void setInterpolator(Object o){}
        void addUpdateListener(java.util.function.Consumer<ValueAnimator> fn){listener=fn;}
        void start(){running=true;}
        void tick(){if(running)listener.accept(this);}
        void cancel(){running=false;}
        Object getAnimatedValue(){return value;}
    }
    static final class Mark {
        int t=1000;float strength=0;
        void frame(int t,float s){this.t=t;strength=s;}
    }
    static class Inline {
        final java.lang.ref.WeakReference<View> host;
        final Mark mark=new Mark();
        final Rect visibleBounds=new Rect();
        ValueAnimator timeline;
        boolean animationStarted, animationRetryScheduled;
        int animationRetryCount;
        Inline(View view){host=new java.lang.ref.WeakReference<>(view);}
        MOTION_TO_TEST
    }
    static void require(boolean result,String label){if(!result)throw new AssertionError(label);}
    public static void main(String[] args){
        View view=new View(); Inline span=new Inline(view);
        view.focus=false;
        span.startAnimationIfNeeded();
        require(span.timeline==null&&!span.animationStarted,"don't spend the inline animation behind an active dialog");
        view.focus=true;view.window=View.INVISIBLE;
        span.startAnimationIfNeeded();
        require(span.timeline==null,"hidden window must not start");
        view.window=View.VISIBLE;
        span.startAnimationIfNeeded();span.timeline.tick();
        require(span.timeline.running&&span.mark.t==530,"eligible active window animates");
        view.focus=false;span.timeline.tick();
        require(!span.timeline.running&&span.mark.t==1000&&span.mark.strength==0,"stop and settle on lost focus");

        view=new View();span=new Inline(view);
        view.parent.scrollState=1;span.startAnimationIfNeeded();
        require(view.delayed!=null,"scrolling view schedules existing bounded retry");
        view.parent.scrollState=0;view.focus=false;view.uiRetry();
        require(span.timeline==null,"retry must not bypass inactive window");
        view.focus=true;span.startAnimationIfNeeded();span.timeline.tick();
        view.attached=false;span.timeline.tick();
        require(!span.timeline.running&&span.mark.t==1000,"detach stops the live animation");
        view=new View();span=new Inline(view);
        UiStyleManager.systemDisabled=true;span.startAnimationIfNeeded();
        require(span.timeline==null&&span.mark.t==1000,"system animations off yields settled art");
        UiStyleManager.systemDisabled=false;
        view=new View();span=new Inline(view);
        UiStyleManager.appReduced=true;span.startAnimationIfNeeded();
        require(span.timeline==null&&span.mark.t==1000,"reduced motion preference yields settled art");
        UiStyleManager.appReduced=false;
        view=new View();span=new Inline(view);
        span.startAnimationIfNeeded();span.timeline.tick();
        UiStyleManager.appReduced=true;span.timeline.tick();
        require(!span.timeline.running&&span.mark.t==1000,"reduced motion change stops existing animation");
        System.out.println("Badge motion: active window, overlay, scroll retry, detach, and motion preferences passed");
    }
}
"""
with tempfile.TemporaryDirectory() as temp:
    p = Path(temp) / "BadgeMotionCheck.java"
    p.write_text(harness.replace("MOTION_TO_TEST", snippet))
    subprocess.run(["java", str(p)], check=True)
