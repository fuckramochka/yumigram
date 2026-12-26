#!/usr/bin/env python3
"""T15 shared transfer track: actual Java drawing logic against synthetic Canvas, no Android render."""
from pathlib import Path
import subprocess,tempfile
ROOT=Path(__file__).resolve().parents[2]
UI=ROOT/'TMessagesProj/src/main/java/org/telegram/ui'
C=UI/'Components/yumior'
src=(C/'YumiorProgressTrack.java').read_text()
h=(UI/'UpdateHero.java').read_text()
u=(UI/'YumiUpdateActivity.java').read_text()
assert 'new YumiorProgressTrack(context)' in h and 'new YumiorProgressTrack(context)' in u
assert 'track.setTokens(tokens)' in h and 'devProgressBar.setTokens(tokens)' in u
assert 'track.setVisibility(!transfer ? GONE : shownPercent >= 0 ? VISIBLE : INVISIBLE)' in h
assert 'devProgressBar.setVisibility(measuredPercent >= 0 ? View.VISIBLE : View.INVISIBLE)' in u
assert 'activity.devProgressBar.setPercent(measuredPercent)' in u
assert 'devProgressBar.setPercent(-1)' in u and 'devProgressBar.setProgress(0)' not in u
assert 'YumiorTokens.ensure(tokens.secondaryInk, tokens.rowSurface, 4.5)' in u
assert 'DeveloperProgressCard extends LinearLayout implements Theme.Colorable' in u
assert 'updateColors() { styleDeveloperProgress(); }' in u
with tempfile.TemporaryDirectory() as temp:
 p=Path(temp)
 files={
 'android/content/Context.java':'package android.content; public class Context {}',
 'android/view/View.java':'''package android.view; import android.content.Context; import android.graphics.Canvas; public class View {
 public int w=100,h=4, invalid; public boolean rtl;
 public View(Context c){} public int getWidth(){return w;} public int getHeight(){return h;}
 public void invalidate(){invalid++;} protected void onDraw(Canvas c){} }''',
 'android/graphics/Paint.java':'package android.graphics; public class Paint {public static final int ANTI_ALIAS_FLAG=1; public int color; public Paint(int v){} public void setColor(int c){color=c;}}',
 'android/graphics/Canvas.java':'''package android.graphics; import java.util.ArrayList; public class Canvas{
 public final ArrayList<float[]> rects=new ArrayList<>(); public final ArrayList<Integer> colors=new ArrayList<>();
 public void drawRoundRect(float l,float t,float r,float b,float rx,float ry,Paint p){rects.add(new float[]{l,t,r,b,rx,ry});colors.add(p.color);} }''',
 'org/telegram/messenger/AndroidUtilities.java':'package org.telegram.messenger; public class AndroidUtilities{public static int dp(float x){return (int)x;}}',
 'org/telegram/ui/ActionBar/Theme.java':'package org.telegram.ui.ActionBar; public class Theme { public interface ResourcesProvider{} }',
 'org/telegram/messenger/yumigram/style/ThemeRoles.java':'''package org.telegram.messenger.yumigram.style; import org.telegram.ui.ActionBar.Theme;
 public class ThemeRoles{public int background,surface,primaryText,secondaryText,accent,outline,error;
 public static ThemeRoles resolve(Theme.ResourcesProvider p){return new ThemeRoles();}}''',
 'org/telegram/ui/Components/yumior/YumiorStyle.java':'package org.telegram.ui.Components.yumior; import android.view.View; public class YumiorStyle{public static boolean isRtl(View v){return v.rtl;}}',
 'org/telegram/ui/Components/yumior/Test.java':'''package org.telegram.ui.Components.yumior;
 import android.content.Context; import android.graphics.Canvas; import java.util.Random;
 public class Test{
 static int checks; static void ck(boolean b){checks++;if(!b)throw new AssertionError(checks);}
 static Canvas draw(YumiorProgressTrack t){Canvas c=new Canvas();t.onDraw(c);return c;}
 public static void main(String[]args){
  YumiorProgressTrack track=new YumiorProgressTrack(new Context());Random r=new Random(15);
  for(int i=0;i<2000;i++){
   YumiorTokens t=YumiorTokens.fromColors(r.nextInt(),r.nextInt(),r.nextInt(),r.nextInt(),r.nextInt(),r.nextInt(),r.nextInt());
   track.setTokens(t);track.setPercent(-1);ck(draw(track).rects.size()==0);
   track.w=1+r.nextInt(1000);track.h=1+r.nextInt(16);
   track.setPercent(0);Canvas empty=draw(track);ck(empty.rects.size()==2);
   ck(YumiorTokens.contrast(empty.colors.get(0),empty.colors.get(1))>=3);
   track.setPercent(40);track.rtl=false;Canvas left=draw(track);ck(left.rects.size()==3);
   ck(YumiorTokens.contrast(left.colors.get(2),left.colors.get(1))>=3);
   float[] inner=left.rects.get(1),fill=left.rects.get(2);
   ck(Math.abs((fill[2]-fill[0])-(inner[2]-inner[0])*.4f)<0.001f);
   ck(fill[0]==inner[0]&&fill[2]<=inner[2]&&fill[4]<=Math.min((fill[2]-fill[0])/2,(fill[3]-fill[1])/2)+0.001f);
   track.rtl=true;Canvas right=draw(track);float[] mirror=right.rects.get(2);
   ck(mirror[2]==inner[2]&&Math.abs((mirror[2]-mirror[0])-(fill[2]-fill[0]))<0.001f);
   track.setPercent(999);float[] full=draw(track).rects.get(2);ck(Math.abs(full[0]-inner[0])<0.001f&&full[2]==inner[2]);
   int inv=track.invalid;track.setPercent(100);track.setTokens(t);ck(track.invalid==inv);
   track.setPercent(-100);ck(draw(track).rects.isEmpty());
  }
  track.setPercent(50);track.w=0;ck(draw(track).rects.isEmpty());track.w=10;track.h=0;ck(draw(track).rects.isEmpty());
  System.out.println("PASS "+checks+" shared progress track canvas/contrast/RTL checks");
 }}'''
 }
 for name,contents in files.items():
  dest=p/name;dest.parent.mkdir(parents=True,exist_ok=True);dest.write_text(contents)
 subprocess.run(['javac','-d',temp,*map(str,p.rglob('*.java')),str(C/'YumiorProgressTrack.java'),str(C/'YumiorTokens.java')],check=True)
 subprocess.run(['java','-cp',temp,'org.telegram.ui.Components.yumior.Test'],check=True)
