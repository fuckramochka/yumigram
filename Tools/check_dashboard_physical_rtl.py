#!/usr/bin/env python3
"""Run exact row composition helpers in a synthetic non-mirroring layout model."""
from pathlib import Path
import subprocess, tempfile, os
root=Path(__file__).resolve().parents[1]
source=(root/'TMessagesProj/src/main/java/org/telegram/ui/YumiDashboard.java').read_text()
assert 'android:supportsRtl="false"' in (root/'TMessagesProj/config/release/AndroidManifest.xml').read_text()
assert 'layoutNowPlayingHeader(nowPlayingRow, nowPlayingIcon, nowPlayingCopy,\n                nowPlayingTitle, nowPlayingArtist, nowPlayingToggle, LocaleController.isRTL);' in source
assert 'layoutPinnedRow(item, title, stateView, LocaleController.isRTL);' in source
assert 'new PinnedRow(getContext())' in source
assert 'ROW_GAP_DP = 10' in (root/'TMessagesProj/src/main/java/org/telegram/ui/Components/yumior/YumiorTokens.java').read_text()
assert 'alignDashboardText(pinned, LocaleController.isRTL, false);' in source
assert 'bindNowPlayingAction(nowPlayingToggle, actionGeneration, true);' in source
assert 'bindNowPlayingAction(nowPlayingPanel, actionGeneration, false);' in source
assert 'nowPlayingProgress.setOnSeekBarChangeListener' in source
assert 'nowPlayingProgress.setLayoutDirection' not in source  # preserve native seek semantics

def method(signature):
    start=source.index(signature);i=source.index('{',start)+1;depth=1
    while depth:
        depth+=(source[i]=='{')-(source[i]=='}');i+=1
    return source[start:i]

methods='\n'.join(method(s) for s in (
    'private static void alignDashboardText(', 'private static void layoutNowPlayingHeader(', 'static final class PinnedRow ', 'private static void layoutPinnedRow('))
java=r'''
import java.util.*;
import org.telegram.ui.Components.yumior.YumiorDashboardLayout;
class PhysicalDashboardRtl {
 static class Context {}
 static class YumiorTokens {static final int ROW_GAP_DP=10;}
 static class Gravity {static int LEFT=3,RIGHT=5,CENTER_VERTICAL=16;}
 static class View {static int LAYOUT_DIRECTION_LTR=0,TEXT_DIRECTION_FIRST_STRONG_LTR=6,TEXT_DIRECTION_FIRST_STRONG_RTL=7;
  static class MeasureSpec {
   static final int UNSPECIFIED=0,EXACTLY=1<<30;
   static int makeMeasureSpec(int size,int mode){return size|mode;}
   static int getMode(int spec){return spec&0xC0000000;}
   static int getSize(int spec){return spec&0x3FFFFFFF;}
  }
  int desired=20,left,right,padLeft,padRight;
  int desiredWidth(){return desired;}
  void setPadding(int l,int t,int r,int b){padLeft=l;padRight=r;}
  int getPaddingLeft(){return padLeft;} int getPaddingRight(){return padRight;}
 }
 static class ImageView extends View {}
 static class TextView extends View {int gravity,direction,maxWidth=Integer.MAX_VALUE;boolean singleLine=true;
  void setGravity(int g){gravity=g;} void setTextDirection(int d){direction=d;}
  void setSingleLine(boolean b){singleLine=b;} int getMaxWidth(){return maxWidth;} void setMaxWidth(int w){maxWidth=w;}
  @Override int desiredWidth(){return Math.min(desired,maxWidth);}
 }
 static class LayoutParams {static int WRAP_CONTENT=-2;int width,height,leftMargin,rightMargin;float weight;
  LayoutParams(int w,int h,float g){width=w;height=h;weight=g;}
 }
 static class LinearLayout extends View{
  static final int HORIZONTAL=0; int direction=-1;
  LinearLayout(){} LinearLayout(Context c){}
  void setOrientation(int x){} void setGravity(int x){} void setMinimumHeight(int h){}
  protected void onMeasure(int widthSpec,int heightSpec){layout(MeasureSpec.getSize(widthSpec));}
  ArrayList<View> children=new ArrayList<>();
  ArrayList<LayoutParams> params=new ArrayList<>();
  void setLayoutDirection(int d){direction=d;}
  void addView(View v,int w,int h){addView(v,new LayoutParams(w,h,0));}
  void addView(View v){addView(v,new LayoutParams(-2,-2,0));}
  void addView(View v,LayoutParams lp){children.add(v);params.add(lp);}
  void layout(int width){
   int fixed=padLeft+padRight;
   for(int i=0;i<children.size();i++) {
    LayoutParams p=params.get(i); fixed+=p.leftMargin+p.rightMargin;
    if(p.weight==0) fixed+=p.width<0?children.get(i).desiredWidth():p.width;
   }
   int x=padLeft;
   for(int i=0;i<children.size();i++){
    View v=children.get(i);LayoutParams p=params.get(i);
    int w=p.weight>0?Math.max(0,width-fixed):p.width<0?v.desiredWidth():p.width;
    x+=p.leftMargin;v.left=x;v.right=x+w;x=v.right+p.rightMargin;
   }
  }
 }
 static float density=1;
 static int dp(int d){return (int)Math.ceil(d*density);}
 METHODS
 static int checks;
 static void ck(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
 static void run(boolean rtl,int widthDp,float scale){
  LinearLayout row=new LinearLayout(),copy=new LinearLayout();
  ImageView cover=new ImageView(),toggle=new ImageView();
  TextView title=new TextView(),artist=new TextView();
  layoutNowPlayingHeader(row,cover,copy,title,artist,toggle,rtl);row.layout(dp(widthDp));
  ck(row.direction==View.LAYOUT_DIRECTION_LTR,"physical container");
  ck(row.children.get(0)==(rtl?toggle:cover)&&row.children.get(1)==copy&&row.children.get(2)==(rtl?cover:toggle),"native order");
  ck(copy.right-copy.left==dp(widthDp)-dp(48)-dp(42),"weighted metadata");
  ck(toggle.right-toggle.left==dp(48)&&cover.right-cover.left==dp(42),"existing targets");
  ck(copy.padLeft==dp(rtl?8:10)&&copy.padRight==dp(rtl?10:8),"cover-relative gap");
  for(TextView t : new TextView[]{title,artist}) {
   ck(t.gravity==((rtl?Gravity.RIGHT:Gravity.LEFT)|Gravity.CENTER_VERTICAL),"metadata gravity");
   ck(t.direction==(rtl?View.TEXT_DIRECTION_FIRST_STRONG_RTL:View.TEXT_DIRECTION_FIRST_STRONG_LTR),"metadata direction");
  }
  PinnedRow pinned=new PinnedRow(new Context());TextView name=new TextView(),state=new TextView();state.desired=dp((int)(48*scale));
  layoutPinnedRow(pinned,name,state,rtl);pinned.onMeasure(View.MeasureSpec.makeMeasureSpec(dp(widthDp),View.MeasureSpec.EXACTLY),0);
  ck(pinned.direction==View.LAYOUT_DIRECTION_LTR,"pinned container physical");
  ck(pinned.children.get(0)==(rtl?state:name)&&pinned.children.get(1)==(rtl?name:state),"pinned order");
  int gap=dp(YumiorTokens.ROW_GAP_DP), cap=YumiorDashboardLayout.pinnedStateMaxWidth(dp(widthDp),pinned.padLeft,pinned.padRight,gap);
  int expectedState=Math.min(state.desired,cap);
  ck(pinned.stateView==state&&!state.singleLine&&state.getMaxWidth()==cap,"actual pinned state bound");
  ck(state.right-state.left==expectedState&&name.right-name.left+expectedState+gap+pinned.padLeft+pinned.padRight==dp(widthDp),"title gets remaining width");
  ck((rtl?name.left-state.right:state.left-name.right)==gap,"mirrored physical gap");
  state.desired=dp(300);pinned.onMeasure(View.MeasureSpec.makeMeasureSpec(dp(widthDp),View.MeasureSpec.EXACTLY),0);
  ck(state.right-state.left<=cap&&name.right>name.left,"long translated state retains positive title");
  ck((name.gravity&7)==(rtl?Gravity.RIGHT:Gravity.LEFT),"title alignment");
  ck((state.gravity&7)==(rtl?Gravity.LEFT:Gravity.RIGHT),"value alignment");
  ck(name.direction==state.direction,"language direction consistent");
 }
 public static void main(String[]a){
  for(float d:new float[]{.75f,1f,1.5f,2f,2.75f,3f,4f}){
   density=d;for(int w=280;w<=600;w+=4)for(float f:new float[]{1f,1.3f,2f}){run(false,w,f);run(true,w,f);}
  }
  System.out.println("PASS "+checks+" exact dashboard RTL order/alignment and synthetic weighted geometry assertions");
 }
}
'''.replace('METHODS',methods)
with tempfile.TemporaryDirectory() as temp:
    from pathlib import Path
    p=Path(temp)/'PhysicalDashboardRtl.java';p.write_text(java)
    layout = root/'TMessagesProj/src/main/java/org/telegram/ui/Components/yumior/YumiorDashboardLayout.java'
    subprocess.run([os.environ.get('JAVAC','javac'),'-d',temp,str(p),str(layout)],check=True)
    subprocess.run([os.environ.get('JAVA','java'),'-cp',temp,'PhysicalDashboardRtl'],check=True)
