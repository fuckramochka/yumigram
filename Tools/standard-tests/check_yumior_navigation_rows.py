#!/usr/bin/env python3
"""Explicit scoped destination affordances; source contract, not Android layout test."""
from pathlib import Path
import sys, subprocess, tempfile
root=Path(sys.argv[1] if len(sys.argv)>1 else '.').resolve()
base=root/'TMessagesProj/src/main/java/org/telegram/ui'
adapter=(base/'Components/UniversalAdapter.java').read_text()
cell=(base/'Cells/TextCell.java').read_text()
assert 'private int[] yumiTideNavigationIds;' in adapter
assert 'yumiTideNavigationIds = null;' in adapter
assert 'if (yumiTideControls == null || holderCreated || (listView != null && listView.isComputingLayout())) return;' in adapter
assert 'ids == null ? null : ids.clone()' in adapter
assert 'java.util.Arrays.sort(yumiTideNavigationIds)' in adapter
assert adapter.index('cell.setTideNavigation(tide && yumiTideNavigationIds != null') < adapter.index('cell.setTextAndSticker(item.text')
assert 'item.enabled && !item.locked && !item.red' in adapter
assert 'java.util.Arrays.binarySearch(yumiTideNavigationIds, item.id) >= 0' in adapter
assert 'navigation && resourcesProvider instanceof org.telegram.ui.Components.yumior.YumiorControls' in cell
assert 'return tideGroupedRow ? Math.max(leftPadding, 28) : leftPadding + (tideNavigation ? 18 : 0);' in cell
assert 'final int end = dp(tideEndPaddingDp());' in cell
assert 'getMeasuredWidth() - (LocaleController.isRTL ? dividerLeft : dividerEnd)' in cell
assert 'isTideCompactRow() && heightDp == 50 ? 48 : Math.max(50, heightDp)' in cell
assert 'textView.setTextSizePx(tideTextSize(16))' in cell
assert 'tideGroupedRow ? Math.max(52, heightDp)' in cell
assert 'withValue && TextUtils.indexOf(valueText,' in cell and 'tideGroupedRow);' in cell
assert 'tideTextSize(isTideCompactRow() ? 13 : 14)' in cell
assert 'if (isTideCompactRow()) return colourful ? 62 : 60;' in cell
assert 'if (tideGroupedRow) return colourful ? 62 : 58;' in cell
assert '!tideNavigation || tideGroupedRow || !isEnabled()' in cell
assert 'sans-serif-medium' in cell
assert 'width - dp(tideEndPaddingDp()) - w' in cell
assert 'final float dx = rtl ? -dp(3) : dp(3);' in cell
assert 'drawLoading || drawLoadingProgress > 0f' in cell
assert 'getWidth() < dp(112)' in cell
assert 'drawTideNavigation(canvas);' in cell
# Existing full canonical accessibility value and non-interactive wrapping preserved.
assert 'this.valueText != null ? this.valueText : valueTextView.getText()' in cell
assert 'tideWrappedValueView.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO)' in cell
assert 'YumiorRowLayout.plan(content' in cell
gray=(base/'Cells/GraySectionCell.java').read_text()
surface=(base/'Components/yumior/YumiorGroupSurface.java').read_text()
assert 'setYumiTideGroupedRowsEnabled(boolean enabled)' in adapter
assert 'tide && yumiTideGroupedRowsEnabled && isTideGroupType(viewType)' in adapter
assert '(groupEdges & 1) != 0, (groupEdges & 2) != 0' in adapter
assert 'final boolean grouped = groupEdges >= 0;' in adapter
assert 'return type == VIEW_TYPE_TEXT || type == VIEW_TYPE_CHECK || type == VIEW_TYPE_RADIO;' in adapter
assert '!item.transparent && item.bind == null && !isReorderItem(position)' in adapter
assert 'YumiorGroupSurface.bindFlat(holder.itemView, yumiTideControls)' in adapter
assert 'checkCell.setTideGroupedRow(grouped)' in adapter
assert 'radioCell.setTideGroupedRow(grouped)' in adapter
assert 'final boolean divider = hasDivider(position) && !grouped;' in adapter
assert 'cell.setTideGroupedRow(grouped);' in adapter
assert 'final boolean rowDivider = divider && !grouped;' in adapter
bind=adapter.split('final boolean rowDivider = divider && !grouped;',1)[1].split('if (item.accent)',1)[0]
assert bind.count(', rowDivider);')==8 and ', divider);' not in bind
assert 'if (oldTideEdges != null) notifyTideGroupEdgeChanges(oldTideEdges);' in adapter
assert 'int oldPosition = oldItems.indexOf(item);' in adapter
assert 'oldEdges[oldPosition] != tideGroupEdges(position)' in adapter
assert adapter.index('final int[] oldTideEdges = animated') < adapter.index('oldItems.clear();')
assert 'tideGroupEdgesSnapshot(items)' in adapter
assert 'notifyItemChanged(position);' in adapter

assert 'tide && viewType == VIEW_TYPE_CHECK && item.text != null && !TextUtils.isEmpty(item.textValue)' in adapter
assert 'checkCell.setTextAndValueAndCheck(item.text.toString(), item.textValue.toString(),' in adapter
assert 'checkCell.setTextAndCheck(item.text, item.checked, divider);' in adapter

assert 'sectionCell.setTideResetAction(item.text, item.subtext, item.object, item.clickCallback);' in adapter
assert 'sectionCell.clearTideResetAction();' in adapter
assert 'tideResetAction.setOnClickListener(v -> {' in gray and 'bound == tideResetAction' in gray
assert 'TextUtils.concat(action, ": ", title)' in gray
assert 'LayoutHelper.createFrame(48, LayoutHelper.MATCH_PARENT' in gray
assert 'sectionActionWidth(usable, desired, dp(48))' in gray
assert 'tideResetAction.setMinimumHeight(dp(48))' in gray
assert 'tideResetAction.setText(action)' in gray
assert 'retired.setText(null)' in gray and 'removeView(retired)' in gray
assert 'titleWidth = Math.max(1, reset && !stacked ? usable - actionWidth : contentWidth)' in gray
assert 'titleHeight = textView.getMeasuredHeight() + dp(12)' in gray and 'height = Math.max(height, titleHeight)' in gray
assert 'old instanceof YumiorGroupSurface' in surface
assert 'canvas.drawPath(path, paint)' in surface
assert 'getTokens().rowSurface' in surface and 'getTokens().sectionSurface' in surface
assert 'radii[i] = (i < 4 ? first : last) ? radius : 0f;' in surface

assert 'path.addRoundRect(shape, radii, Path.Direction.CW)' in surface
assert 'rebuildPath(getBounds())' in surface and 'onBoundsChange(Rect bounds)' in surface
assert 'hairline' not in surface
recycler=(base/'Components/RecyclerListView.java').read_text()
draw_selector=recycler.split('private void drawSelector(Canvas canvas) {',1)[1].split('private boolean ignoreClipChild;',1)[0]
assert 'selectorView.getBackground()' in draw_selector and 'instanceof org.telegram.ui.Components.yumior.YumiorGroupSurface yumiorSurface' in draw_selector
assert 'yumiorSurface.clipSelector(canvas, selectorDrawable.getBounds());' in draw_selector
assert draw_selector.count('selectorDrawable.draw(canvas);')==3
assert 'canvas.clipPath(path);' in surface and 'selectorBounds.left - local.left' in surface
# Selection and tap bounds remain native; clip is inside the draw-only branch.
assert 'selectorRect.set(sel.getLeft(), sel.getTop(), sel.getRight(), sel.getBottom() - bottomPadding);' in recycler

assert 'new Path()' in surface and 'new Path()' not in surface.split('public void draw(Canvas canvas)',1)[1]
controls=(base/'Components/yumior/YumiorControls.java').read_text()
assert 'ThemeBind.backgroundColor(view, Theme.key_windowBackgroundGray, this);' in controls
print('PASS native destination, connected sheet and section boundaries, recycle reset, accessible 48dp section action, RTL/full value scope')

# Execute actual pure geometry/stable value planner at many widths, densities and font-width proxies.
with tempfile.TemporaryDirectory(prefix="yumior-section-") as td:
    d=Path(td)
    test=d/'RowTest.java'
    test.write_text("""package org.telegram.ui.Components.yumior;
class RowTest {
  static int n;
  static void check(boolean b) {n++; if(!b) throw new AssertionError(n);}
  public static void main(String[] args) {
    for(int w=0;w<=1080;w+=3) for(int density=1;density<=4;density++) {
      float inset=YumiorRowLayout.groupInset(w,12*density);
      check(inset>=0&&inset<=w/4f&&inset<=12*density);
      float rad=YumiorRowLayout.groupRadius(w-2*inset,52*density,16*density);
      check(rad>=0&&rad<=16*density&&rad<=(w-2*inset)/2f);
      for(int value:new int[]{0,10,80,160,360,720}) {
        YumiorRowLayout p=YumiorRowLayout.plan(w,120*density,value,12*density,true,false,true);
        check(p.stackedValue&&p.titleWidth==Math.max(1,w));
        check(p.valueWidth<=Math.max(1,w));
        check(!YumiorRowLayout.plan(w,120*density,value,12*density,false,false,true).stackedValue);
        int action=YumiorRowLayout.sectionActionWidth(w,value,48*density);
        check(action>=0&&action<=w/2);
        if(w>=96*density) check(action>=48*density);
      }
    }
    System.out.println("PASS hub stacked-status, rounded section and named reset geometry: "+n);
  }
}
""")
    subprocess.run(['javac','-d',td,str(base/'Components/yumior/YumiorRowLayout.java'),str(test)],check=True)
    subprocess.run(['java','-cp',td,'org.telegram.ui.Components.yumior.RowTest'],check=True)

# Compile the actual section Drawable against a small host graphics contract and
# query its path and selector clip. This tests coordinates, not Android rendering.
with tempfile.TemporaryDirectory(prefix="yumior-section-draw-") as td:
    d=Path(td)
    stubs={
        'android/graphics/Rect.java':'''package android.graphics;
public class Rect { public int left,top,right,bottom; public Rect(int l,int t,int r,int b){left=l;top=t;right=r;bottom=b;}
public int width(){return right-left;} public int height(){return bottom-top;} }''',
        'android/graphics/RectF.java':'''package android.graphics;
public class RectF { public float left,top,right,bottom; public void set(float l,float t,float r,float b){left=l;top=t;right=r;bottom=b;}
public float width(){return right-left;} public float height(){return bottom-top;} public boolean isEmpty(){return width()<=0||height()<=0;} }''',
        'android/graphics/Path.java':'''package android.graphics; public class Path {
public enum Direction{CW} public RectF rect;public float[] radii;
public void reset(){rect=null;radii=null;} public void addRoundRect(RectF r,float[] a,Direction dir){
rect=new RectF();rect.set(r.left,r.top,r.right,r.bottom);radii=a.clone();}
}''',
        'android/graphics/Paint.java':'''package android.graphics;public class Paint {
public static final int ANTI_ALIAS_FLAG=1; public int color,alpha;public Paint(int flags){} public void setColor(int c){color=c;}
public void setAlpha(int a){alpha=a;}public void setColorFilter(ColorFilter f){} }''',
        'android/graphics/ColorFilter.java':'''package android.graphics; public class ColorFilter {}''',
        'android/graphics/PixelFormat.java':'''package android.graphics; public class PixelFormat {public static final int TRANSLUCENT=-3;}''',
        'android/graphics/Canvas.java':'''package android.graphics; public class Canvas {
public float x,y;public RectF clipped,drawn;public float[] radii;public int color;
public void translate(float dx,float dy){x+=dx;y+=dy;}
private RectF shifted(Path p){if(p.rect==null)return null;RectF r=new RectF();r.set(p.rect.left+x,p.rect.top+y,p.rect.right+x,p.rect.bottom+y);return r;}
public boolean clipPath(Path p){clipped=shifted(p);radii=p.radii==null?null:p.radii.clone();return clipped!=null;}
public void drawPath(Path p,Paint ink){drawn=shifted(p);color=ink.color;}
}''',
        'android/graphics/drawable/Drawable.java':'''package android.graphics.drawable;import android.graphics.*;
public abstract class Drawable {private Rect bounds=new Rect(0,0,0,0); public Rect getBounds(){return bounds;}
public void setBounds(int l,int t,int r,int b){bounds=new Rect(l,t,r,b);onBoundsChange(bounds);}
protected void onBoundsChange(Rect r){} public void invalidateSelf(){}
public abstract void draw(Canvas c);public abstract void setAlpha(int a);public abstract void setColorFilter(ColorFilter f);public abstract int getOpacity(); }''',
        'android/view/View.java':'''package android.view;import android.graphics.drawable.Drawable;
public class View {Drawable bg;public Drawable getBackground(){return bg;}public void setBackground(Drawable d){bg=d;} }''',
        'org/telegram/messenger/AndroidUtilities.java':'''package org.telegram.messenger;
public class AndroidUtilities {public static int density=1;public static int dp(int i){return i*density;} }''',
        'org/telegram/ui/ActionBar/Theme.java':'''package org.telegram.ui.ActionBar;
public class Theme {public interface ResourcesProvider{} public interface Colorable{void updateColors();}
public static int key_windowBackgroundGray=1; public static int getColor(int k,ResourcesProvider p){return 0xff222222;} }''',
        'org/telegram/ui/Components/yumior/YumiorControls.java':'''package org.telegram.ui.Components.yumior;import org.telegram.ui.ActionBar.Theme;
public class YumiorControls implements Theme.ResourcesProvider{public final Tokens tokens=new Tokens();public static class Tokens{public int rowSurface=0xff343434,sectionSurface=0xff222222;} public Tokens getTokens(){return tokens;}}''',
        'org/telegram/ui/Components/yumior/SurfaceTest.java':'''package org.telegram.ui.Components.yumior;
import android.graphics.*;import android.view.View;import org.telegram.messenger.AndroidUtilities;
class SurfaceTest {
 static int n;static void check(boolean b){n++;if(!b)throw new AssertionError(n);}
 static void eq(float a,float b){check(Math.abs(a-b)<.001f);}
 public static void main(String[] args){
  View row=new View();YumiorControls provider=new YumiorControls();
  for(int density=1;density<=4;density++) for(int w:new int[]{24,56,180,320,1080}) for(int h:new int[]{24,52,88}) {
   AndroidUtilities.density=density;
   for(int mask=0;mask<4;mask++){
    var old=row.getBackground();boolean first=(mask&1)!=0,last=(mask&2)!=0;
    YumiorGroupSurface.bind(row,provider,first,last);
    var surface=(YumiorGroupSurface)row.getBackground();
    if(old!=null)check(old==surface);
    int l=3,t=7;surface.setBounds(l,t,l+w,t+h);
    float inset=Math.min(12*density,w/4f),rn=Math.min(16*density, Math.min(w-2*inset,h)/2f);
    for(int left:new int[]{-29,0,43})for(int top:new int[]{-81,0,250}) {
      Canvas c=new Canvas();c.translate(4.5f,-7.5f);
      surface.clipSelector(c,new Rect(left,top,left+w,top+h));
      eq(c.x,4.5f);eq(c.y,-7.5f);eq(c.clipped.left,left+inset+4.5f);
      eq(c.clipped.right,left+w-inset+4.5f);eq(c.clipped.top,top-7.5f);eq(c.clipped.bottom,top+h-7.5f);
      for(int i=0;i<8;i++)eq(c.radii[i],(i<4?first:last)?rn:0f);
      Canvas draw=new Canvas();surface.draw(draw);eq(draw.drawn.left,l+inset);eq(draw.drawn.bottom,t+h);
      check(draw.color==provider.tokens.rowSurface);
    }
   }
  }
  var previous=row.getBackground();YumiorControls another=new YumiorControls();
  YumiorGroupSurface.bind(row,another,true,true);check(previous!=row.getBackground());
  var replacement=(YumiorGroupSurface)row.getBackground();replacement.setBounds(0,0,320,60);
  another.tokens.rowSurface=0xff485767;replacement.updateColors();Canvas c=new Canvas();replacement.draw(c);check(c.color==another.tokens.rowSurface);
  YumiorGroupSurface.bindFlat(row,another);check(replacement==row.getBackground());Canvas flat=new Canvas();
  replacement.draw(flat);eq(flat.drawn.left,0);eq(flat.drawn.right,320);check(flat.color==another.tokens.sectionSurface);
  replacement.clipSelector(flat,new Rect(9,12,329,72));eq(flat.clipped.left,9);eq(flat.clipped.right,329);
  for(float r:flat.radii)eq(r,0);
  YumiorGroupSurface.bind(row,another,true,true);check(replacement==row.getBackground());Canvas rebound=new Canvas();
  replacement.draw(rebound);check(rebound.color==another.tokens.rowSurface);check(rebound.drawn.left>0);
  System.out.println("PASS actual section Drawable recycled edge state, themed paint, translated selector clipping: "+n);
 }
}'''
    }
    for path,source in stubs.items():
        f=d/path;f.parent.mkdir(parents=True,exist_ok=True);f.write_text(source)
    subprocess.run(['javac','-d',td, str(base/'Components/yumior/YumiorRowLayout.java'),
                    str(base/'Components/yumior/YumiorGroupSurface.java'),*(str(d/p) for p in stubs)],check=True)
    subprocess.run(['java','-cp',td,'org.telegram.ui.Components.yumior.SurfaceTest'],check=True)

# Execute actual adapter grouping/edge rebind logic with synthetic UItems and reorder membership.
def actual_block(source,signature):
    start=source.index(signature);body=source.index('{', start);depth=1
    for i in range(body+1,len(source)):
        depth+=(source[i]=='{')-(source[i]=='}')
        if depth==0:return source[start:i+1]
    raise AssertionError(signature)

checkcell=(base/'Cells/TextCheckCell.java').read_text()
radiocell=(base/'Cells/DialogRadioCell.java').read_text()
assert 'boolean next = grouped && usesTideTextLayout()' in checkcell
assert 'next ? IMPORTANT_FOR_ACCESSIBILITY_NO : IMPORTANT_FOR_ACCESSIBILITY_AUTO' in checkcell
assert 'tideGroupedRow ? (withValue ? 64 : 52)' in checkcell
assert 'tideGroupedRow ? 74 : 70' in checkcell
assert 'if (grouped) checkCell.setEnabled(item.enabled, null);' in adapter
assert 'boolean next = grouped && tideText' in radiocell
assert 'SettingsTextLayout.fit(dp(value ? 64 : 52)' in radiocell
assert 'if (tideGroupedRow) {' in actual_block(radiocell,'public void setScalableText(')
assert 'if (!tideGroupedRow || isEnabled())' in cell
assert 'if (!staticLoading) invalidate();' in cell
assert 'tideGroupedRow && (drawLoading || drawLoadingProgress != 0)' in cell
with tempfile.TemporaryDirectory(prefix="yumior-mixed-group-") as td:
    d=Path(td)
    methods='\n'.join(actual_block(adapter,sig) for sig in (
        'private static boolean isTideGroupType(', 'private boolean isTideGroupedItem(',
        'private int tideGroupEdges(', 'private int[] tideGroupEdgesSnapshot(', 'private void notifyTideGroupEdgeChanges(',
        'public UItem getItem('))
    src='''import java.util.*;
public class Mixed {
 static final int VIEW_TYPE_TEXT=1,VIEW_TYPE_CHECK=2,VIEW_TYPE_RADIO=3,VIEW_TYPE_CUSTOM=4,VIEW_TYPE_SLIDE=5,
 VIEW_TYPE_CHECKRIPPLE=6,VIEW_TYPE_RADIO_2=7,VIEW_TYPE_HEADER=8,VIEW_TYPE_SHADOW=9;
 static class UItem{int viewType,id;boolean transparent; Object settingItem,bind; UItem(int type,int id){viewType=type;this.id=id;}
 public boolean equals(Object o){return o instanceof UItem u&&u.id==id&&u.viewType==viewType;}}
 ArrayList<UItem> items=new ArrayList<>(),oldItems=new ArrayList<>(); BitSet reorders=new BitSet();
 List<Integer> notified=new ArrayList<>();
 boolean isReorderItem(int i){return i>=0&&reorders.get(i);}
 void notifyItemChanged(int i){notified.add(i);}
 __METHODS__
 static int n;
 static void ck(boolean b){n++;if(!b)throw new AssertionError("assertion "+n);}
 void test(int[] expected){int[] actual=tideGroupEdgesSnapshot(items);ck(Arrays.equals(expected,actual));}
 public static void main(String[] args){
    Mixed m=new Mixed();
    for(int type:new int[]{VIEW_TYPE_TEXT,VIEW_TYPE_CHECK,VIEW_TYPE_RADIO})ck(isTideGroupType(type));
    for(int type:new int[]{VIEW_TYPE_CUSTOM,VIEW_TYPE_SLIDE,VIEW_TYPE_CHECKRIPPLE,VIEW_TYPE_RADIO_2,VIEW_TYPE_HEADER,VIEW_TYPE_SHADOW})ck(!isTideGroupType(type));
    m.items.addAll(List.of(new UItem(8,1),new UItem(1,2),new UItem(2,3),new UItem(3,4),new UItem(4,5),new UItem(1,6)));
    m.test(new int[]{-1,1,0,2,-1,3});
    int[] old=m.tideGroupEdgesSnapshot(m.items);m.oldItems.addAll(m.items);
    // A reorder range cuts a panel; no row being moved has rounded caps.
    m.reorders.set(2,4);m.test(new int[]{-1,3,-1,-1,-1,3});
    m.notifyTideGroupEdgeChanges(old);ck(m.notified.equals(List.of(1,2,3)));m.notified.clear();
    old=m.tideGroupEdgesSnapshot(m.items);m.reorders.clear();m.notifyTideGroupEdgeChanges(old);
    ck(m.notified.equals(List.of(1,2,3)));m.notified.clear();
    m.items.get(2).bind=new Object();m.test(new int[]{-1,3,-1,3,-1,3});
    m.items.get(2).bind=null;m.items.get(2).settingItem=new Object();m.test(new int[]{-1,3,-1,3,-1,3});
    m.items.get(2).settingItem=null;m.items.get(2).transparent=true;m.test(new int[]{-1,3,-1,3,-1,3});
    m.items.get(2).transparent=false;old=m.tideGroupEdgesSnapshot(m.items);
    m.oldItems=new ArrayList<>(m.items);m.items.remove(3);m.test(new int[]{-1,1,2,-1,3});
    m.notifyTideGroupEdgeChanges(old);ck(m.notified.equals(List.of(2)));
    System.out.println("PASS mixed native section grouping, exclusions and exact positional rebound: "+n);
 }
}
'''.replace('__METHODS__',methods)
    f=d/'Mixed.java';f.write_text(src)
    subprocess.run(['javac','-d',td,str(f)],check=True)
    subprocess.run(['java','-cp',td,'Mixed'],check=True)

# Execute exact native callback bodies and grouped eligibility guards; no Android
# touch/rendering claim here. Attached instrumentation exercises actual list taps.
universal=(base/'Components/UniversalRecyclerView.java').read_text()
route=universal[universal.index('        if (onClick != null) {'):universal.index('        DefaultItemAnimator itemAnimator')]
gate=actual_block(universal,'private boolean canDispatchYumiorRow(')
scoped='\n'.join(actual_block(adapter,sig) for sig in (
    'boolean isYumiTideGroupedRow(', 'boolean isYumiTideGroupedPosition(',
    'private static boolean isTideGroupType(', 'private boolean isYumiTideExplicitNativeAction(',
    'boolean isYumiTideNativeActionRow(', 'boolean isYumiTideNativeActionPosition(',
    'static final class NativeActionIdentity', 'private void bindYumiorAction(', 'NativeActionIdentity getYumiorBoundAction('))
capture=actual_block(universal,'protected java.util.function.BooleanSupplier captureItemActionGuard(')
is_current=actual_block(recycler,'private static boolean isItemActionCurrent(')
assert 'currentItemActionGuard = captureItemActionGuard(currentChildView, currentChildPosition);' in recycler
assert 'final java.util.function.BooleanSupplier actionGuard = currentItemActionGuard;' in recycler
assert 'if (instantClick && position != -1 && isItemActionCurrent(actionGuard))' in recycler
assert 'if (!instantClick && isItemActionCurrent(actionGuard))' in recycler
assert '!isItemActionCurrent(currentItemActionGuard)' in recycler
assert 'if (guard != null && !isItemActionCurrent(guard))' in recycler
assert 'info.removeAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK);' in recycler
assert 'if (!isItemActionCurrent(guard)) return false;' in recycler
assert 'bindYumiorAction(holder.itemView, item, grouped);' in adapter
assert 'bindYumiorKeyboardFocus(holder.itemView, item.enabled);' in adapter
actual_surface_grouped=actual_block(surface,'public boolean isGrouped(')
with tempfile.TemporaryDirectory(prefix="yumior-group-action-") as td:
    d=Path(td)
    sf=d/'org/telegram/ui/Components/yumior/YumiorGroupSurface.java'
    sf.parent.mkdir(parents=True)
    sf.write_text('package org.telegram.ui.Components.yumior; public class YumiorGroupSurface { public boolean flat; '+actual_surface_grouped+' }')
    code='''import java.util.*;
import org.telegram.ui.Components.yumior.YumiorGroupSurface;
public class ActionRoute {
 static final int NO_POSITION=-1;
 static class View {
  Object background; boolean enabled=true,attached=true; int position=0;
  Object getBackground(){return background;} boolean isEnabled(){return enabled;} boolean isAttachedToWindow(){return attached;} int getWidth(){return 320;} int getHeight(){return 52;}
 }
 static final int VIEW_TYPE_TEXT=1,VIEW_TYPE_CHECK=2,VIEW_TYPE_RADIO=3;
 static class TextUtils {static boolean equals(CharSequence a,CharSequence b){return Objects.equals(a,b);}}
 static class UItem {boolean enabled=true,grouped=true,transparent,checked,locked,accent,red; int id=5,viewType=1,iconResId; Object settingItem,object,object2; String text="Action A",textValue="Value";}
 static class UniversalAdapter {
  boolean yumiTideGroupedRowsEnabled=true; Object yumiTideControls=new Object(); UItem item=new UItem();
  int[] yumiTideNativeActionIds;
  WeakHashMap<View,NativeActionIdentity> yumiTideBoundActions;
  UItem getItem(int i){return i==0?item:null;}
  boolean isTideGroupedItem(UItem item,int position){return item!=null&&item.grouped;}
  __ADAPTER__
 }
 interface Click {void run(UItem u,View v,int pos,float x,float y);}
 interface Long {boolean run(UItem u,View v,int pos,float x,float y);}
 interface Physical {void hit(View v,int pos,float x,float y);}
 interface LongPhysical {boolean hit(View v,int pos,float x,float y);}
 interface Access {boolean hit(View v);}
 static final BaseList base=new BaseList();
 static class BaseList {protected java.util.function.BooleanSupplier captureItemActionGuard(View view,int position){return null;}}
 UniversalAdapter adapter=new UniversalAdapter(); boolean yumiorKeyboardActions; Physical physical; LongPhysical longPhysical; Access access;
 void setOnItemClickListener(Physical p){physical=p;}
 void setOnItemLongClickListener(LongPhysical p){longPhysical=p;}
 void setOnItemAccessibilityClickListener(Access a){access=a;}
 int getChildAdapterPosition(View v){return v.position;}
 __GATE__
 __CAPTURE__
 __CURRENT__
 int taps,longs;
 void setup(Click onClick,Long onLongClick){
 __ROUTE__
 }
 static int n; static void ck(boolean b){n++;if(!b)throw new AssertionError(n);}
 void physical(View v,int pos,boolean accepted){int old=taps;physical.hit(v,pos,4,17);ck(taps==old+(accepted?1:0));}
 void access(View v,boolean accepted){int old=taps;ck(access.hit(v)==accepted);ck(taps==old+(accepted?1:0));}
 void longTap(View v,int pos,boolean accepted){int old=longs;ck(longPhysical.hit(v,pos,4,17)==accepted);ck(longs==old+(accepted?1:0));}
 public static void main(String[] args){
  ActionRoute r=new ActionRoute();r.setup((u,v,p,x,y)->r.taps++,(u,v,p,x,y)->{r.longs++;return true;});
  View v=new View();YumiorGroupSurface s=new YumiorGroupSurface();v.background=s;
  r.adapter.bindYumiorAction(v,r.adapter.item,true);
  r.physical(v,0,true);r.access(v,true);r.longTap(v,0,true);
  r.adapter.item.enabled=false;r.physical(v,0,false);r.access(v,false);r.longTap(v,0,false);
  var initiallyDisabled=r.captureItemActionGuard(v,0);
  r.adapter.item.enabled=true;ck(!isItemActionCurrent(initiallyDisabled));v.enabled=false;r.physical(v,0,false);r.access(v,false);r.longTap(v,0,false);
  v.enabled=true;v.position=-1;r.physical(v,0,false);r.access(v,false);r.longTap(v,0,false);
  v.position=1;r.physical(v,0,false);r.access(v,false);r.longTap(v,0,false);
  v.position=0;r.adapter.item.grouped=false;r.physical(v,0,false);r.access(v,false);r.longTap(v,0,false);
  r.adapter.item.grouped=true;
  // Unscoped existing behavior remains exactly the old route, including a
  // flat presentation and legacy disabled callbacks owned by their screen.
  r.adapter.item.enabled=false;s.flat=true;
  r.adapter.bindYumiorAction(v,r.adapter.item,false);
  r.physical(v,0,true);r.access(v,false);r.longTap(v,0,true);
  s.flat=false;r.adapter.yumiTideGroupedRowsEnabled=false;
  r.physical(v,0,true);r.access(v,false);r.longTap(v,0,true);
  r.adapter.yumiTideGroupedRowsEnabled=true;r.adapter.yumiTideControls=null;
  r.physical(v,0,true);r.access(v,false);r.longTap(v,0,true);
  r.adapter.yumiTideControls=new Object();v.background=new Object();
  r.physical(v,0,true);r.access(v,false);r.longTap(v,0,true);
  v.background=s;r.adapter.item=null;r.physical(v,0,false);r.access(v,false);r.longTap(v,0,false);

  // Actual guarded action closure captured before the delayed dispatch.
  r.adapter.item=new UItem();s.flat=false;r.adapter.bindYumiorAction(v,r.adapter.item,true);
  var press=r.captureItemActionGuard(v,0);ck(isItemActionCurrent(press));
  r.adapter.item=new UItem();r.adapter.bindYumiorAction(v,r.adapter.item,true);
  ck(isItemActionCurrent(press)); // equivalent rebind remains usable
  r.adapter.item.text="Action B";r.adapter.bindYumiorAction(v,r.adapter.item,true);
  ck(!isItemActionCurrent(press)); // same holder/position, different action
  var next=r.captureItemActionGuard(v,0);
  r.adapter.item.id=6;r.adapter.bindYumiorAction(v,r.adapter.item,true);
  ck(!isItemActionCurrent(next));
  r.adapter.item.id=5;r.adapter.item.text="Action A";r.adapter.bindYumiorAction(v,r.adapter.item,true);
  r.adapter.item.textValue="Another version";ck(!isItemActionCurrent(press)); // updated logical target before bind
  r.adapter.item.textValue="Value";r.adapter.bindYumiorAction(v,r.adapter.item,true);
  r.adapter.item.checked=true;r.adapter.bindYumiorAction(v,r.adapter.item,true);ck(!isItemActionCurrent(press));
  r.adapter.item.checked=false;r.adapter.bindYumiorAction(v,r.adapter.item,true);ck(!isItemActionCurrent(press)); // A->B->A is a different interaction
  press=r.captureItemActionGuard(v,0);ck(isItemActionCurrent(press));
  v.attached=false;ck(!isItemActionCurrent(press));v.attached=true;
  s.flat=true;r.adapter.bindYumiorAction(v,r.adapter.item,false);ck(!isItemActionCurrent(press));ck(r.captureItemActionGuard(v,0)==null);
  // Favorites-like benign bind/reorder presentation: only explicit ID routes.
  r.adapter.yumiTideNativeActionIds=new int[]{5};r.adapter.item.grouped=false;
  r.adapter.bindYumiorAction(v,r.adapter.item,false);
  r.physical(v,0,true);r.access(v,true);r.longTap(v,0,true);
  var flatPress=r.captureItemActionGuard(v,0);ck(isItemActionCurrent(flatPress));
  r.adapter.item.object=new Object();r.adapter.bindYumiorAction(v,r.adapter.item,false);ck(!isItemActionCurrent(flatPress));
  r.adapter.item.enabled=false;r.physical(v,0,false);r.access(v,false);r.longTap(v,0,false);
  r.adapter.item.enabled=true;r.adapter.item.settingItem=new Object();r.adapter.bindYumiorAction(v,r.adapter.item,false);
  ck(r.captureItemActionGuard(v,0)==null);r.access(v,false);r.physical(v,0,true);
  System.out.println("PASS actual grouped native touch, accessibility and long-click routing: "+n);
 }
}
'''.replace('__ADAPTER__',scoped).replace('__GATE__',gate).replace('__CAPTURE__',capture.replace('super.captureItemActionGuard(view, position)', 'base.captureItemActionGuard(view, position)')).replace('__CURRENT__',is_current).replace('__ROUTE__',route)
    test=d/'ActionRoute.java';test.write_text(code)
    subprocess.run(['javac','-d',td,str(sf),str(test)],check=True)
    subprocess.run(['java','-cp',td,'ActionRoute'],check=True)

# Separate native keyboard regression harness: use the exact key state
# machine + focus binding/restoration, with synthetic Android primitives.
# The Android suite also dispatches real attached KeyEvents.
keyboard='\n'.join(actual_block(universal,sig) for sig in (
    'private static final class YumiorKeyPress', 'private static boolean isYumiorActivationKey(',
    'private void clearYumiorKeyPress(', 'public boolean dispatchKeyEvent(',
    'public void requestChildFocus(', 'public void clearChildFocus(',
    'public void onWindowFocusChanged(', 'protected void onDetachedFromWindow('))
keyboard_focus='\n'.join(actual_block(adapter,sig) for sig in (
    'static final class NativeFocusState', 'private void bindYumiorKeyboardFocus('))
with tempfile.TemporaryDirectory(prefix="yumior-native-key-") as td:
    d=Path(td)
    code='''import java.util.*;
import java.util.function.BooleanSupplier;
class KeyEvent{
 static final int KEYCODE_DPAD_CENTER=23,KEYCODE_ENTER=66,KEYCODE_NUMPAD_ENTER=160,KEYCODE_SPACE=62,KEYCODE_DPAD_DOWN=20;
 static final int ACTION_DOWN=0,ACTION_UP=1;
 int code,action,device,repeat;long time;boolean canceled,modified;
 KeyEvent(int a,int c,long t){action=a;code=c;time=t;}
 int getKeyCode(){return code;}int getAction(){return action;}int getDeviceId(){return device;}
 long getDownTime(){return time;}boolean hasNoModifiers(){return !modified;}
 int getRepeatCount(){return repeat;}boolean isCanceled(){return canceled;}
}
class SoundEffectConstants{static final int CLICK=0;}
class AccessibilityEvent{static final int TYPE_VIEW_CLICKED=1;}
class View{
 static final int FOCUSABLE=1,NOT_FOCUSABLE=0,FOCUSABLE_AUTO=16;
 int focusMode=FOCUSABLE_AUTO,sounds,events; boolean inTouchMode,pressed,scoped,enabled=true,attached=true;
 int position=0,identity=1;
 void setFocusable(int mode){focusMode=mode;}int getFocusable(){return focusMode;}
 boolean isFocusableInTouchMode(){return inTouchMode;}void setFocusableInTouchMode(boolean value){inTouchMode=value;}
 void setPressed(boolean value){pressed=value;}void playSoundEffect(int v){sounds++;}
 void sendAccessibilityEvent(int v){events++;}
}
class Adapter{
 boolean isYumiTideNativeActionRow(View v){return v!=null&&v.scoped;}
 Object listView;WeakHashMap<View,NativeFocusState> yumiTideFocusStates;
 __FOCUS__
}
class Base{
 int fallback,focusRequests,focusClears,windowCalls,detaches;
 public boolean dispatchKeyEvent(KeyEvent e){fallback++;return false;}
 public void requestChildFocus(View child,View focused){focusRequests++;}
 public void clearChildFocus(View child){focusClears++;}
 public void onWindowFocusChanged(boolean has){windowCalls++;}
 protected void onDetachedFromWindow(){detaches++;}
}
class UniversalRecyclerView extends Base{
 final Adapter adapter=new Adapter();boolean yumiorKeyboardActions=true;YumiorKeyPress yumiorKeyPress;
 View focus;int clicks;boolean supportsYumiorKeyboardActions(){return yumiorKeyboardActions;}
 View findFocus(){return focus;}View findContainingItemView(View v){return v.scoped?v:null;}
 int getChildAdapterPosition(View view){return view.position;}
 BooleanSupplier captureItemActionGuard(View v,int position){
  int pressed=v.identity; boolean accepted=v.enabled&&v.attached&&v.scoped;
  return ()->accepted&&v.enabled&&v.attached&&v.scoped&&v.position==position&&v.identity==pressed;
 }
 void clickItem(View v,int position){clicks++;}
 __KEYBOARD__
}
public class KeyboardCheck{
 static int n;
 static void ck(boolean value){n++;if(!value)throw new AssertionError(n);}
 static KeyEvent down(int key,long t){return new KeyEvent(0,key,t);}
 static KeyEvent up(int key,long t){return new KeyEvent(1,key,t);}
 static void send(UniversalRecyclerView r,KeyEvent event,boolean expected){ck(r.dispatchKeyEvent(event)==expected);}
 public static void main(String[] args){
  UniversalRecyclerView r=new UniversalRecyclerView();r.adapter.listView=r;
  View v=new View();v.scoped=true;r.focus=v;
  for(int key:new int[]{23,66,160,62}){
   int old=r.clicks;
   send(r,down(key,10),true);ck(v.pressed);
   KeyEvent repeat=down(key,10);repeat.repeat=2;send(r,repeat,true);
   ck(r.clicks==old);send(r,up(key,10),true);
   ck(r.clicks==old+1&&!v.pressed);ck(v.sounds==r.clicks&&v.events==r.clicks);
   send(r,up(key,10),false);ck(r.clicks==old+1);
  }
  int old=r.clicks;
  send(r,down(23,11),true);v.identity=2;send(r,up(23,11),true);ck(r.clicks==old&&!v.pressed);
  send(r,down(66,12),true);v.position=1;send(r,up(66,12),true);ck(r.clicks==old);v.position=0;
  send(r,down(66,13),true);v.enabled=false;send(r,up(66,13),true);ck(r.clicks==old);v.enabled=true;
  send(r,down(66,14),true);v.attached=false;send(r,up(66,14),true);ck(r.clicks==old);v.attached=true;
  send(r,down(66,15),true);v.scoped=false;send(r,up(66,15),true);ck(r.clicks==old);v.scoped=true;
  send(r,down(66,16),true);KeyEvent canceled=up(66,16);canceled.canceled=true;send(r,canceled,true);ck(r.clicks==old);
  send(r,down(66,17),true);r.onWindowFocusChanged(false);ck(!v.pressed);send(r,up(66,17),false);ck(r.clicks==old);
  send(r,down(66,18),true);r.onDetachedFromWindow();ck(!v.pressed);send(r,up(66,18),false);ck(r.clicks==old);
  send(r,down(66,19),true);View another=new View();r.focus=another;r.requestChildFocus(another,another);
  ck(!v.pressed);send(r,up(66,19),false);ck(r.clicks==old);
  r.focus=v;send(r,down(66,20),true);r.clearChildFocus(v);ck(!v.pressed);send(r,up(66,20),false);ck(r.clicks==old);
  // Preserve ordinary modifiers, directional navigation, unscoped and non-action lists.
  KeyEvent modified=down(66,21);modified.modified=true;send(r,modified,false);
  send(r,down(20,21),false);
  v.scoped=false;send(r,down(23,22),false);send(r,up(23,22),false);
  v.scoped=true;r.yumiorKeyboardActions=false;send(r,down(23,23),false);r.yumiorKeyboardActions=true;
  // Actual focus state save/restore: AUTO and touch-focus flags must survive
  // disabled refresh and transition from an opted-in holder to a plain one.
  for(int mode:new int[]{View.FOCUSABLE_AUTO,View.FOCUSABLE,View.NOT_FOCUSABLE}){
   for(boolean touch:new boolean[]{false,true}){
    View row=new View();row.focusMode=mode;row.inTouchMode=touch;row.scoped=true;
    r.adapter.bindYumiorKeyboardFocus(row,true);ck(row.focusMode==View.FOCUSABLE&&!row.inTouchMode);
    r.adapter.bindYumiorKeyboardFocus(row,false);ck(row.focusMode==View.NOT_FOCUSABLE&&!row.inTouchMode);
    r.adapter.bindYumiorKeyboardFocus(row,true);ck(row.focusMode==View.FOCUSABLE);
    row.scoped=false;r.adapter.bindYumiorKeyboardFocus(row,true);ck(row.focusMode==mode&&row.inTouchMode==touch);
   }
  }
  System.out.println("PASS exact native scoped keyboard route and focus restoration: "+n);
 }
}
'''.replace('__FOCUS__',keyboard_focus.replace('private void bindYumiorKeyboardFocus(', 'void bindYumiorKeyboardFocus(')).replace('__KEYBOARD__',keyboard)
    f=d/'KeyboardCheck.java';f.write_text(code)
    subprocess.run(['javac','-d',td,str(f)],check=True)
    subprocess.run(['java','-cp',td,'KeyboardCheck'],check=True)
