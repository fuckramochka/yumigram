#!/usr/bin/env python3
"""Exercise the production player dialog owner against native dismiss ordering.
Synthetic host UI objects; no Android runtime or actual audio session."""
from pathlib import Path
import os, subprocess, tempfile

root = Path(__file__).resolve().parents[2]
ui = root / 'TMessagesProj/src/main/java/org/telegram/ui'
source = (ui / 'YumiPlayerSettingsActivity.java').read_text()
def block(src, needle):
    start = src.index(needle); end = src.index('{', start) + 1; level = 1
    while level:
        level += (src[end] == '{') - (src[end] == '}'); end += 1
    return src[start:end]

dismiss = block((ui / 'ActionBar/AlertDialog.java').read_text(), 'public void dismiss()')
# New upstream AlertDialog separates pre-dismiss and real window removal.
# The callback registered by BaseFragment is the platform OnDismissListener,
# not the pre-dismiss listener; it runs after the animated exit removes the window.
window_dismiss = block((ui / 'ActionBar/AlertDialog.java').read_text(), 'private void dismissWindow()')
assert dismiss.index('dismissed = true;') < dismiss.index('onDismissListener.onDismiss(this);') < dismiss.index('dismissWindow();')
assert 'presenter.startExit()' in dismiss and 'super.dismiss();' in window_dismiss
assert 'return super.isShowing() && !isExiting();' in (ui / 'ActionBar/AlertDialog.java').read_text()
base = block((ui / 'ActionBar/BaseFragment.java').read_text(), 'public Dialog showDialog(Dialog dialog, boolean allowInTransition')
assert base.index('onDismissListener.onDismiss(dialog1)') < base.index('visibleDialog = null;', base.index('onDismissListener.onDismiss(dialog1)'))
route = block(source, 'private void showSleepTimerOptions(')
assert route.index('if (!modal.accepts(dialog)') < route.index('startSleepTimer(')
assert route.index('if (!modal.accepts(dialog)') < route.index('YumiPlayerController.cancelSleepTimer()')
assert 'modal.afterDismiss(dialog, () -> showCustomSleepTimer(modal));' in route
assert 'modal.afterDismiss(dialog, () -> modal.show(' in route
assert 'modal.show(builder.create());' in route
assert route.index('if (visibleDialog != null) return;') < route.index('new PlayerDialogOwner()')
custom = block(source, 'private void showCustomSleepTimer(')
assert custom.index('if (!modal.accepts(dialog)) return;') < custom.index('startSleepTimer(minutes)')
assert 'timerDialog.setDismissDialogByButtons(false);' in custom
assert 'modal.show(timerDialog);' in custom
preset = source[source.index('case ID_PRESETS:'):source.index('case ID_EQUALIZER:')]
assert preset.index('if (visibleDialog != null) break;') < preset.index('new PlayerDialogOwner()')
assert preset.index('if (!modal.accepts(d) || index < 0 || index >= options.length) return;') < preset.index('curve.preset(index)')

fixture = r'''
import java.util.*;
import org.telegram.messenger.UserConfig;
import android.content.DialogInterface;
class Context {}
class View {
 boolean attached = true;
 boolean isAttachedToWindow(){return attached;}
}
class AlertDialog implements DialogInterface {
 boolean dismissed, showing, deferExit; int shows, dismisses;
 java.util.function.Consumer<DialogInterface> callback;
 boolean isDismissed(){return dismissed;}
 boolean isShowing(){return showing&&!dismissed;}
 public void dismiss(){
  if(dismissed)return;
  dismissed=true;dismisses++;
  if(!deferExit)finishDismiss();
 }
 void finishDismiss(){
  if(!dismissed||!showing)return;
  showing=false; // platform callback after actual window removal
  if(callback!=null)callback.accept(this);
 }
}
class Handler {
 final ArrayDeque<Runnable> queue=new ArrayDeque<>();
 boolean accept=true;
 boolean post(Runnable task){if(!accept)return false;queue.add(task);return true;}
 void drain(){while(!queue.isEmpty())queue.remove().run();}
}
public class Test {
 Context activity=new Context(); View fragmentView=new View();
 int currentAccount=0; int playerPageAccount=currentAccount; long playerPageOwner=UserConfig.owner;
 boolean isFinished, paused, rejectShow;
 AlertDialog visibleDialog; final Handler timerHandler=new Handler();
 long playerDialogEpoch; int opened;
 Context getParentActivity(){return activity;}
 boolean isPaused(){return paused;}
 AlertDialog showDialog(AlertDialog d,java.util.function.Consumer<DialogInterface> cb){
  if(rejectShow)return null;
  if(visibleDialog!=null)throw new AssertionError("stacked modal");
  visibleDialog=d;
  d.callback=which->{
   cb.accept(which);
   if(which==visibleDialog)visibleDialog=null;
  };
  d.showing=true;d.shows++;opened++;
  return d;
 }
 OWNER
 static int assertions;
 static void check(boolean ok,String msg){assertions++;if(!ok)throw new AssertionError(msg);}
 public static void main(String[] args){
  Test t=new Test();
  PlayerDialogOwner m=t.new PlayerDialogOwner();
  AlertDialog first=new AlertDialog(), second=new AlertDialog();
  m.show(first);
  check(m.accepts(first)&&!m.accepts(second),"only displayed modal");
  m.afterDismiss(first,()->{check(!first.isShowing(),"native first dialog detached before followup");m.show(second);});
  check(first.dismissed&&!first.showing&&t.visibleDialog==null&&!m.accepts(first),"dismiss before followup");
  check(second.shows==0&&t.timerHandler.queue.size()==1,"one queued next modal");
  m.afterDismiss(first,()->{throw new AssertionError("old callback replay");});
  t.timerHandler.drain();
  check(second.shows==1&&m.accepts(second)&&first.shows==1,"native custom once");
  second.dismiss(); t.timerHandler.drain();
  check(t.visibleDialog==null&&t.timerHandler.queue.isEmpty(),"ordinary cancel opens nothing");

  for(int scenario=0;scenario<9;scenario++){
   Test page=new Test();
   UserConfig.selectedAccount=0;UserConfig.owner=7;
   PlayerDialogOwner pending=page.new PlayerDialogOwner();
   AlertDialog displayed=new AlertDialog(); pending.show(displayed);
   int[] calls={0};
   pending.afterDismiss(displayed,()->calls[0]++);
   switch(scenario){
    case 0: page.isFinished=true; break;
    case 1: page.paused=true; break;
    case 2: page.fragmentView=new View(); break;
    case 3: page.fragmentView.attached=false; break;
    case 4: page.activity=new Context(); break;
    case 5: UserConfig.selectedAccount=1;break;
    case 6: UserConfig.owner=8;break;
    case 7: page.new PlayerDialogOwner();break; // newer owner supersedes queued modal
    case 8: page.visibleDialog=new AlertDialog();break;
   }
   page.timerHandler.drain();
   check(calls[0]==0,"retired modal continuation rejected "+scenario);
  }
  UserConfig.selectedAccount=0;UserConfig.owner=7;
  Test p=new Test();PlayerDialogOwner guarded=p.new PlayerDialogOwner();AlertDialog old=new AlertDialog();
  guarded.show(old);p.fragmentView=new View();
  check(!guarded.accepts(old),"obsolete displayed action");
  guarded.afterDismiss(old,()->{throw new AssertionError("obsolete callback");});
  check(!old.dismissed&&p.timerHandler.queue.isEmpty(),"stale action cannot dismiss new UI");
  Test r=new Test();PlayerDialogOwner reject=r.new PlayerDialogOwner();r.rejectShow=true;
  AlertDialog denied=new AlertDialog();reject.show(denied);
  check(!reject.accepts(denied)&&r.visibleDialog==null,"failed presentation");
  r.rejectShow=false;AlertDialog retry=new AlertDialog();reject.show(retry);
  check(reject.accepts(retry),"retry valid owner");
  r.timerHandler.accept=false;reject.afterDismiss(retry,()->{throw new AssertionError("failed post");});
  check(r.visibleDialog==null&&r.timerHandler.queue.isEmpty(),"rejected continuation remains closed");
  Test d=new Test();PlayerDialogOwner owner=d.new PlayerDialogOwner();AlertDialog a=new AlertDialog(),b=new AlertDialog();
  owner.show(a);owner.show(b);
  check(owner.accepts(a)&&b.shows==0,"duplicate show refuses to stack");
  Test animated=new Test();PlayerDialogOwner animationOwner=animated.new PlayerDialogOwner();
  AlertDialog exiting=new AlertDialog(),next=new AlertDialog();exiting.deferExit=true;animationOwner.show(exiting);
  animationOwner.afterDismiss(exiting,()->animationOwner.show(next));
  check(exiting.dismissed&&exiting.showing&&!exiting.isShowing()&&animated.visibleDialog==exiting,
      "exit reports not showing before actual window removal");
  animated.timerHandler.drain();
  check(next.shows==0&&animated.timerHandler.queue.isEmpty(),"no second modal during exit animation");
  exiting.finishDismiss();
  check(animated.visibleDialog==null&&animated.timerHandler.queue.size()==1,"real dismissal schedules continuation only now");
  animated.timerHandler.drain();check(next.shows==1&&animationOwner.accepts(next),"animated exit then one real follow-up");
  Test replacedBeforeOpen=new Test();
  UserConfig.owner=8;
  PlayerDialogOwner newOwner=replacedBeforeOpen.new PlayerDialogOwner();
  AlertDialog unavailable=new AlertDialog();
  newOwner.show(unavailable);
  check(!newOwner.accepts(unavailable)&&replacedBeforeOpen.visibleDialog==null&&unavailable.shows==0,
       "owner replacement before opening dialog cannot be adopted by stale page");
  UserConfig.owner=7;
  System.out.println(assertions+" extracted player dialog ownership and sequential native-dismiss checks passed");
 }
}
'''.replace(' OWNER', block(source, 'private boolean matchesPlayerPageOwner()') + '\n' + block(source, 'private final class PlayerDialogOwner'))

jdk = Path(os.environ.get('JAVA_HOME', str(root.parent / 'T8-QA/jdk')))
with tempfile.TemporaryDirectory(prefix='yumior-player-dialog-owner-') as tmp:
    p=Path(tmp)
    (p/'android/content').mkdir(parents=True)
    (p/'android/content/DialogInterface.java').write_text('package android.content; public interface DialogInterface {void dismiss();}')
    (p/'org/telegram/messenger').mkdir(parents=True)
    (p/'org/telegram/messenger/UserConfig.java').write_text('package org.telegram.messenger; public class UserConfig {public static final int MAX_ACCOUNT_COUNT=16;public static int selectedAccount;public static long owner=7;public static UserConfig getInstance(int a){return new UserConfig();}public long getClientUserId(){return owner;}}')
    (p/'Test.java').write_text(fixture)
    subprocess.run([str(jdk/'bin/javac'),'-d',tmp,*map(str,p.rglob('*.java'))], check=True)
    subprocess.run([str(jdk/'bin/java'),'-cp',tmp,'Test'], check=True)
