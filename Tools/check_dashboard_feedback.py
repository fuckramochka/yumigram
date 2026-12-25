#!/usr/bin/env python3
"""TIDE hub pressed/focused state composition via actual source-extracted helper.
Synthetic drawable state model only: no Android render, gesture replay or timing claim."""
from pathlib import Path
import os, subprocess, sys, tempfile
root=Path(sys.argv[1]) if len(sys.argv)>1 else Path(__file__).resolve().parents[1]
source=(root/'TMessagesProj/src/main/java/org/telegram/ui/YumiDashboard.java').read_text()
start=source.index('private void paintTarget(');i=source.index('{',start)+1;depth=1
while depth:
    depth+=(source[i]=='{')-(source[i]=='}');i+=1
method=source[start:i].replace('android.graphics.drawable.','').replace('android.R.attr.','R.attr.')
stub=r'''
class FeedbackCheck {
 static class R {static class attr {static final int state_focused=1,state_pressed=2;}}
 static class Color {static final int TRANSPARENT=0;}
 static class Theme {static int multAlpha(int ink,float a){return (ink&0xffffff)|((int)(a*255)<<24);}}
 static class Drawable {}
 static class GradientDrawable extends Drawable {int color,stroke;float radius;void setColor(int c){color=c;}void setCornerRadius(float x){radius=x;}void setStroke(int w,int c){stroke=c;}}
 static class StateListDrawable extends Drawable {
     java.util.List<int[]> states=new java.util.ArrayList<>();java.util.List<Drawable> shapes=new java.util.ArrayList<>();
     void addState(int[] s,Drawable d){states.add(s);shapes.add(d);}
     Drawable select(boolean focused,boolean pressed){
         for(int i=0;i<states.size();i++){boolean match=true;for(int state:states.get(i))match&=state==R.attr.state_focused?focused:pressed;
         if(match)return shapes.get(i);}throw new AssertionError("Missing idle drawable");}
 }
 static class RippleDrawable extends Drawable {}
 static class LayerDrawable extends Drawable {Drawable[] children;LayerDrawable(Drawable[] c){children=c;}}
 static class YumiorStyle {
     static boolean motion=true;
     static boolean motionAllowed(){return motion;}
     static Drawable rounded(int color,float radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(radius);return d;}
     static Drawable ripple(int fill,int ink,float radius){return new RippleDrawable();}
 }
 static class View {Drawable foreground;boolean focusable;int min;void setForeground(Drawable v){foreground=v;}void setFocusable(boolean v){focusable=v;}void setMinimumHeight(int v){min=v;}}
 static int dp(float n){return Math.round(n);}
 void bindPalette(Runnable r){r.run();}
 static void req(boolean b,String why){if(!b)throw new AssertionError(why);}
 void run(){
   for(boolean motion:new boolean[]{true,false}) {
     YumiorStyle.motion=motion;View v=new View();paintTarget(v,()->0xffaf90df,18);
     req(v.focusable&&v.min==48,"native focus/48dp target");
     LayerDrawable layers=(LayerDrawable)v.foreground;
     req(layers.children.length==2,"separate press/focus layers");
     StateListDrawable focus=(StateListDrawable)layers.children[1];
     GradientDrawable focused=(GradientDrawable)focus.select(true,true), idle=(GradientDrawable)focus.select(false,true);
     req(focused.stroke==0xffaf90df&&idle.stroke==0,"focus persists on press");
     if(motion) req(layers.children[0] instanceof RippleDrawable,"native ripple always attached");
     else {
       StateListDrawable press=(StateListDrawable)layers.children[0];
       req(((GradientDrawable)press.select(true,true)).color!=0&&((GradientDrawable)press.select(false,true)).color!=0,"immediate pressed feedback with or without focus");
       req(((GradientDrawable)press.select(true,false)).color==0&&((GradientDrawable)press.select(false,false)).color==0,"release restores transparent pressed layer");
     }
   }
   System.out.println("PASS source-extracted hub feedback composition: native ripple persists, independent focus, static reduced-motion press");
 }
 public static void main(String[] args){new FeedbackCheck().run();}
'''
with tempfile.TemporaryDirectory() as tmp:
 f=Path(tmp)/'FeedbackCheck.java';f.write_text(stub+method+'\n}')
 subprocess.run([os.environ.get('JAVAC','javac'),'-d',tmp,str(f)],check=True)
 subprocess.run([os.environ.get('JAVA','java'),'-cp',tmp,'FeedbackCheck'],check=True)
