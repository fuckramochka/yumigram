#!/usr/bin/env python3
"""Appearance contrast and fragment-owned modal acceptance. Host fixtures, not Android runtime."""
from pathlib import Path
import subprocess
import sys
import tempfile

root = Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[2]
ui = root/'TMessagesProj/src/main/java/org/telegram/ui'
src = (ui/'YumiInterfaceSettingsActivity.java').read_text()
style = (ui/'Components/yumior/YumiorStyle.java').read_text()

def block(text, needle):
    start=text.index(needle); opening=text.index('{',start); depth=1
    for i in range(opening+1,len(text)):
        depth+=(text[i]=='{')-(text[i]=='}')
        if not depth:return text[start:i+1]
    raise AssertionError(needle)

summary=block(src,'private void appendAppliedStyleSummary(')
assert 'ThemeBind.backgroundColor(summary, Theme.key_windowBackgroundWhite, tideDialogProvider())' in summary
assert 'YumiorStyle.outlineFeedback(t.rowSurface, t.ink, YumiorStyle.CHOICE_RADIUS_DP)' in summary
assert 'RippleDrawable' not in summary and 'YumiorStyle.ripple' not in summary
preview=block(src,'private View createVariantPreview(')
assert 'int cardFill = ColorUtils.compositeColors(background.getColor().getDefaultColor(), backing);' in preview
assert 'name.setTextColor(PickerStateColors.withContrast(text, text, cardFill, 4.5))' in preview
feedback=block(style,'public static Drawable outlineFeedback(')
stroke=block(style,'private static Drawable feedbackOutline(')
assert 'YumiorTokens.ensure(ink, backingFill, 3)' in feedback
assert 'RippleDrawable' not in feedback and 'stroke.setColor(0x00000000);' in stroke
assert feedback.index('-android.R.attr.state_enabled') < feedback.index('android.R.attr.state_pressed') < feedback.index('android.R.attr.state_focused')
assert 'feedbackOutline(contrastOutline, radiusDp, 3)' in feedback
assert 'feedbackOutline(contrastOutline, radiusDp, 2)' in feedback

for head in ['showImportProfileDialog(', 'showSavePresetDialog(', 'showRenamePresetDialog(',
             'showYumiSpaceNameDialog(', 'showYumiSpaceIconDialog(']:
    route=block(src,'private void '+head)
    assert 'AppearanceDialogOwner modal = new AppearanceDialogOwner(context)' in route
    assert 'if (!modal.current()) return;' in route
    assert 'modal.show(new org.telegram.ui.ActionBar.AlertDialog.Builder(' in route
    assert 'if (!modal.accepts(dialog)) return;' in route
    assert '}).show();' not in route
imp=block(src,'private void showImportProfileDialog(')
assert imp.index('dialog.dismiss();') < imp.index('modal.show(new org.telegram.ui.ActionBar.AlertDialog.Builder', imp.index('dialog.dismiss();'))
assert 'if (!modal.accepts(previewDialog)) return;' in imp
assert imp.index('previewDialog, previewWhich') < imp.index('YumiConfig.setUiVariantProfile(imported)')
longclick=block(src,'protected boolean onLongClick(')
assert 'if (!modal.current() || view == null || !view.isAttachedToWindow()) return false;' in longclick
assert longclick.index('dialog.dismiss();') < longclick.index('showRenamePresetDialog(preset)')
assert 'if (!modal.accepts(deleteDialog)) return;' in longclick
reset=block(src,'case ID_RESET_PROFILE: {')
assert 'modal.show(new org.telegram.ui.ActionBar.AlertDialog.Builder' in reset
assert 'if (!modal.accepts(dialog) || UiStyleManager.getCurrent() != resetStyle) return;' in reset
assert reset.index('modal.accepts(dialog)') < reset.index('YumiConfig.setUiVariantProfile(defaults)')
studio=block(src,'private void showVariantPreviewStudio(')
assert 'showDialog(sheet, dismissed -> {' in studio and 'sheet.show();' not in studio
assert 'selection[0] = true;' in studio and 'selection[0] = false;' in studio
assert studio.index('showDialog(sheet, dismissed ->') < studio.index('stageStyle(style, restoreFocus[0])')
assert 'previewStudioEpoch++;' in block(src,'public void onPause()')
move=longclick.split('} else if (canEditSpace(filter.id)) {',1)[1]
assert 'getDialogFilters();' in move
assert 'canMove(\n                                    currentAccount, filter.id, action, currentFilters)' in move
assert move.index('getDialogFilters();') < move.index('YumiSpaceOrder.canMove(') < move.index('YumiSpaceOrder.move(')
assert 'orderedCustomIds(currentAccount, currentFilters)' in move
assert 'describeSpaceOrder(after, currentFilters)' in move
owner=block(src,'private final class AppearanceDialogOwner')
assert 'showDialog(builder.create())' in owner and 'dialog.isShowing()' in owner
# Telegram's actual item-click API takes android.content.DialogInterface,
# unlike action buttons. A host test using AlertDialog for both hides javac errors.
native = (ui/'ActionBar/AlertDialog.java').read_text()
assert 'public Builder setItems(CharSequence[] items, final OnClickListener onClickListener)' in native
assert 'onClickListener.onClick(AlertDialog.this, (Integer) v.getTag())' in native
assert 'boolean accepts(android.content.DialogInterface candidate)' in owner
assert 'dialog.isDismissed()' not in longclick
assert 'dialog.isDismissed()' not in block(src,'private void showYumiSpaceIconDialog(')

# Exercise extracted actual owner predicate/method against synthetic page/account/window states.
with tempfile.TemporaryDirectory() as tmp:
    d=Path(tmp)
    java=d/'Test.java'
    owner=owner.replace('org.telegram.ui.ActionBar.AlertDialog','AlertDialog').replace('android.content.DialogInterface','DialogInterface')
    java.write_text('''
public class Test{
 static class Context{}
 static class View{boolean attached=true;boolean isAttachedToWindow(){return attached;}}
 static class UserConfig{
   static int selectedAccount=1;static long user=123;
   static UserConfig getInstance(int account){return new UserConfig();}
   long getClientUserId(){return user;}
 }
 interface DialogInterface {void dismiss();}
 interface ItemClick {void onClick(DialogInterface dialog,int which);}
 static class AlertDialog implements DialogInterface{
   boolean dismissed,showing=true;
   public void dismiss(){dismissed=true;}
   boolean isDismissed(){return dismissed;} boolean isShowing(){return showing;}
   static class Builder{AlertDialog create(){return new AlertDialog();}}
 }
 View fragmentView=new View();int currentAccount=1,shows;boolean isFinished;
 Context parent=new Context();Context getParentActivity(){return parent;}
 void showDialog(AlertDialog dialog){shows++;}
'''+owner+'''
 void expect(boolean c,String s){if(!c)throw new AssertionError(s);}
 void run(){
   AppearanceDialogOwner o=new AppearanceDialogOwner(parent);AlertDialog dialog=new AlertDialog();
   expect(o.current()&&o.accepts(dialog),"valid active owner");o.show(new AlertDialog.Builder());
   expect(shows==1,"fragment-managed show");
   dialog.dismissed=true;expect(!o.accepts(dialog),"dismissed callback rejected");dialog.dismissed=false;
   dialog.showing=false;expect(!o.accepts(dialog),"hidden callback rejected");dialog.showing=true;
   expect(!o.accepts(null),"missing dialog rejected");
   View page=fragmentView;fragmentView.attached=false;expect(!o.current(),"detached");
   o.show(new AlertDialog.Builder());expect(shows==1,"detached show rejected");
   page.attached=true;fragmentView=new View();expect(!o.current(),"replaced view");
   fragmentView=page;Context context=parent;parent=new Context();expect(!o.current(),"replaced activity");
   parent=context;isFinished=true;expect(!o.current(),"destroyed");isFinished=false;
   currentAccount=2;expect(!o.current(),"changed fragment account");currentAccount=1;
   UserConfig.selectedAccount=2;expect(!o.current(),"changed selected account");UserConfig.selectedAccount=1;
   UserConfig.user=321;expect(!o.current(),"reused account slot");UserConfig.user=123;
   expect(o.accepts(dialog),"restored current fixture");
   int[] hits={0};
   ItemClick item=(candidate,which)->{if(!o.accepts(candidate))return;hits[0]++;candidate.dismiss();};
   item.onClick(()->{},0);expect(hits[0]==0,"foreign Android dialog rejected");
   item.onClick(dialog,0);expect(hits[0]==1&&dialog.dismissed,"real item callback type accepted");
   item.onClick(dialog,0);expect(hits[0]==1,"dismissed item callback rejected");
   System.out.println("PASS 17 extracted actual appearance dialog owner checks");
 }
 public static void main(String[] args){new Test().run();}
}
''')
    subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-d',str(d),str(java)],check=True)
    subprocess.run(['java','-cp',str(d),'Test'],check=True)
with tempfile.TemporaryDirectory() as tmp:
    d=Path(tmp)
    java=d/'StudioReplay.java'
    java.write_text('''import java.util.function.Consumer;
public class StudioReplay{
 static class Context{}
 static class View{
   boolean attached=true,touch; Consumer<View> click;
   boolean isAttachedToWindow(){return attached;} boolean isInTouchMode(){return touch;}
   void setOnClickListener(Consumer<View> c){click=c;}
   void tap(){click.accept(this);}
 }
 enum InterfaceStyle{YUMI,PIXEL,STANDARD}
 static class UiStyleManager{static InterfaceStyle active=InterfaceStyle.YUMI;static InterfaceStyle getCurrent(){return active;}}
 static class PickerKeyboardFocus{static boolean shouldReturnTo(View v){return !v.touch;}}
 static class BottomSheet{
   boolean dismissed,showing; Consumer<BottomSheet> dismissal;
   boolean isDismissed(){return dismissed;} boolean isShowing(){return showing;}
   void dismiss(){dismissed=true;}
   void finish(){showing=false;if(dismissal!=null)dismissal.accept(this);}
   static class Builder{
    Builder(Context c,boolean b,Object p){}
    Builder setCustomView(View v){return this;} Builder setApplyTopPadding(boolean b){return this;}
    Builder setApplyBottomPadding(boolean b){return this;} void setUseFullWidth(boolean b){}void setUseFullscreen(boolean b){}
    BottomSheet create(){return new BottomSheet();}
   }
 }
 record StudioContent(View root,View cancel,View select,boolean previewingActive){}
 StudioContent controls;
 BottomSheet shown; long previewStudioEpoch; boolean current=true,paused;int stages;boolean focus;
 class AppearanceDialogOwner{
   AppearanceDialogOwner(Context c){} boolean current(){return current;}
 }
 Object getResourceProvider(){return null;}boolean isPaused(){return paused;}
 StudioContent createStudioContent(Context c,InterfaceStyle s){
  controls=new StudioContent(new View(),new View(),new View(),UiStyleManager.active==s);return controls;
 }
 void showDialog(BottomSheet s,Consumer<BottomSheet> cb){shown=s;s.showing=true;s.dismissal=cb;}
 void stageStyle(InterfaceStyle s,boolean f){stages++;focus=f;}
'''+studio+'''
 void ck(boolean yes,String s){if(!yes)throw new AssertionError(s);}
 void open(InterfaceStyle s){showVariantPreviewStudio(new Context(),s,new View());}
 void run(){
  open(InterfaceStyle.PIXEL);controls.select.tap();
  ck(stages==0,"no stage before window dismiss");controls.select.tap();shown.finish();
  ck(stages==1&&focus,"one explicit selection+keyboard focus");shown.finish();ck(stages==1,"duplicate completion inert");
  open(InterfaceStyle.PIXEL);controls.cancel.tap();shown.finish();ck(stages==1,"cancel");
  open(InterfaceStyle.PIXEL);shown.dismiss();shown.finish();ck(stages==1,"back/drag");
  open(InterfaceStyle.YUMI);controls.select.tap();shown.finish();ck(stages==1,"active style inert");
  open(InterfaceStyle.PIXEL);controls.select.tap();paused=true;previewStudioEpoch++;paused=false;shown.finish();ck(stages==1,"pause/resume retires");
  open(InterfaceStyle.PIXEL);controls.select.tap();current=false;shown.finish();ck(stages==1,"stale attachment/account");current=true;
  open(InterfaceStyle.PIXEL);controls.select.tap();BottomSheet old=shown;open(InterfaceStyle.STANDARD);old.finish();ck(stages==1,"new sheet retires old receipt");
  controls.select.tap();UiStyleManager.active=InterfaceStyle.PIXEL;shown.finish();ck(stages==1,"style changed");UiStyleManager.active=InterfaceStyle.YUMI;
  open(InterfaceStyle.PIXEL);controls.select.touch=true;controls.select.tap();shown.finish();ck(stages==2&&!focus,"touch does not steal keyboard focus");
  paused=true;BottomSheet before=shown;open(InterfaceStyle.PIXEL);ck(shown==before,"paused cannot open");
  System.out.println("PASS 12 extracted actual Studio selection/dismiss/ownership cases");
 }
 public static void main(String[] args){new StudioReplay().run();}
}
''')
    subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-d',str(d),str(java)],check=True)
    subprocess.run(['java','-cp',str(d),'StudioReplay'],check=True)
with tempfile.TemporaryDirectory() as tmp:
    d=Path(tmp)
    java=d/'MoveReplay.java'
    moveBody=block(longclick,'else if (canEditSpace(filter.id)) {')
    moveBody=moveBody.replace('else if (canEditSpace(filter.id))','if (canEditSpace(filter.id))',1)
    moveBody=moveBody.replace('org.telegram.messenger.yumigram.style.','').replace('org.telegram.messenger.yumigram.settings.','')
    java.write_text('''import java.util.*;
public class MoveReplay{
 static class MessagesController{
  static ArrayList<DialogFilter> latest=new ArrayList<>();
  static MessagesController getInstance(int a){return new MessagesController();}
  ArrayList<DialogFilter> getDialogFilters(){return latest;}
  static class DialogFilter{int id;DialogFilter(int i){id=i;}}
 }
 static class YumiSpaceOrder{
  static int attempts;static List<MessagesController.DialogFilter> passed;
  static List<Integer> orderedCustomIds(int a,ArrayList<MessagesController.DialogFilter> fs){
   ArrayList<Integer> out=new ArrayList<>();for(var f:fs)out.add(f.id);return out;}
  static boolean canMove(int a,int id,int direction,ArrayList<MessagesController.DialogFilter> fs){
   int i=orderedCustomIds(a,fs).indexOf(id);return i>=0&&i+direction>=0&&i+direction<fs.size();}
  static boolean move(int a,int id,int direction,ArrayList<MessagesController.DialogFilter> fs){
   attempts++;passed=fs;int i=orderedCustomIds(a,fs).indexOf(id);Collections.swap(fs,i,i+direction);return true;}
 }
 static class R{static class string{static int YumiSpacesTitle=1;}}
 static class YumiSettingsRegistry{static int changes;static void recordNamedChange(int id,String before,String after){changes++;}}
 int currentAccount=1,refresh;boolean editable=true;
 boolean canEditSpace(int id){return editable;}
 String describeSpaceOrder(List<Integer> ids,ArrayList<MessagesController.DialogFilter> fs){return ids.toString();}
 void updateList(){}void refreshYumiSpaces(){refresh++;}
 void callback(MessagesController.DialogFilter filter,int action,ArrayList<MessagesController.DialogFilter> filters){
'''+moveBody+'''
 }
 static ArrayList<MessagesController.DialogFilter> filters(int...ids){
  ArrayList<MessagesController.DialogFilter> out=new ArrayList<>();for(int id:ids)out.add(new MessagesController.DialogFilter(id));return out;}
 void ck(boolean c,String m){if(!c)throw new AssertionError(m);}
 void run(){
  ArrayList<MessagesController.DialogFilter> captured=filters(1,2,3);
  var subject=captured.get(1);
  MessagesController.latest=filters(2,3,1);callback(subject,-1,captured);
  ck(YumiSpaceOrder.attempts==0,"now at edge must not move old index");
  MessagesController.latest=filters(1,3);callback(subject,1,captured);
  ck(YumiSpaceOrder.attempts==0,"removed filter cannot move");
  MessagesController.latest=filters(3,2,1);var now=MessagesController.latest;callback(subject,1,captured);
  ck(YumiSpaceOrder.attempts==1&&YumiSpaceOrder.passed==now,"actual replacement array used");
  ck(YumiSpaceOrder.orderedCustomIds(1,captured).equals(List.of(1,2,3)),"obsolete array untouched");
  ck(YumiSpaceOrder.orderedCustomIds(1,now).equals(List.of(3,1,2))&&YumiSettingsRegistry.changes==1&&refresh==1,"current move/history/refresh once");
  System.out.println("PASS 5 extracted actual folder move callback routing cases");
 }
 public static void main(String[] a){new MoveReplay().run();}
}
''')
    subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-d',str(d),str(java)],check=True)
    subprocess.run(['java','-cp',str(d),'MoveReplay'],check=True)
print('PASS appearance title/transparent feedback source and managed form/dismiss routes')
