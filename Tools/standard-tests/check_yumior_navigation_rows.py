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
assert 'tideGroupedRow && tideNavigation);' in cell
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
assert 'tide && yumiTideGroupedRowsEnabled && viewType == VIEW_TYPE_TEXT' in adapter
assert 'prevItem == null || prevItem.viewType != VIEW_TYPE_TEXT' in adapter
assert 'nextItem == null || nextItem.viewType != VIEW_TYPE_TEXT' in adapter
assert 'cell.setTideGroupedRow(grouped);' in adapter
assert 'final boolean rowDivider = divider && !grouped;' in adapter
bind=adapter.split('final boolean rowDivider = divider && !grouped;',1)[1].split('if (item.accent)',1)[0]
assert bind.count(', rowDivider);')==8 and ', divider);' not in bind
assert 'if (yumiTideGroupedRowsEnabled) notifyTideGroupEdgeChanges();' in adapter
assert 'int oldPosition = oldItems.indexOf(item);' in adapter
assert 'tideGroupEdges(oldItems, oldPosition) != tideGroupEdges(items, position)' in adapter
assert 'notifyItemChanged(position);' in adapter

assert 'tide && viewType == VIEW_TYPE_CHECK && item.text != null && !TextUtils.isEmpty(item.textValue)' in adapter
assert 'checkCell.setTextAndValueAndCheck(item.text.toString(), item.textValue.toString(),' in adapter
assert 'checkCell.setTextAndCheck(item.text, item.checked, divider);' in adapter

assert 'sectionCell.setTideResetAction(item.text, item.subtext, item.clickCallback);' in adapter
assert 'sectionCell.clearTideResetAction();' in adapter
assert 'tideResetAction.setOnClickListener(listener);' in gray
assert 'TextUtils.concat(action, ": ", title)' in gray
assert 'LayoutHelper.createFrame(48, LayoutHelper.MATCH_PARENT' in gray
assert 'sectionActionWidth(usable, desired, dp(48))' in gray
assert 'tideResetAction.setMinimumHeight(dp(48))' in gray
assert 'tideResetAction.setText(action)' in gray
assert 'tideResetAction.setText(null)' in gray
assert 'titleWidth = Math.max(1, usable - actionWidth)' in gray
assert 'Math.max(textView.getMeasuredHeight() + dp(12),' in gray
assert 'old instanceof YumiorGroupSurface' in surface
assert 'canvas.drawPath(path, paint)' in surface
assert 'getTokens().rowSurface' in surface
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
public class YumiorControls implements Theme.ResourcesProvider{public final Tokens tokens=new Tokens();public static class Tokens{public int rowSurface=0xff343434;} public Tokens getTokens(){return tokens;}}''',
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
  System.out.println("PASS actual section Drawable recycled edge state, themed paint, translated selector clipping: "+n);
 }
}'''
    }
    for path,source in stubs.items():
        f=d/path;f.parent.mkdir(parents=True,exist_ok=True);f.write_text(source)
    subprocess.run(['javac','-d',td, str(base/'Components/yumior/YumiorRowLayout.java'),
                    str(base/'Components/yumior/YumiorGroupSurface.java'),*(str(d/p) for p in stubs)],check=True)
    subprocess.run(['java','-cp',td,'org.telegram.ui.Components.yumior.SurfaceTest'],check=True)
