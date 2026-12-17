#!/usr/bin/env python3
"""Exercise actual navigation finalizer/rebuild code on a host JVM (no Android)."""
from pathlib import Path
import subprocess
import sys
import tempfile

ROOT = Path(__file__).resolve().parents[2]
F = Path("TMessagesProj/src/main/java/org/telegram/ui/ActionBar/ActionBarLayout.java")
source = (ROOT/F).read_text() if len(sys.argv)==1 else subprocess.check_output(
    ["git","show",f"{sys.argv[1]}:{F}"],cwd=ROOT,text=True
)
def method(marker):
    start=source.index(marker)
    depth=0
    for i in range(source.index("{",start),len(source)):
        if source[i]=="{":depth+=1
        if source[i]=="}":
            depth-=1
            if depth==0:return source[start:i+1]
    raise AssertionError(marker)

callbacks=method("private void animateBackEndAnimation(")
assert "onSlideAnimationEnd(true);" in callbacks and "onSlideAnimationEnd(backAnimation);" in callbacks
assert "if (cancelled) return;" in callbacks, "listener should dispatch completion or cancellation, never both"
assert "startedTracking = true;" in method("private void prepareForMoving()")
assert "checkNeedRebuild();" in method("private void onOpenAnimationEnd()")
assert "checkNeedRebuild();" in method("private void onCloseAnimationEnd()")
methods="\n".join(method(x) for x in ("private void onSlideAnimationEnd(", "public void rebuildAllFragmentViews(", "private void checkNeedRebuild()"))
harness="""
public class SwipeDeferredRebuild {
    static final int LAYER_TYPE_NONE=0;
    static class View {
        static final int INVISIBLE=4;
        ViewGroup parent=new ViewGroup();
        ViewGroup getParent(){return parent;}
    }
    static class ViewGroup { void removeViewInLayout(View view){view.parent=null;} }
    static class LayoutContainer extends ViewGroup {
        void setAlpha(float n){}
        void setVisibility(int n){}
        void setTranslationX(float n){}
        void setLayerType(int type,Object p){}
    }
    static class Bar extends View { boolean shouldAddToContainer(){return true;} }
    static class BaseFragment {
        final Bar actionBar=new Bar();
        final View fragmentView=new View();
        int paused,destroyed,cleared,resumed;
        void prepareFragmentToSlide(boolean from,boolean active){}
        void onPause(){paused++;}
        void onFragmentDestroy(){destroyed++;}
        void setParentLayout(SwipeDeferredRebuild parent){}
        void onResume(){resumed++;}
        void onBecomeFullyVisible(){}
        void onRemoveFromParent(){}
        void detachSheets(){}
        void clearViews(){cleared++;}
    }
    static class Delegate { void onRebuildAllFragments(SwipeDeferredRebuild l,boolean last){} }
    static class ThemeAnimationSettings {
        boolean applyTheme,applyTrulyTheme;
        ThemeAnimationSettings(Object target,int accent,boolean night,boolean yes){}
    }
    final java.util.List<BaseFragment> fragmentsStack=new java.util.ArrayList<>();
    LayoutContainer containerView=new LayoutContainer(),containerViewBack=new LayoutContainer(),layoutToIgnore;
    Object sheetContainer,animateSetThemeAfterAnimation;
    Bar currentActionBar;
    Delegate delegate;
    int animateSetThemeAccentIdAfterAnimation;
    boolean animateSetThemeNightAfterAnimation,animateThemeAfterAnimation,animateSetThemeAfterAnimationApply;
    boolean startedTracking, animationInProgress,transitionAnimationInProgress,inPreviewMode;
    boolean rebuildAfterAnimation,rebuildLastAfterAnimation,showLastAfterAnimation;
    int rebuilds,themes;
    void checkBlackScreen(String reason){}
    void onFragmentStackChanged(String reason){}
    void bringChildToFront(Object view){}
    void setInnerTranslationX(float f){}
    void animateThemedValues(ThemeAnimationSettings settings,Object ignored){themes++;}
    void showLastFragment(){
        require(!startedTracking&&!animationInProgress&&!transitionAnimationInProgress,"no mid-swipe rebuild");
        rebuilds++;
    }
    METHODS
    static void require(boolean ok,String label){if(!ok)throw new AssertionError(label);}
    static SwipeDeferredRebuild current(){
        var state=new SwipeDeferredRebuild();
        state.fragmentsStack.add(new BaseFragment());
        state.fragmentsStack.add(new BaseFragment());
        state.startedTracking=state.animationInProgress=true;
        return state;
    }
    public static void main(String[] args){
        var state=current();
        BaseFragment profile=state.fragmentsStack.get(1);
        BaseFragment chats=state.fragmentsStack.get(0);
        state.rebuildAllFragmentViews(true,true);
        state.rebuildAllFragmentViews(true,true);
        require(state.rebuilds==0&&state.rebuildAfterAnimation,"rapid changes defer while finger/animation holds views");
        state.onSlideAnimationEnd(false);
        require(state.rebuilds==1&&!state.rebuildAfterAnimation,"completed interactive Back must drain exactly one rebuild");
        require(profile.destroyed==1&&profile.cleared==0&&chats.cleared==1,"commit rebuild only the remaining stack");
        state.checkNeedRebuild();
        require(state.rebuilds==1,"ordinary later callback does not repeat a flushed rebuild");

        state=current();
        profile=state.fragmentsStack.get(1); chats=state.fragmentsStack.get(0);
        state.rebuildAllFragmentViews(true,true);
        state.onSlideAnimationEnd(true);
        require(state.rebuilds==1&&!state.rebuildAfterAnimation,"canceled interactive Back must also drain");
        require(state.fragmentsStack.size()==2&&profile.destroyed==0&&profile.cleared==1&&chats.cleared==1,
            "cancel retains both fragments, unlike completed swipe");

        state=current();
        state.animateThemeAfterAnimation=true;
        state.onSlideAnimationEnd(true);
        require(state.rebuilds==0&&state.themes==0&&state.animateThemeAfterAnimation,
            "no queued rebuild: preserve ordinary stock swipe/theming behavior");

        state=current();
        state.transitionAnimationInProgress=true;
        state.rebuildAllFragmentViews(true,true);
        state.onSlideAnimationEnd(true);
        require(state.rebuilds==0&&state.rebuildAfterAnimation,"don't drain while a distinct regular transition still runs");
        state.transitionAnimationInProgress=false;
        state.checkNeedRebuild();
        require(state.rebuilds==1&&!state.rebuildAfterAnimation,"ordinary transition callback drains remaining work");
        System.out.println("Swipe rebuild: completed/canceled gestures, coalescing, untouched stock and transition guard passed");
    }
}
"""
with tempfile.TemporaryDirectory() as temp:
    f = Path(temp) / "SwipeDeferredRebuild.java"
    f.write_text(harness.replace("METHODS", methods))
    subprocess.run(["java",str(f)],check=True)
