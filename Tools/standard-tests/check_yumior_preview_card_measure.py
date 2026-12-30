#!/usr/bin/env python3
"""Extract actual native carousel measure method; synthetic View contract, not Android rendering."""
from pathlib import Path
import subprocess
import sys
import tempfile

root = Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[2]
src = root / 'TMessagesProj/src/main/java/org/telegram/ui'
activity = (src/'YumiInterfaceSettingsActivity.java').read_text()
strip = (src/'YumiorPreviewStrip.java').read_text()
# Native fading overlay is visible for overflowing strips without consuming card height.
assert 'setHorizontalScrollBarEnabled(true);' in strip
assert 'setScrollbarFadingEnabled(true);' in strip
assert 'setScrollBarStyle(View.SCROLLBARS_INSIDE_OVERLAY);' in strip
assert 'setHorizontalScrollBarEnabled(false);' not in strip
assert 'createVariantPreview(previewContext, currentStyle, selectedStyle, previewHeight), LayoutHelper.WRAP_CONTENT)' in activity
assert 'card.addView(sample, LayoutHelper.createLinear(-1, LayoutHelper.WRAP_CONTENT, 1f));' in activity
assert 'LayoutHelper.createLinear(PREVIEW_CARD_WIDTH, LayoutHelper.WRAP_CONTENT)' in activity
assert 'scroll.fitCardHeights(AndroidUtilities.dp(height), AndroidUtilities.dp(14));' in activity
assert activity.count('scroll.fitCardHeights(')==1
start=strip.index('    int fitCardHeights(')
brace=strip.index('{',start)
depth=1; end=brace+1
while depth:
    if strip[end]=='{': depth+=1
    if strip[end]=='}': depth-=1
    end+=1
method=strip[start:end]
# The sizing pass belongs to immutable card construction, not onMeasure or
# onLayout. System text-size/locale rebuild creates a fresh measured strip.
assert 'onMeasure(' not in method and 'onLayout(' not in method
with tempfile.TemporaryDirectory() as path:
    tmp=Path(path)
    def put(name,text):
        p=tmp/name; p.parent.mkdir(parents=True,exist_ok=True);p.write_text(text);return str(p)
    view=put('android/view/View.java','''package android.view;
public class View {
 public static final int GONE=8;
 public static class MeasureSpec {
  public static final int UNSPECIFIED=0,EXACTLY=0x40000000;
  public static int makeMeasureSpec(int n,int mode){return n|mode;}
  public static int getSize(int spec){return spec&0x3fffffff;}
  public static int getMode(int spec){return spec&0xc0000000;}
 }
 public int visibility, natural, measured, calls, changes, minimum;
 public ViewGroup.LayoutParams params;
 public View() { this(214,0); }
 public View(int width,int desired){ params=new ViewGroup.LayoutParams(width,-2);natural=desired; }
 public ViewGroup.LayoutParams getLayoutParams(){return params;}
 public void setLayoutParams(ViewGroup.LayoutParams p){params=p;changes++;}
 public void setMinimumHeight(int h){minimum=h;}
 public int getVisibility(){return visibility;}
 public int getMeasuredHeight(){return measured;}
 public void measure(int ws,int hs){calls++;if(MeasureSpec.getMode(ws)!=MeasureSpec.EXACTLY||MeasureSpec.getSize(ws)!=params.width||hs!=0)throw new AssertionError("Not natural height at actual card width");measured=natural;}
}''')
    group=put('android/view/ViewGroup.java','''package android.view;
public class ViewGroup extends View {
 public static class LayoutParams {public static final int WRAP_CONTENT=-2;public int width,height;public LayoutParams(int w,int h){width=w;height=h;}}
 public java.util.ArrayList<View> children=new java.util.ArrayList<>();
 public int getChildCount(){return children.size();}
 public View getChildAt(int i){return children.get(i);}
}''')
    test=put('Test.java','''import android.view.*;
public class Test extends ViewGroup {
 final ViewGroup row=new ViewGroup();
'''+method+'''
 static int checks;
 static void check(boolean b){checks++;if(!b)throw new AssertionError("measure case "+checks);}
 static void verify(int floor,int reserve,int[] widths,int[] desired,int hidden,int expected){
  Test t=new Test();t.row.params.height=-1;
  for(int n=0;n<desired.length;n++){View v=new View(widths[n],desired[n]);if(n==hidden)v.visibility=View.GONE;t.row.children.add(v);}
  int actual=t.fitCardHeights(floor,reserve);
  check(actual==expected);
  check(t.minimum==(int)Math.min(Integer.MAX_VALUE,(long)expected+Math.max(0,reserve)));
  check(t.row.params.height==LayoutParams.WRAP_CONTENT);
  check(t.row.changes==1);
  for(int n=0;n<desired.length;n++){View v=t.row.getChildAt(n);check(v.params.height==expected);check(v.params.width==widths[n]);check(v.calls==(n!=hidden&&widths[n]>0?1:0));check(v.changes==1);}
 }
 public static void main(String[] args){
  verify(252,14,new int[]{214,214,214,214},new int[]{170,195,234,249},-1,252);
  verify(352,14,new int[]{428,428,428,428},new int[]{318,525,249,405},-1,525);
  verify(372,14,new int[]{214,214,214,214},new int[]{150,680,210,480},-1,680);
  verify(252,14,new int[]{214,0,214},new int[]{260,999,333},2,260);
  verify(-1,-2,new int[]{214},new int[]{10},-1,10);
  verify(100,Integer.MAX_VALUE,new int[]{214},new int[]{200},-1,200);
  java.util.Random random=new java.util.Random(571);
  for(int k=0;k<2000;k++){
   int floor=252+random.nextInt(121),reserve=14,hidden=random.nextInt(5)-1;
   int[] widths=new int[]{214,214,214,214},desired=new int[4];int expected=floor;
   for(int n=0;n<4;n++){desired[n]=random.nextInt(1200);if(n!=hidden)expected=Math.max(expected,desired[n]);}
   verify(floor,reserve,widths,desired,hidden,expected);
  }
  System.out.println("PASS "+checks+" actual carousel sizing contracts (native measured heights simulated)");
 }
}''')
    subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-d',str(tmp),view,group,test],check=True)
    subprocess.run(['java','-cp',str(tmp),'Test'],check=True)
