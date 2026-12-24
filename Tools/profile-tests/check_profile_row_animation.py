#!/usr/bin/env python3
"""Compile the actual ProfileActivity row animator against deterministic host UI/NC fakes."""
from pathlib import Path
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[2]
src = (ROOT / "TMessagesProj/src/main/java/org/telegram/ui/ProfileActivity.java").read_text()
def extract(signature):
    start = src.index(signature)
    end = src.index("{", start) + 1
    depth = 1
    while depth:
        depth += (src[end] == "{") - (src[end] == "}")
        end += 1
    return src[start:end]

impl = extract("private class ProfileRowItemAnimator extends DefaultItemAnimator")
for signature in ("public View createView(Context context)", "public void clearViews()", "public void onFragmentDestroy()"):
    assert "disposeProfileV2RowAnimator();" in extract(signature)
assert "new ProfileRowItemAnimator(listView, profileV2Rows)" in src
assert "if (profileV2Rows) profileV2RowItemAnimator = defaultItemAnimator;" in src

fixture = """
import java.util.*;
import java.util.function.Consumer;
public class RowPulseCheck {
    static int checks;
    static void check(boolean b,String s) {checks++;if(!b)throw new AssertionError(s);}
    static class AndroidUtilities {
        static final ArrayDeque<Runnable> jobs=new ArrayDeque<>();
        static void runOnUIThread(Runnable r){jobs.add(r);}
        static void flush(){while(!jobs.isEmpty())jobs.remove().run();}
    }
    static class RecyclerListView {
        int redraws;
        final ArrayList<Runnable> frames=new ArrayList<>();
        void invalidate(){redraws++;}
        void postOnAnimation(Runnable r){frames.add(r);}
        void removeCallbacks(Runnable r){frames.removeIf(x->x==r);}
        void frame(){var f=new ArrayList<>(frames);frames.clear();for(Runnable r:f)r.run();}
    }
    static class NotificationCenter {
        int pointer, flushes;
        final Set<Integer> active=new HashSet<>();
        int setAnimationInProgress(int old,int[] allowed){onAnimationFinish(old);active.add(++pointer);return pointer;}
        void onAnimationFinish(int token){if(active.remove(token)&&active.isEmpty())flushes++;}
    }
    static class ValueAnimator {
        static int created;
        static ValueAnimator ofFloat(float a,float b){created++;return new ValueAnimator();}
        void addUpdateListener(Consumer<ValueAnimator> listener){}
        void setDuration(long n){}
        void start(){}
    }
    static class RecyclerView { static class ViewHolder{} }
    static class DefaultItemAnimator {
        final List<Integer> mPendingRemovals=new ArrayList<>(), mPendingMoves=new ArrayList<>(),
            mPendingChanges=new ArrayList<>(), mPendingAdditions=new ArrayList<>();
        int running;
        boolean instant;
        boolean isRunning(){return running>0||!mPendingRemovals.isEmpty()||!mPendingMoves.isEmpty()||
            !mPendingChanges.isEmpty()||!mPendingAdditions.isEmpty();}
        void pending(){mPendingMoves.add(1);}
        void runPendingAnimations(){
            running+=mPendingRemovals.size()+mPendingMoves.size()+mPendingChanges.size()+mPendingAdditions.size();
            mPendingRemovals.clear();mPendingMoves.clear();mPendingChanges.clear();mPendingAdditions.clear();
            if(instant){running=0;onAllAnimationsDone();}
        }
        void done(){running=0;onAllAnimationsDone();}
        protected void onAllAnimationsDone(){}
        public void endAnimations(){
            mPendingRemovals.clear();mPendingMoves.clear();mPendingChanges.clear();mPendingAdditions.clear();
            if(running==0)return; // production early return for pending-only cancel
            running=0;onAllAnimationsDone();
        }
        long getMoveDuration(){return 320;}
        protected long getAddAnimationDelay(long a,long b,long c){return 0;}
        protected void onMoveAnimationUpdate(RecyclerView.ViewHolder h){}
    }
    RecyclerListView listView=new RecyclerListView();
    NotificationCenter nc=new NotificationCenter();
    int bottoms;
    NotificationCenter getNotificationCenter(){return nc;}
    void updateBottomButtonY(){bottoms++;}
    IMPL
    public static void main(String[] args){
        RowPulseCheck t=new RowPulseCheck();
        RecyclerListView list=t.listView;
        ProfileRowItemAnimator a=t.new ProfileRowItemAnimator(list,true);
        a.runPendingAnimations();
        check(list.frames.isEmpty()&&t.nc.active.isEmpty(),"no work on empty run");
        for(int i=0;i<50;i++){
            a.pending();a.runPendingAnimations();
            check(list.frames.size()==1,"one frame callback for overlapping updates");
            check(t.nc.active.size()==1,"one active lock after each refresh");
            check(t.nc.flushes==0,"no transient release between overlapping batches");
            list.frame();
            check(list.frames.size()==1,"pulse schedules one next frame");
        }
        check(ValueAnimator.created==0,"no dummy animators");
        a.done();
        check(list.frames.isEmpty(),"completion removes pulse");
        check(t.nc.active.size()==1,"finish is deferred");
        int old=a.animationIndex;
        a.pending();a.runPendingAnimations();
        check(a.animationIndex!=old&&t.nc.active.contains(a.animationIndex),"new lock replaces old");
        AndroidUtilities.flush();
        check(t.nc.active.contains(a.animationIndex),"stale completion never releases new lock");
        check(t.nc.flushes==0,"no release while new animations run");
        a.done();AndroidUtilities.flush();
        check(t.nc.active.isEmpty()&&a.animationIndex==-1,"final own lock released");
        check(t.nc.flushes==1,"single final release");
        a.pending();a.runPendingAnimations();
        a.endAnimations();AndroidUtilities.flush();
        check(t.nc.active.isEmpty()&&list.frames.isEmpty(),"explicit end releases pulse and lock");
        a.pending();a.runPendingAnimations();
        a.done();a.pending(); // pending-only cancellation before posted completion
        a.endAnimations();AndroidUtilities.flush();
        check(t.nc.active.isEmpty()&&list.frames.isEmpty(),"pending-only early return releases lock");
        a.instant=true;a.pending();a.runPendingAnimations();AndroidUtilities.flush();
        check(t.nc.active.isEmpty()&&list.frames.isEmpty(),"zero duration completion");
        a.instant=false;a.pending();a.runPendingAnimations();
        Runnable late=list.frames.get(0);
        a.dispose();
        t.listView=new RecyclerListView();
        int redraws=list.redraws;
        late.run();
        a.onMoveAnimationUpdate(new RecyclerView.ViewHolder());
        check(list.redraws==redraws&&t.listView.redraws==0&&t.bottoms==0,"disposed stale frame/move does not redraw old/new list");
        AndroidUtilities.flush();
        check(t.nc.active.isEmpty(),"dispose releases token");
        a.pending();a.runPendingAnimations();
        check(t.nc.active.isEmpty()&&t.listView.frames.isEmpty(),"late disposed batch ignored");
        ProfileRowItemAnimator b=t.new ProfileRowItemAnimator(t.listView,true);
        b.pending();b.runPendingAnimations();
        a.done();AndroidUtilities.flush();
        check(t.nc.active.contains(b.animationIndex),"old animator cannot release new view's token");
        b.done();AndroidUtilities.flush();
        check(t.nc.active.isEmpty(),"new view cleanup");
        // BaseFragment.setCurrentAccount is permitted after clearViews; a posted
        // old completion must use the original account's NotificationCenter.
        RowPulseCheck account=new RowPulseCheck();
        ProfileRowItemAnimator original=account.new ProfileRowItemAnimator(account.listView,true);
        original.pending();original.runPendingAnimations();original.dispose();
        NotificationCenter oldNotifications=account.nc;
        account.nc=new NotificationCenter();
        account.listView=new RecyclerListView();
        ProfileRowItemAnimator replacement=account.new ProfileRowItemAnimator(account.listView,true);
        replacement.pending();replacement.runPendingAnimations();
        check(original.animationIndex==replacement.animationIndex,"numeric tokens overlap across accounts");
        AndroidUtilities.flush();
        check(oldNotifications.active.isEmpty(),"old account's token released");
        check(account.nc.active.contains(replacement.animationIndex),"new account's matching token untouched");
        replacement.done();AndroidUtilities.flush();
        check(account.nc.active.isEmpty(),"new account releases only own token");
        // Existing legacy behavior: one dummy animator per real pending batch, no pulse.
        ProfileRowItemAnimator legacy=t.new ProfileRowItemAnimator(t.listView,false);
        legacy.pending();legacy.runPendingAnimations();
        check(ValueAnimator.created==1&&t.listView.frames.isEmpty(),"legacy still uses original animator");
        legacy.done();AndroidUtilities.flush();
        check(t.nc.active.isEmpty(),"legacy completion unchanged");
        // Reproduce exact old V2 path (now retained only for legacy): its posted
        // lambda references the mutable current token, and each batch allocates anew.
        int dummyBefore=ValueAnimator.created;
        legacy.pending();legacy.runPendingAnimations();
        legacy.done();
        legacy.pending();legacy.runPendingAnimations();
        AndroidUtilities.flush();
        check(legacy.isRunning()&&t.nc.active.isEmpty(),"old stale finish releases new lock");
        check(ValueAnimator.created==dummyBefore+2,"old path allocates one dummy per batch");
        legacy.done();AndroidUtilities.flush();
        System.out.println("Profile row animation: "+checks+" assertions passed");
    }
}
""".replace("IMPL", impl)

with tempfile.TemporaryDirectory() as temp:
    temp = Path(temp)
    file = temp / "RowPulseCheck.java"
    file.write_text(fixture)
    style = temp / "UiStyleManager.java"
    style.write_text("package org.telegram.messenger.yumigram.style; public class UiStyleManager { public static long duration(long n){return n;} }")
    subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main","-d",str(temp),str(file),str(style)],check=True)
    subprocess.run(["java","-cp",str(temp),"RowPulseCheck"],check=True)
