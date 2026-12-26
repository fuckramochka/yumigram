#!/usr/bin/env python3
"""Exercise actual extracted status reserve cache against a deterministic
layout double. Native Android measure/paint is covered by the separate
YumiorStatusRenderingTest instrumentation (not run by this host script)."""
from pathlib import Path
import os, subprocess, tempfile, shutil
ROOT=Path(__file__).resolve().parents[2]
source=(ROOT/'TMessagesProj/src/main/java/org/telegram/ui/UpdateHero.java').read_text()
def extract(s,n):
    start=s.index(n);end=s.index('{',start)+1;depth=1
    while depth:
        depth+=(s[end]=='{')-(s[end]=='}');end+=1
    return s[start:end]
reserve=extract(source,'static final class TransferDetail')
samples=extract(source,'private static String[] transferLayoutSamples(')
assert 'setText(' not in reserve, 'measure-only samples never become visible/accessibility copy'
assert 'setContentDescription(' not in reserve
assert 'StaticLayout.Builder.obtain(candidate' in reserve
assert 'Math.max(getMeasuredHeight(), reserveHeight)' in reserve
assert '.setTextDirection(rtl' in reserve
assert 'reserveWidth' in reserve and 'reserveTextSize' in reserve
assert 'reserveTypeface' in reserve and 'reserveRtl' in reserve and 'reserveLanguage' in reserve and 'reserveLookup' in reserve
assert 'examples.add(YumiLocale.getString(R.string.YumiActionsLookup));' in samples
assert 'invalidateReserve' not in source, 'adapter rebinding must not invalidate reserve every update'
assert 'headerRow.addView(icon, dp(32), dp(32))' in source
assert 'statusCard.addView(detail, LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)' in source
assert 'statusCard.addView(track, trackParams)' in source
assert 'headerRow.indexOfChild(icon) != iconIndex' in source
assert 'state == State.VERIFYING ? -1 : percent' in source
assert 'track.setVisibility(!transfer ? GONE : shownPercent >= 0 ? VISIBLE : INVISIBLE)' in source
assert 'detail.setVisibility(transfer ? VISIBLE : GONE)' in source
assert 'state == State.ERROR && info != null' in source
track=(ROOT/'TMessagesProj/src/main/java/org/telegram/ui/Components/yumior/YumiorProgressTrack.java').read_text()
assert 'if (percent < 0 || getWidth() <= 0 || getHeight() <= 0) return' in track
assert 'new YumiorProgressTrack(context)' in source
update=(ROOT/'TMessagesProj/src/main/java/org/telegram/ui/YumiUpdateActivity.java').read_text()
create=extract(update,'public View createView(')
assert 'devProgressText = new UpdateHero.TransferDetail(context);' in create
assert 'devProgressText.setMinLines(2);' in create and 'devProgressText.setFontFeatureSettings("tnum");' in create
assert 'devProgressView.addView(devProgressText, LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)' in create
render=extract(update,'private void renderDeveloperProgress(')
assert '? R.string.YumiActionsLookup : R.string.YumiUpdatePreparingDownload' in render
assert 'run.branch' not in render and 'run.sha' not in render
fill=extract(update,'private void fillActions(')
assert 'devTitle = YumiLocale.getString(R.string.YumiUpdateInstallNow);' in fill
assert fill.count('R.string.YumiActionsBuildMetadata')==1
assert 'devRun.branch, devRun.sha, devRun.createdAt,' in fill and 'AndroidUtilities.formatFileSize(devRun.size)' in fill
assert fill.count('devRun.sha')==1 and 'devRun.sha.substring(' not in fill
fixture=r'''
class StatusReserve {
 static int checks;
 static void check(boolean ok,String why){checks++;if(!ok)throw new AssertionError(why);}
 static class Context {}
 static class Paint {
  float size=13;
  float getTextSize(){return size;}
 }
 static class TextView {
  Paint paint=new Paint();
  String text=""; int w,h;
  android.graphics.Typeface typeface=new android.graphics.Typeface(1);
  TextView(Context c){}
  Paint getPaint(){return paint;}
  android.graphics.Typeface getTypeface(){return typeface;}
  protected void onMeasure(int width,int height){w=width;h=heightFor(text,paint,w-8)+8;}
  int getMeasuredWidth(){return w;}int getMeasuredHeight(){return h;}
  int getCompoundPaddingLeft(){return 4;}int getCompoundPaddingRight(){return 4;}
  int getCompoundPaddingTop(){return 4;}int getCompoundPaddingBottom(){return 4;}
  boolean getIncludeFontPadding(){return true;}
  float getLineSpacingExtra(){return 0;}float getLineSpacingMultiplier(){return 1;}
  int getBreakStrategy(){return 0;}int getHyphenationFrequency(){return 0;}
  void setMeasuredDimension(int width,int height){w=width;h=height;}
  int resolveSize(int height,int spec){return spec==0?height:Math.min(height,spec);}
 }
 // Deterministic host double, not Android font shaping. Wrapping and cache
 // decisions are exercised using the production onMeasure implementation.
 static int heightFor(String text,Paint paint,int width){
  int chars=Math.max(1,(int)(width/(paint.size*.58f)));
  int rows=Math.max(1,(text.length()+chars-1)/chars);
  return (int)(rows*paint.size*1.3f)+3;
 }
 static class StaticLayout {
  static int builds;
  int height;
  StaticLayout(int h){height=h;}
  int getHeight(){return height;}
  static class Builder {
   String text; Paint paint;int width;
   static Builder obtain(String t,int a,int b,Paint p,int w){Builder x=new Builder();x.text=t.substring(a,b);x.paint=p;x.width=w;return x;}
   Builder setTextDirection(Object o){return this;}
   Builder setIncludePad(boolean b){return this;}
   Builder setLineSpacing(float a,float b){return this;}
   Builder setBreakStrategy(int i){return this;}
   Builder setHyphenationFrequency(int i){return this;}
   StaticLayout build(){builds++;return new StaticLayout(heightFor(text,paint,width));}
  }
 }
 static class TextUtils {static boolean equals(CharSequence a,CharSequence b){return java.util.Objects.equals(a,b);}}
 static class YumiorStyle {static boolean rtl;static boolean isRtl(TextView x){return rtl;}}
 static class R {static class string {static int YumiUpdatePreparingDownload=1,YumiUpdateSeconds=2,YumiActionsLookup=3;}}
 static class YumiLocale {
  static String language="Preparing download", lookup="Checking successful builds…";
  static String getString(int id){return id==1?language:id==3?lookup:"s";}
 }
 static class AndroidUtilities {
  static String formatFileSize(long b){return b<1024?b+" B":b<1048576?"1024.0 KB":b<1048576000?"1000.0 MB":"2.05 GB";}
 }
 static class LocaleController {static String formatDuration(int v){return "596523 hours 59 minutes 59 seconds";}}
 METHODS
 public static void main(String[] args){
  for(int width:new int[]{248,264,360,412}){
   for(float size:new float[]{13,26}){
    TransferDetail t=new TransferDetail(new Context());
    t.paint.size=size;t.text="12 MB";int start=StaticLayout.builds;t.onMeasure(width,0);int reserve=t.h;
    check(StaticLayout.builds>start,"initial reserve measured");
    int cached=StaticLayout.builds;
    for(String sample:transferLayoutSamples()){
      t.text=sample;t.onMeasure(width,0);
      check(t.h==reserve,"formatter shape must not move following controls");
      check(t.text.equals(sample),"measurement did not replace displayed text");
      check(StaticLayout.builds==cached,"no per-progress layout reserve rebuild");
    }
    t.text="new real long value ".repeat(50);t.onMeasure(width,0);
    check(t.h>reserve,"unexpected longer content grows, never clips");
    check(StaticLayout.builds==cached,"natural growth does not rebuild bound samples");
    t.text="12 MB";t.onMeasure(width,0);check(t.h==reserve,"normal height restored after outlier");
    t.onMeasure(width-5,0);check(StaticLayout.builds>cached,"new width recalculates reserve");
    cached=StaticLayout.builds;t.paint.size=size+1;t.onMeasure(width-5,0);check(StaticLayout.builds>cached,"new font size recalculates");
    cached=StaticLayout.builds;YumiorStyle.rtl=!YumiorStyle.rtl;t.onMeasure(width-5,0);check(StaticLayout.builds>cached,"RTL remeasures");
    cached=StaticLayout.builds;YumiLocale.language+="!";t.onMeasure(width-5,0);check(StaticLayout.builds>cached,"language remeasures");
    cached=StaticLayout.builds;YumiLocale.lookup+="!";t.onMeasure(width-5,0);check(StaticLayout.builds>cached,"developer lookup label locale remeasures");
    cached=StaticLayout.builds;t.typeface=new android.graphics.Typeface(2);t.onMeasure(width-5,0);check(StaticLayout.builds>cached,"new typeface recalculates");
    t.onMeasure(width-5,100);check(t.h<=100,"parent bound obeyed");
   }
  }
  System.out.println("PASS "+checks+" extracted reserve/cache decisions (synthetic layout; not device)");
 }
}
'''.replace(' METHODS',reserve+'\n'+samples)
jdk=Path(os.environ.get('JAVA_HOME',str(ROOT.parent/'T8-QA/jdk')))
java=str(jdk/'bin/java') if (jdk/'bin/java').exists() else shutil.which('java')
with tempfile.TemporaryDirectory(prefix='yumior-status-reserve-') as td:
    d=Path(td)
    files={'StatusReserve.java':fixture,
           'android/graphics/Typeface.java':'package android.graphics; public class Typeface {public Typeface(int i){}}',
           'android/text/TextDirectionHeuristics.java':'package android.text; public class TextDirectionHeuristics { public static final Object FIRSTSTRONG_RTL=new Object(), FIRSTSTRONG_LTR=new Object(); }'}
    for f,v in files.items():
        p=d/f;p.parent.mkdir(parents=True,exist_ok=True);p.write_text(v)
    subprocess.run([java,'-m','jdk.compiler/com.sun.tools.javac.Main','-source','17','-target','17','-d',td,*[str(d/f) for f in files]],check=True)
    subprocess.run([java,'-cp',td,'StatusReserve'],check=True)
print('PASS source layout, transfer truthfulness, RTL and measurement-only sample constraints')
