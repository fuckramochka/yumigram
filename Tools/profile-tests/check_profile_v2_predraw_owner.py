#!/usr/bin/env python3
"""Extract actual profile pre-draw ownership; optional real AndroidX bytecode."""
import os
from pathlib import Path
import subprocess
import tempfile

root=Path(__file__).resolve().parents[2]
p=(root/"TMessagesProj/src/main/java/org/telegram/ui/ProfileActivity.java").read_text()
def method(sig):
    i=p.index(sig)
    j=p.index("{",i)+1
    depth=1
    while depth:
        depth+=(p[j]=="{")-(p[j]=="}")
        j+=1
    return p[i:j]

fix=method("private void fixLayout()")
cancel=""
if "private void cancelProfileV2LayoutFix()" in p:
    cancel=method("private void cancelProfileV2LayoutFix()")
    for sig in ("public void onFragmentDestroy()", "public View createView(Context context)", "public void onPause()", "public void onBecomeFullyHidden()", "public void clearViews()"):
        assert "cancelProfileV2LayoutFix();" in method(sig),sig
    assert "fixLayout();" in method("public void onConfigurationChanged(Configuration newConfig)")
    assert "fixLayout();" in method("public void onResume()")
cleanup_call="cancelProfileV2LayoutFix();" if "cancelProfileV2LayoutFix();" in p else ""

# The minimal Window/observer lifecycle below deliberately models registration
# on a shared observer, floating observer merge, snapshot delivery after removal,
# and Android attach state notifications. With PROFILE_ANDROIDX_CORE_JAR this
# executes the actual project-pinned androidx.core 1.16.0 OneShot class.
observer=r'''
package android.view;
import java.util.*;
public class ViewTreeObserver {
    public interface OnPreDrawListener {boolean onPreDraw();}
    private boolean alive=true;
    private final ArrayList<OnPreDrawListener> listeners=new ArrayList<>();
    public boolean isAlive(){return alive;}
    public void addOnPreDrawListener(OnPreDrawListener l){if(!alive)throw new IllegalStateException();listeners.add(l);}
    public void removeOnPreDrawListener(OnPreDrawListener l){if(!alive)throw new IllegalStateException();listeners.remove(l);}
    public int count(){return listeners.size();}
    public OnPreDrawListener first(){return listeners.get(0);}
    public void fire(){for(OnPreDrawListener l:new ArrayList<>(listeners)) l.onPreDraw();}
    public void mergeInto(ViewTreeObserver other){
        if(this==other)return;
        other.listeners.addAll(listeners);listeners.clear();alive=false;
    }
}
'''
view=r'''
package android.view;
import java.util.*;
public class View {
    public interface OnAttachStateChangeListener{
        void onViewAttachedToWindow(View v);
        void onViewDetachedFromWindow(View v);
    }
    private boolean attached;
    private ViewTreeObserver observer=new ViewTreeObserver();
    private final ArrayList<OnAttachStateChangeListener> listeners=new ArrayList<>();
    public ViewTreeObserver getViewTreeObserver(){return observer;}
    public boolean isAttachedToWindow(){return attached;}
    public void addOnAttachStateChangeListener(OnAttachStateChangeListener l){listeners.add(l);}
    public void removeOnAttachStateChangeListener(OnAttachStateChangeListener l){listeners.remove(l);}
    public int attachListenerCount(){return listeners.size();}
    public void attach(ViewTreeObserver window){
        observer.mergeInto(window);observer=window;attached=true;
        for(OnAttachStateChangeListener l:new ArrayList<>(listeners))l.onViewAttachedToWindow(this);
    }
    public void detach(){
        for(OnAttachStateChangeListener l:new ArrayList<>(listeners))l.onViewDetachedFromWindow(this);
        attached=false;observer=new ViewTreeObserver();
    }
}
'''
# Dependency-light host runs can verify the profile state machine without Gradle.
# Actual AndroidX runs use the real jar instead, never this fallback.
fallback=r'''
package androidx.core.view;
import android.view.*;
public final class OneShotPreDrawListener implements ViewTreeObserver.OnPreDrawListener,View.OnAttachStateChangeListener {
    private final View owner;
    private ViewTreeObserver observer;
    private final Runnable task;
    private OneShotPreDrawListener(View owner,Runnable task){this.owner=owner;this.task=task;observer=owner.getViewTreeObserver();}
    public static OneShotPreDrawListener add(View owner,Runnable task){
        OneShotPreDrawListener l=new OneShotPreDrawListener(owner,task);
        owner.getViewTreeObserver().addOnPreDrawListener(l);
        owner.addOnAttachStateChangeListener(l);return l;
    }
    public void removeListener(){
        (observer.isAlive()?observer:owner.getViewTreeObserver()).removeOnPreDrawListener(this);
        owner.removeOnAttachStateChangeListener(this);
    }
    public boolean onPreDraw(){removeListener();task.run();return true;}
    public void onViewAttachedToWindow(View v){observer=v.getViewTreeObserver();}
    public void onViewDetachedFromWindow(View v){removeListener();}
}
'''
harness=r'''
import android.view.*;
import androidx.core.view.OneShotPreDrawListener;
class PredrawOwnerCheck {
    static class RecyclerListView extends View{}
    static class Config {long owner=1;long getClientUserId(){return owner;}}
    Config config=new Config();
    Config getUserConfig(){return config;}
    boolean v2=true,paused,reenter;
    int currentAccount,checks,layouts;
    long dialog=100;
    View fragmentView;
    RecyclerListView listView;
    OneShotPreDrawListener profileV2LayoutFix;
    long profileV2LayoutFixGeneration;
    boolean isProfileV2User(){return v2;}
    boolean isPaused(){return paused;}
    long getDialogId(){return dialog;}
    void checkListViewScroll(){checks++;}
    void needLayout(boolean b){layouts++;if(reenter){reenter=false;fixLayout();}}
    FIX
    CANCEL
    void clear(){CLEANUP_CALL fragmentView=null;listView=null;}
    void pause(){CLEANUP_CALL paused=true;}
    ViewTreeObserver attachNew(){
        ViewTreeObserver window=new ViewTreeObserver();
        fragmentView=new View();fragmentView.attach(window);
        listView=new RecyclerListView();listView.attach(window);
        return window;
    }
    static int assertions;
    static void check(boolean b,String label){assertions++;if(!b)throw new AssertionError(label);}
    public static void main(String[] args){
        PredrawOwnerCheck f=new PredrawOwnerCheck();
        ViewTreeObserver w=f.attachNew();View old=f.fragmentView;
        f.fixLayout();ViewTreeObserver.OnPreDrawListener stale=w.first();
        f.clear();
        check(w.count()==0,"clear removes pending observer before fragment becomes null");
        stale.onPreDraw();
        check(f.layouts==0&&f.checks==0,"removed snapshot callback is inert");
        w=f.attachNew();
        f.fixLayout();f.fixLayout();f.fixLayout();
        check(w.count()==1&&f.fragmentView.attachListenerCount()==1,"rapid re-layout requests coalesce");
        w.fire();
        check(f.layouts==1&&f.checks==1&&w.count()==0&&f.profileV2LayoutFix==null,"current owner runs and removes exactly once");
        w.fire();check(f.layouts==1,"idle frames no work");
        f.fixLayout();f.reenter=true;w.fire();
        check(f.layouts==2&&w.count()==1,"reentrant scheduling preserves next owner");
        w.fire();check(f.layouts==3&&w.count()==0,"next frame runs once");
        f.fixLayout();f.pause();check(w.count()==0,"pause cancels");
        f.paused=false;f.fixLayout();w.fire();check(f.layouts==4,"resume can schedule again");
        f.fixLayout();f.paused=true;w.fire();
        check(f.layouts==4&&w.count()==0,"paused owner never repairs");f.paused=false;
        f.fixLayout();f.currentAccount++;w.fire();check(f.layouts==4,"changed account rejected");
        f.fixLayout();f.config.owner++;w.fire();check(f.layouts==4,"changed owner rejected");
        f.fixLayout();f.dialog++;w.fire();check(f.layouts==4,"changed dialog rejected");
        f.fixLayout();f.listView=new RecyclerListView();f.listView.attach(w);w.fire();
        check(f.layouts==4,"replaced list rejected");
        f.fixLayout();ViewTreeObserver former=w;w=f.attachNew();former.fire();
        check(f.layouts==4&&former.count()==0,"old view pre-draw cannot update replacement");
        f.fixLayout();f.v2=false;w.fire();check(f.layouts==4,"style change rejects stale V2");
        f.v2=true;f.fixLayout();
        f.fragmentView.detach();check(w.count()==0&&f.fragmentView.attachListenerCount()==0,"detach auto-removes actual observer");
        f.fragmentView.attach(w);f.fixLayout();w.fire();check(f.layouts==5,"reattach replaces detached handle safely");
        f.fragmentView=new View();f.listView=new RecyclerListView();
        f.fixLayout();ViewTreeObserver floating=f.fragmentView.getViewTreeObserver();
        check(floating.count()==1,"unattached owner registers floating observer");
        ViewTreeObserver merged=new ViewTreeObserver();
        f.fragmentView.attach(merged);f.listView.attach(merged);
        check(!floating.isAlive()&&merged.count()==1,"floating listener merges into attached observer");
        merged.fire();check(f.layouts==6&&merged.count()==0,"merged observer fires once");
        f.fixLayout();f.listView.detach();merged.fire();
        check(f.layouts==6&&merged.count()==0,"detached list rejects");
        f.listView.attach(merged);f.fixLayout();f.clear();check(merged.count()==0,"attached teardown removes");
        w=f.attachNew();f.config.owner=0;f.fixLayout();check(w.count()==0,"unknown account owner");
        f.config.owner=1;f.v2=false;f.fixLayout();w.fire();
        check(f.layouts==7&&w.count()==0,"legacy normal one-shot behavior unchanged");
        System.out.println(assertions+" steady/late/rebuild/detach/merge/legacy pre-draw owner cases passed");
    }
}
'''.replace("FIX",fix).replace("CANCEL",cancel).replace("CLEANUP_CALL",cleanup_call)

jar=os.environ.get("PROFILE_ANDROIDX_CORE_JAR")
if jar and not Path(jar).is_file():
    raise SystemExit("PROFILE_ANDROIDX_CORE_JAR does not exist")
with tempfile.TemporaryDirectory() as td:
    d=Path(td)
    files={"android/view/View.java":view,"android/view/ViewTreeObserver.java":observer,"PredrawOwnerCheck.java":harness}
    if not jar:files["androidx/core/view/OneShotPreDrawListener.java"]=fallback
    for name,contents in files.items():
        path=d/name;path.parent.mkdir(parents=True,exist_ok=True);path.write_text(contents)
    cp=["-cp",jar] if jar else []
    subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main",*cp,"-d",td,*[str(d/name) for name in files]],check=True)
    print("Lifecycle backend:", "actual configured AndroidX class" if jar else "host observer adapter (set PROFILE_ANDROIDX_CORE_JAR for real library)")
    subprocess.run(["java","-cp",td+(os.pathsep+jar if jar else ""),"PredrawOwnerCheck"],check=True)
