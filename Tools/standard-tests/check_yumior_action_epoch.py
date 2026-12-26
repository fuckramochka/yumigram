#!/usr/bin/env python3
"""Exercise actual render-bound action token and detach/recycle helpers (host)."""
from pathlib import Path
import subprocess
import sys
import tempfile

repo = Path(sys.argv[1] if len(sys.argv) > 1 else '.').resolve()
base = repo / 'TMessagesProj/src/main/java/org/telegram/ui/Components'
adapter = (base / 'UniversalAdapter.java').read_text()
recycler = (base / 'UniversalRecyclerView.java').read_text()


def block(source, signature):
    start = source.index(signature)
    brace = source.index('{', start)
    balance = 1
    end = brace + 1
    while balance:
        balance += (source[end] == '{') - (source[end] == '}')
        end += 1
    return source[start:end]


for callback, helper in [
    ('onViewDetachedFromWindow', 'invalidateYumiorDetachedAction'),
    ('onViewRecycled', 'clearYumiorRecycledAction'),
]:
    method = block(adapter, f'public void {callback}(')
    assert f'{helper}(holder.itemView);' in method
    assert f'super.{callback}(holder);' in method

parts = '\n'.join(block(adapter, sig) for sig in [
    'static final class NativeActionIdentity',
    'private void bindYumiorAction(',
    'NativeActionIdentity getYumiorBoundAction(',
    'private void invalidateYumiorDetachedAction(',
    'private void clearYumiorRecycledAction(',
    'static final class NativeFocusState',
])
capture = block(recycler, 'protected java.util.function.BooleanSupplier captureItemActionGuard(')
gate = block(recycler, 'private boolean canDispatchYumiorRow(')
code = '''import java.util.*;
import java.util.function.BooleanSupplier;
public class EpochCheck {
 static final int NO_POSITION = -1;
 static final class TextUtils {
  static boolean equals(CharSequence a, CharSequence b) { return Objects.equals(a,b); }
 }
 static final class UItem {
  int id=10, viewType=1, iconResId; Object object, object2; CharSequence text="First", textValue="On";
  boolean checked, enabled=true, locked, accent, red;
 }
 static class View {
  boolean enabled=true, attached=true, scoped=true, touchFocus=false;
  int focus=16, position=0;
  boolean isEnabled(){return enabled;} boolean isAttachedToWindow(){return attached;}
  int getFocusable(){return focus;} boolean isFocusableInTouchMode(){return touchFocus;}
  void setFocusable(int v){focus=v;} void setFocusableInTouchMode(boolean v){touchFocus=v;}
 }
 static final class UniversalAdapter {
  WeakHashMap<View,NativeActionIdentity> yumiTideBoundActions;
  WeakHashMap<View,NativeFocusState> yumiTideFocusStates;
  UItem item = new UItem();
  UItem getItem(int position) { return position==0 ? item : null; }
  boolean isYumiTideExplicitNativeAction(UItem item){return false;}
  boolean isYumiTideNativeActionRow(View view){return view.scoped;}
  boolean isYumiTideNativeActionPosition(int p){return p==0;}
  __ADAPTER__
 }
 static class Base { protected BooleanSupplier captureItemActionGuard(View v,int p){return null;} }
 static final class ListView extends Base {
  final UniversalAdapter adapter=new UniversalAdapter();
  int getChildAdapterPosition(View view){return view.position;}
  __CAPTURE__
  __GATE__
 }
 static int count;
 static void check(boolean b,String msg){count++;if(!b)throw new AssertionError(msg);}
 static void bind(ListView list,View row){list.adapter.bindYumiorAction(row,list.adapter.item,true);}
 public static void main(String[] args) {
  ListView list=new ListView();View row=new View();UniversalAdapter a=list.adapter;
  bind(list,row);
  BooleanSupplier press=list.captureItemActionGuard(row,0);
  check(press.getAsBoolean(),"fresh A");
  a.item=new UItem();bind(list,row);
  check(press.getAsBoolean(),"equivalent consecutive bind retains token");
  a.item.text="Other";bind(list,row);
  check(!press.getAsBoolean(),"A -> B");
  a.item.text="First";bind(list,row);
  check(!press.getAsBoolean(),"A -> B -> A cannot resurrect old press");

  press=list.captureItemActionGuard(row,0);
  a.item.enabled=false;bind(list,row);
  check(!press.getAsBoolean(),"disable invalidates old press");
  a.item.enabled=true;bind(list,row);
  check(!press.getAsBoolean(),"disable + re-enable cannot resurrect press");

  press=list.captureItemActionGuard(row,0);
  a.item.checked=true;bind(list,row);a.item.checked=false;bind(list,row);
  check(!press.getAsBoolean(),"check reversal is not same interaction");

  // Actual favorites row keeps the same immutable target/title/author but
  // changes the rendered play/pause action icon and active presentation.
  a.item.object=new Object();a.item.text="Track";a.item.textValue="Artist";
  a.item.iconResId=24;a.item.accent=true;bind(list,row);
  press=list.captureItemActionGuard(row,0);
  a.item.iconResId=25; // play -> pause before a bind
  check(!press.getAsBoolean(),"actual controller action changed in current row");
  bind(list,row);
  check(!press.getAsBoolean(),"play -> pause rebind");
  a.item.iconResId=24;bind(list,row);
  check(!press.getAsBoolean(),"play -> pause -> play cannot revive press");
  press=list.captureItemActionGuard(row,0);
  a.item.accent=false;bind(list,row);a.item.accent=true;bind(list,row);
  check(!press.getAsBoolean(),"retired active affordance cannot revive press");
  press=list.captureItemActionGuard(row,0);
  a.item.locked=true;bind(list,row);a.item.locked=false;bind(list,row);
  check(!press.getAsBoolean(),"loading/available affordance cycle retires press");
  press=list.captureItemActionGuard(row,0);
  a.item.red=true;bind(list,row);a.item.red=false;bind(list,row);
  check(!press.getAsBoolean(),"destructive affordance cycle retires press");
  press=list.captureItemActionGuard(row,0);
  a.item.object2=Thread.State.RUNNABLE;bind(list,row);
  check(!press.getAsBoolean(),"explicit rendered action enum changed");
  check(list.captureItemActionGuard(row,0).getAsBoolean(),"fresh action still accepted");

  press=list.captureItemActionGuard(row,0);
  row.attached=false;
  a.invalidateYumiorDetachedAction(row);
  check(!press.getAsBoolean(),"detach");
  row.attached=true;
  check(!press.getAsBoolean(),"cached reattach without bind cannot resurrect");
  check(list.captureItemActionGuard(row,0).getAsBoolean(),"fresh cached reattached press accepted");

  press=list.captureItemActionGuard(row,0);
  a.yumiTideFocusStates=new WeakHashMap<>();
  a.yumiTideFocusStates.put(row,new UniversalAdapter.NativeFocusState(row));
  row.focus=1;row.touchFocus=true;
  a.clearYumiorRecycledAction(row);
  check(a.getYumiorBoundAction(row)==null,"recycle removes token");
  check(a.yumiTideFocusStates.isEmpty()&&row.focus==16&&!row.touchFocus,"recycle restores original focus state");
  bind(list,row);
  check(!press.getAsBoolean(),"recycle plus equal rebind cannot resurrect");
  check(list.captureItemActionGuard(row,0).getAsBoolean(),"new holder action accepted");

  press=list.captureItemActionGuard(row,0);
  row.scoped=false;a.bindYumiorAction(row,a.item,false);
  check(!press.getAsBoolean(),"flat route removes scoped token");
  check(list.captureItemActionGuard(row,0)==null,"unscoped retains native default");
  row.scoped=true;bind(list,row);
  check(!press.getAsBoolean(),"flat roundtrip cannot resurrect");

  View ordinary=new View();ordinary.scoped=false;
  a.invalidateYumiorDetachedAction(ordinary);a.clearYumiorRecycledAction(ordinary);
  check(ordinary.focus==16&&!ordinary.touchFocus&&a.getYumiorBoundAction(ordinary)==null,"unopted lifecycle unchanged");
  System.out.println("PASS "+count+" exact Yumior action token lifecycle assertions");
 }
}
'''.replace('__ADAPTER__', parts).replace('__CAPTURE__', capture).replace('__GATE__', gate)
with tempfile.TemporaryDirectory(prefix='yumior-action-epoch-') as tmp:
    path = Path(tmp) / 'EpochCheck.java'
    path.write_text(code)
    subprocess.run(['javac', '-d', tmp, str(path)], check=True)
    subprocess.run(['java', '-cp', tmp, 'EpochCheck'], check=True)
