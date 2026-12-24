#!/usr/bin/env python3
"""Actual wrapper-level accessibility scope; synthetic nodes/events, no real account metadata."""
from pathlib import Path
import os,subprocess,tempfile,sys
root=Path(__file__).resolve().parents[2]
source_path=root/'TMessagesProj/src/main/java/org/telegram/ui/Cells/ProfileChannelCell.java'
p=Path(sys.argv[1]).read_text() if len(sys.argv)>1 else source_path.read_text()
def method(sig):
 a=p.find(sig)
 if a<0:return ''
 b=p.index('{',a)+1;depth=1
 while depth:
  depth+=(p[b]=='{')-(p[b]=='}');b+=1
 return p[a:b]
sigs=[
 'private boolean isCurrentProfileV2ChannelOwner()',
 'private boolean isRetiredProfileV2ChannelOwner()',
 'public int getImportantForAccessibility()',
 'public void addChildrenForAccessibility(ArrayList<View> outChildren)',
 'public boolean onRequestSendAccessibilityEvent(View child, AccessibilityEvent event)',
 'public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info)',
 'public boolean dispatchPopulateAccessibilityEvent(AccessibilityEvent event)',
 'public boolean performAccessibilityAction(int action, Bundle arguments)']
methods='\n'.join(method(s) for s in sigs)
source='''
import java.util.*;
class Check {
 static class UserConfig {
  static int selectedAccount;
  static UserConfig[] slots={new UserConfig(7),new UserConfig(8)};
  long owner;UserConfig(long id){owner=id;}long getClientUserId(){return owner;}
  static UserConfig getInstance(int i){return slots[i];}
 }
 static class Bundle{}
 static class AccessibilityEvent{
  final List<String> text=new ArrayList<>();String desc;
  List<String> getText(){return text;}void setContentDescription(String s){desc=s;}
 }
 static class AccessibilityNodeInfo{
  static class AccessibilityAction{}
  final ArrayList<AccessibilityAction> actions=new ArrayList<>();
  String text,desc;boolean visible=true,enabled=true,clickable=true,longClickable=true,focusable=true;
  void setText(String s){text=s;}void setContentDescription(String s){desc=s;}
  void setVisibleToUser(boolean b){visible=b;}void setEnabled(boolean b){enabled=b;}
  void setClickable(boolean b){clickable=b;}void setLongClickable(boolean b){longClickable=b;}void setFocusable(boolean b){focusable=b;}
  List<AccessibilityAction> getActionList(){return actions;}void removeAction(AccessibilityAction a){actions.remove(a);}
 }
 static class View {
  static final int IMPORTANT_FOR_ACCESSIBILITY_AUTO=0,IMPORTANT_FOR_ACCESSIBILITY_YES=1,IMPORTANT_FOR_ACCESSIBILITY_NO=2,IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS=4;
  int importance=IMPORTANT_FOR_ACCESSIBILITY_YES;
  View parent;
  int getImportantForAccessibility(){return importance;}
  // Framework ancestor rule (modeled): even an important child is omitted
  // when the ancestor dynamically hides descendants.
  boolean isImportantForAccessibility(){
   for(View a=this;a!=null;a=a.parent)if(a.getImportantForAccessibility()==IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS)return false;
   return importance!=IMPORTANT_FOR_ACCESSIBILITY_NO;
  }
 }
 static class FrameLayout extends View {
  final View title=new View(),count=new View();
  int childCalls,eventCalls,nodeCalls,populateCalls,actionCalls;
  FrameLayout(){title.parent=count.parent=this;}
  public void addChildrenForAccessibility(ArrayList<View> out){childCalls++;out.add(title);out.add(count);}
  public boolean onRequestSendAccessibilityEvent(View child,AccessibilityEvent event){eventCalls++;return true;}
  public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo n){
   nodeCalls++;n.text="synthetic";n.desc="synthetic";n.actions.add(new AccessibilityNodeInfo.AccessibilityAction());
  }
  public boolean dispatchPopulateAccessibilityEvent(AccessibilityEvent event){populateCalls++;event.text.add("synthetic");event.desc="synthetic";return true;}
  public boolean performAccessibilityAction(int a,Bundle b){actionCalls++;return true;}
 }
 static class ProfileChannelCell extends FrameLayout {
  int profileV2Account;long profileV2Owner;Object profileV2Header;
  ProfileChannelCell(int slot,boolean v2){profileV2Account=slot;profileV2Owner=UserConfig.getInstance(slot).owner;profileV2Header=v2?new Object():null;}
  METHODS
 }
 static void req(boolean b,String why){if(!b)throw new AssertionError(why);}
 public static void main(String[] args){
  if(args[0].equals("baseline")){
   ProfileChannelCell p=new ProfileChannelCell(0,true);UserConfig.slots[0].owner=99;
   ArrayList<View> children=new ArrayList<>();p.addChildrenForAccessibility(children);
   req(children.isEmpty(),"retired wrapper still enumerates header/count descendants");return;
  }
  int n=0;
  for(int account=0;account<2;account++)for(int selected=0;selected<2;selected++)
  for(boolean v2:new boolean[]{false,true})for(boolean retired:new boolean[]{false,true})
  for(int nativeMode:new int[]{View.IMPORTANT_FOR_ACCESSIBILITY_AUTO,View.IMPORTANT_FOR_ACCESSIBILITY_YES,View.IMPORTANT_FOR_ACCESSIBILITY_NO}){
   UserConfig.slots[0].owner=7;UserConfig.slots[1].owner=8;UserConfig.selectedAccount=selected;
   ProfileChannelCell p=new ProfileChannelCell(account,v2);p.importance=nativeMode;
   if(retired)UserConfig.getInstance(account).owner=99;
   boolean hidden=v2&&retired;
   req(p.getImportantForAccessibility()==(hidden?View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS:nativeMode),"preserve native wrapper role");
   req(p.title.isImportantForAccessibility()==!hidden&&p.count.isImportantForAccessibility()==!hidden,"ancestor descendant gate");
   ArrayList<View> children=new ArrayList<>();View sibling=new View();children.add(sibling);
   p.addChildrenForAccessibility(children);
   req(children.size()==(hidden?1:3)&&children.get(0)==sibling,"do not clear other parent children");
   req(p.childCalls==(hidden?0:1),"native traversal only current owner");
   AccessibilityEvent e=new AccessibilityEvent();e.text.add("synthetic prior");e.desc="old";
   req(p.onRequestSendAccessibilityEvent(p.title,e)==!hidden&&p.eventCalls==(hidden?0:1),"child event gate");
   AccessibilityNodeInfo info=new AccessibilityNodeInfo();p.onInitializeAccessibilityNodeInfo(info);
   req((info.text!=null)==!hidden&&(info.desc!=null)==!hidden&&info.visible==!hidden&&info.enabled==!hidden,"direct wrapper node data");
   req(!info.actions.isEmpty()==!hidden&&info.clickable==!hidden&&info.longClickable==!hidden&&info.focusable==!hidden,"node actions");
   req(p.dispatchPopulateAccessibilityEvent(e)==!hidden&&p.populateCalls==(hidden?0:1),"wrapper population");
   if(hidden)req(e.getText().isEmpty()&&e.desc==null,"retired wrapper event cleared");
   req(p.performAccessibilityAction(16,new Bundle())==!hidden&&p.actionCalls==(hidden?0:1),"direct wrapper action");
   n++;
  }
  System.out.println("PASS: "+n+" wrapper hierarchy/node/child-event/direct-action cases across captured owner/selected/legacy/native role");
 }
}
'''.replace('METHODS',methods)
with tempfile.TemporaryDirectory() as tmp:
 f=Path(tmp)/'Check.java';f.write_text(source)
 subprocess.run([os.environ.get('JAVAC','javac'),'-d',tmp,str(f)],check=True)
 subprocess.run(['java','-cp',tmp,'Check','baseline' if len(sys.argv)>1 else 'all'],check=True)
