#!/usr/bin/env python3
"""Compile extracted actual T4 group route with synthetic account/style/view stubs; not Android runtime."""
from pathlib import Path
import re,sys,subprocess,tempfile,xml.etree.ElementTree as ET,hashlib
root=Path(sys.argv[1]) if len(sys.argv)>1 else Path.cwd()
prefix=root/'TMessagesProj/src/main/java/org/telegram/ui'
src=(prefix/'YumiInterfaceSettingsActivity.java').read_text()
def block(s,needle):
 a=s.index(needle);i=s.index('{',a);level=1
 for j in range(i+1,len(s)):
  level+=(s[j]=='{')-(s[j]=='}')
  if level==0:return s[a:j+1]
 raise AssertionError(needle)
checks=0
def ck(b,msg):
 global checks
 assert b,msg
 checks+=1
factory=block(src,'static YumiInterfaceSettingsActivity forStylePreview(');ck('page.tideExplicitStylePreview = true;' in factory,'explicit route flag');ck('styleSelection.stage' in factory and 'setStyle' not in factory,'stage only')
fill=block(src,'protected void fillItems(')
ck('if (!compactTide) appendStyleRows(items, currentStyle, selectedStyle);' in fill,'fallback full picker')
ck('if (!compactTide) items.add(UItem.asHeader(YumiLocale.getString(R.string.YumiVariantCustomization)));' in fill,'compact primary headings stand alone, full fallback retains umbrella')
ck(fill.index('appendPrimaryChoices(items, profile, compactTide);') < fill.index('if (compactTide) {\n                // Keep every native preview'),'compact group-before-full-picker')
ck('currentStyle != InterfaceStyle.STANDARD_TELEGRAM && selectedStyle == currentStyle' in fill,'only applied nonstandard')
compact=fill[fill.index('if (compactTide) {\n                // Keep every native preview'):]
ck(compact.index('appendReducedMotion(items, profile);') < compact.index('appendStyleRows(items, currentStyle, selectedStyle);'),'compact reduced-motion switch visible before full picker')
style=block(src,'private void appendStyleRows(')
for token in ['ID_VARIANT_PREVIEW','ID_STYLE_MD3','ID_STYLE_GLASS','ID_STYLE_YUMI','ID_STYLE_STANDARD','ID_APPLY_INTERFACE_STYLE','ID_DISCARD_INTERFACE_STYLE','styleTitle(selectedStyle)','pending ?','createVariantPreview']:
 ck(token in style,'actual full style picker '+token)
ck('items.add(previewItem)' in style,'full preview remains visible and reachable')
ck('getParentActivity()' in style,'existing preview context')
summary=block(src,'private void appendAppliedStyleSummary(')
ck('findPositionByItemId(ID_VARIANT_PREVIEW)' in summary and 'findPositionByItemId(ID_STYLE_MD3)' in summary,'status scrolls to real existing style chooser')
ck('getResourceProvider()' in summary and 'tideDialogProvider()' in summary,'native TIDE status')
primary=block(src,'private void appendPrimaryChoices(')
for group in ['DENSITY_COMPACT','DENSITY_COMFORTABLE','DENSITY_SPACIOUS','TEXT_SCALE_COMPACT','TEXT_SCALE_DEFAULT','TEXT_SCALE_LARGE','AVATAR_DEFAULT','AVATAR_CIRCLE','AVATAR_SOFT_SQUARE']:
 ck(primary.count('radioStyle(ID_'+group+',')==1,group)
ck('first.text, second.text, third.text' in src,'full localized a11y description')
ck('findFirstVisibleItemPosition()' in src and 'tideFirstChoiceId(anchorId)' in src,'measured rebind anchor')
ck('tideChoiceWidthPx = 0;' in src and 'width == tideChoiceWidthPx || width == 0' in src,'first fill and measured width gate')
# Verify no writes were added to the grouped route; original onClick stays only owner.
group=block(src,'private void appendTideChoice(')
for forbidden in ['YumiConfig.set','UiStyleManager.setStyle','recordProfileChange','applyProfileChanges']:
 ck(forbidden not in group,'no extra state write '+forbidden)
ck('onClick(choice, group[0], -1, 0f, 0f);' in group,'dispatch original UItem')
guard='if (item.view instanceof YumiorChoiceGroup) return;'
ck(guard in block(src,'protected void onClick('),'wrapper never dispatches')
for t in ['group[0].setClickable(true)','group[0].setFocusable(false)','group[0].setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO)','owner == 0 || owner != spaceOwner','YumiorChoiceGroup.MarkerMode.DENSITY','YumiorChoiceGroup.MarkerMode.TEXT_SIZE','YumiorChoiceGroup.MarkerMode.AVATAR']:
 ck(t in group,t)
ck('first < 0 ? null' in src and 'wasStyleSummary' in src and 'row.view == tideStyleSummaryView' in src,'no-position and summary anchor handling')
ck('listView.layoutManager == null' in src and 'UiStyleManager.getCurrent() != style || styleSelection.selected(style) != style' in src,'layout/owner/style guard')
# synthetic JVM exercising actual extracted source, not merely reimplemented logic.
methods=['private boolean isOrdinaryTideAppearanceRoute()','private static int tideFirstChoiceId(','private static int tideSelectedChoiceId(','private void appendTideChoice(']
blocks='\n'.join(block(src,m) for m in methods)
idnames=['DENSITY_COMPACT','DENSITY_COMFORTABLE','DENSITY_SPACIOUS','TEXT_SCALE_COMPACT','TEXT_SCALE_DEFAULT','TEXT_SCALE_LARGE','AVATAR_DEFAULT','AVATAR_CIRCLE','AVATAR_SOFT_SQUARE']
ids='\n'.join(re.search(r'private static final int ID_'+name+r'\s*=\s*\d+;',src).group() for name in idnames)
java='''import java.util.*;
import java.util.function.IntConsumer;
class Context {}
class View {
 static final int IMPORTANT_FOR_ACCESSIBILITY_NO=2;
 boolean attached=true,clickable=false,focusable=true;int important=-1;
 boolean isAttachedToWindow(){return attached;}
 void setClickable(boolean b){clickable=b;}void setFocusable(boolean b){focusable=b;}void setImportantForAccessibility(int n){important=n;}
}
class UserConfig {
 static int selectedAccount=0; static long owner=7;
 static UserConfig getInstance(int a){return new UserConfig();}
 long getClientUserId(){return owner;}
}
enum InterfaceStyle { STANDARD_TELEGRAM,YUMI,MD3_PIXEL }
class UiStyleManager {
 static InterfaceStyle current=InterfaceStyle.YUMI;
 static UiVariantProfile currentProfile=new UiVariantProfile();
 static InterfaceStyle getCurrent(){return current;}
 static UiVariantProfile profile(){return currentProfile;}
}
class InterfaceStyleSelection { InterfaceStyle draft; InterfaceStyle selected(InterfaceStyle active){return draft==null?active:draft;} }
class UiVariantProfile {
 enum Density { COMPACT,COMFORTABLE,SPACIOUS }
 enum TextScale { COMPACT,DEFAULT,LARGE }
 enum AvatarShape { STYLE_DEFAULT,CIRCLE,SOFT_SQUARE }
 Density density=Density.COMFORTABLE;
 TextScale textScale=TextScale.DEFAULT;
 AvatarShape avatarShape=AvatarShape.STYLE_DEFAULT;
}
class UItem {
 int id; boolean checked,enabled=true; CharSequence text; View view;
 UItem(int i,boolean ch){id=i;checked=ch;text="full-"+i;}
 static UItem asCustom(View v,int h){UItem u=new UItem(0,false);u.view=v;return u;}
 UItem setEnabled(boolean b){enabled=b;return this;}
}
class LayoutHelper { static int WRAP_CONTENT=-2; }
class YumiorChoiceGroup extends View {
 enum MarkerMode {RADIO,DENSITY,TEXT_SIZE,AVATAR}
 static MarkerMode actualMode;
 static boolean allowed=true,createNull=false;
 static IntConsumer cb;
 static View v;
 static int[] actualIds;
 static CharSequence[] actualVisible,actualFull;
 static int actualSelected;
 static boolean fits(Context c,int w,CharSequence[] labels){return allowed&&c!=null&&w>=330;}
 static View create(Context c,Object p,CharSequence[] vLabels,CharSequence[] fLabels,int[] ids,int selected,MarkerMode mode,IntConsumer callback){
   actualIds=ids;actualVisible=vLabels;actualFull=fLabels;actualSelected=selected;actualMode=mode;cb=callback;
   v=createNull?null:new YumiorChoiceGroup();return v;
 }
}
class Test {
 __IDS__
 Context context=new Context();
 Object listView=new Object();
 int currentAccount=0,searchTitle=0,searchItemId=0,tideChoiceWidthPx=390;
 long tideChoiceGeneration=1,spaceOwner=7;
 boolean tideExplicitStylePreview=false;
 String searchQuery="";
 InterfaceStyleSelection styleSelection=new InterfaceStyleSelection();
 UItem clicked; int calls,updates; boolean rebindOnDispatch=false;
 Context getParentActivity(){return context;}
 Object getResourceProvider(){return null;}
 void onClick(UItem item,View v,int pos,float x,float y){__GUARD__ clicked=item;calls++;if(rebindOnDispatch)tideChoiceGeneration++;}
 void updateList(){updates++;}
 __METHODS__
 static int n;
 static void require(boolean b,String msg){n++;if(!b)throw new AssertionError(msg);}
 static Test fresh(){UserConfig.owner=7;UserConfig.selectedAccount=0;UiStyleManager.current=InterfaceStyle.YUMI;UiStyleManager.currentProfile=new UiVariantProfile();YumiorChoiceGroup.allowed=true;YumiorChoiceGroup.createNull=false;return new Test();}
 static UItem[] choices(int first,int second,int third,int selected){
  return new UItem[]{new UItem(first,first==selected),new UItem(second,second==selected),new UItem(third,third==selected)};
 }
 void verifyGroup(UItem[] c,int selected,YumiorChoiceGroup.MarkerMode mode) {
  ArrayList<UItem> out=new ArrayList<>();
  CharSequence[] labels={"one","two","three"};
  appendTideChoice(out,true,labels,c[0],c[1],c[2]);
  require(out.size()==1&&out.get(0).id==c[0].id,"group wrapper uses actual first id, no row click");
  require(YumiorChoiceGroup.actualSelected==selected,"checked state preserved");
  require(Arrays.equals(YumiorChoiceGroup.actualIds,new int[]{c[0].id,c[1].id,c[2].id}),"exact ids");
  require(YumiorChoiceGroup.actualFull[0].equals(c[0].text)&&YumiorChoiceGroup.actualVisible==labels,"full labels retained");
  for(UItem u:c){YumiorChoiceGroup.cb.accept(u.id);require(clicked==u,"dispatch original UItem identity");}
  require(calls==3,"all choices dispatch exact original path");
  require(YumiorChoiceGroup.actualMode==mode,"matching native option glyph mode");
  require(YumiorChoiceGroup.v.clickable&&!YumiorChoiceGroup.v.focusable&&YumiorChoiceGroup.v.important==View.IMPORTANT_FOR_ACCESSIBILITY_NO,"direct clickable group excludes parent gesture; children visible to a11y");
  onClick(out.get(0),out.get(0).view,0,0,0);out.get(0).enabled=false;onClick(out.get(0),out.get(0).view,0,0,0);
  require(calls==3,"group/gap wrapper ignored enabled and disabled");
 }
 void fallback(UItem[] c,boolean compact) {
  ArrayList<UItem> out=new ArrayList<>(); appendTideChoice(out,compact,new CharSequence[]{"one","two","three"},c[0],c[1],c[2]);
  require(out.size()==3&&out.get(0)==c[0]&&out.get(1)==c[1]&&out.get(2)==c[2],"native fallback preserves 3 original radio IDs");
 }
 void setupStale() {
  ArrayList<UItem> out=new ArrayList<>();UItem[] c=choices(ID_DENSITY_COMPACT,ID_DENSITY_COMFORTABLE,ID_DENSITY_SPACIOUS,ID_DENSITY_COMFORTABLE);
  appendTideChoice(out,true,new CharSequence[]{"one","two","three"},c[0],c[1],c[2]);require(out.size()==1,"stale fixture group");
 }
 void reject(){YumiorChoiceGroup.cb.accept(ID_DENSITY_SPACIOUS);require(calls==0,"stale group must not dispatch");}
 public static void main(String[] args){
  Test t=fresh();
  t.verifyGroup(choices(ID_DENSITY_COMPACT,ID_DENSITY_COMFORTABLE,ID_DENSITY_SPACIOUS,ID_DENSITY_COMFORTABLE),ID_DENSITY_COMFORTABLE,YumiorChoiceGroup.MarkerMode.DENSITY);
  t=fresh();t.verifyGroup(choices(ID_TEXT_SCALE_COMPACT,ID_TEXT_SCALE_DEFAULT,ID_TEXT_SCALE_LARGE,ID_TEXT_SCALE_DEFAULT),ID_TEXT_SCALE_DEFAULT,YumiorChoiceGroup.MarkerMode.TEXT_SIZE);
  t=fresh();t.verifyGroup(choices(ID_AVATAR_DEFAULT,ID_AVATAR_CIRCLE,ID_AVATAR_SOFT_SQUARE,ID_AVATAR_DEFAULT),ID_AVATAR_DEFAULT,YumiorChoiceGroup.MarkerMode.AVATAR);
  t=fresh();UItem[] c=choices(ID_DENSITY_COMPACT,ID_DENSITY_COMFORTABLE,ID_DENSITY_SPACIOUS,ID_DENSITY_COMFORTABLE);
  t.fallback(c,false); t.tideChoiceWidthPx=0;t.fallback(c,true);t.tideChoiceWidthPx=390;YumiorChoiceGroup.allowed=false;t.fallback(c,true);YumiorChoiceGroup.allowed=true;YumiorChoiceGroup.createNull=true;t.fallback(c,true);
  t=fresh(); require(t.isOrdinaryTideAppearanceRoute(),"ordinary route");t.tideExplicitStylePreview=true;require(!t.isOrdinaryTideAppearanceRoute(),"explicit preview excluded");t.tideExplicitStylePreview=false;t.searchTitle=1;require(!t.isOrdinaryTideAppearanceRoute(),"history target excluded");t.searchTitle=0;t.searchItemId=1;require(!t.isOrdinaryTideAppearanceRoute(),"id search excluded");t.searchItemId=0;t.searchQuery="density";require(!t.isOrdinaryTideAppearanceRoute(),"query search excluded");
  t=fresh();t.setupStale();t.tideChoiceGeneration++;t.reject();
  t=fresh();t.setupStale();YumiorChoiceGroup.v.attached=false;t.reject();
  t=fresh();t.setupStale();t.context=new Context();t.reject();
  t=fresh();t.setupStale();t.currentAccount=1;t.reject();
  t=fresh();t.setupStale();UserConfig.selectedAccount=1;t.reject();
  t=fresh();t.setupStale();UserConfig.owner=8;t.reject();
  t=fresh();t.setupStale();t.spaceOwner=8;t.reject();
  t=fresh();t.setupStale();UserConfig.owner=0;t.reject();
  t=fresh();t.setupStale();t.rebindOnDispatch=true;YumiorChoiceGroup.cb.accept(ID_DENSITY_SPACIOUS);YumiorChoiceGroup.cb.accept(ID_DENSITY_COMPACT);require(t.calls==1,"repeated stale gesture after rebind never dispatches twice");
  t=fresh();t.setupStale();t.searchTitle=1;t.reject();
  t=fresh();t.setupStale();UiStyleManager.current=InterfaceStyle.STANDARD_TELEGRAM;t.reject();
  t=fresh();t.setupStale();t.styleSelection.draft=InterfaceStyle.MD3_PIXEL;t.reject();
  t=fresh();t.setupStale();t.tideChoiceWidthPx=200;t.reject();
  t=fresh();t.setupStale();UiStyleManager.currentProfile.density=UiVariantProfile.Density.COMPACT;t.reject();require(t.updates==1,"external changed selection refreshes");
  require(tideFirstChoiceId(ID_DENSITY_SPACIOUS)==ID_DENSITY_COMPACT&&tideFirstChoiceId(ID_TEXT_SCALE_LARGE)==ID_TEXT_SCALE_COMPACT&&tideFirstChoiceId(ID_AVATAR_SOFT_SQUARE)==ID_AVATAR_DEFAULT,"scroll anchor mapping");
  System.out.println("PASS "+n+" actual extracted group route synthetic JVM assertions");
 }
}
'''.replace('__METHODS__',blocks).replace('__IDS__',ids).replace('__GUARD__',guard)
with tempfile.TemporaryDirectory() as tmp:
 p=Path(tmp)/'Test.java';p.write_text(java)
 subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-source','17','-target','17','-d',tmp,str(p)],check=True)
 subprocess.run(['java','-cp',tmp,'Test'],check=True)
keys=['YumiTideAvatarMatchStyle','YumiTideAvatarCircle','YumiTideAvatarSoftSquare','YumiTideDensityCompact','YumiTideDensityComfortable','YumiTideDensitySpacious','YumiTideStyleTelegram','YumiTideStylePixel','YumiTideAccentTheme','YumiTideCheckShort']
for locale in ['values','values-uk','values-ru','values-de']:
 tree=ET.parse(root/'TMessagesProj/src/main/res'/locale/'strings.xml').getroot()
 for k in keys:
  vals=[n.text for n in tree if n.attrib.get('name')==k];ck(len(vals)==1 and bool(vals[0]),locale+' '+k)
print('PASS',checks,'source/locale and route-equivalence checks')
