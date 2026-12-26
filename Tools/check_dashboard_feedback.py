#!/usr/bin/env python3
"""Actual dashboard and shared outline feedback, extracted into a synthetic
drawable state model. No Android rendering, gesture or timing claim."""
from pathlib import Path
import os, subprocess, sys, tempfile
root=Path(sys.argv[1]) if len(sys.argv)>1 else Path(__file__).resolve().parents[1]
src=root/'TMessagesProj/src/main/java/org/telegram/ui'
source=(src/'YumiDashboard.java').read_text()
style=(src/'Components/yumior/YumiorStyle.java').read_text()
def method(text,signature):
    start=text.index(signature);i=text.index('{',start)+1;depth=1
    while depth:
        depth+=(text[i]=='{')-(text[i]=='}');i+=1
    return text[start:i]
paint=method(source,'private void paintTarget(')+'\n'+method(source,'private void paintTarget(View target, View feedback,')
shared='\n'.join(method(style,s) for s in ['public static Drawable outlineFeedback(', 'private static Drawable feedbackOutline(', 'public static Drawable rounded(']).replace('android.R.attr.','R.attr.')
stub=r'''
class FeedbackCheck {
 static class R {static class attr {static final int state_focused=1,state_pressed=2,state_enabled=3;}}
 static class Drawable {}
 static class GradientDrawable extends Drawable {
     int color,stroke,strokeWidth;float radius;
     void setColor(int c){color=c;}void setCornerRadius(float x){radius=x;}
     void setStroke(int w,int c){strokeWidth=w;stroke=c;}
 }
 static class StateListDrawable extends Drawable {
     java.util.List<int[]> states=new java.util.ArrayList<>();java.util.List<Drawable> shapes=new java.util.ArrayList<>();
     void addState(int[] s,Drawable d){states.add(s);shapes.add(d);}
     Drawable select(boolean focused,boolean pressed,boolean enabled){
         for(int i=0;i<states.size();i++) {
             boolean match=true;
             for(int state:states.get(i)){
                 int key=Math.abs(state);
                 boolean actual=key==R.attr.state_focused?focused:key==R.attr.state_pressed?pressed:enabled;
                 match &= state>0?actual:!actual;
             }
             if(match)return shapes.get(i);
         }
         throw new AssertionError("Missing idle drawable");
     }
 }
 static class YumiorTokens {
    static int lastInk,lastFill;static double lastRatio;
    static int ensure(int ink,int fill,double ratio){lastInk=ink;lastFill=fill;lastRatio=ratio;return ink;}
 }
 static class YumiorStyle {SHARED}
 static class View {
   Drawable foreground;boolean focusable,duplicateParent;int min;
   void setForeground(Drawable v){foreground=v;}
   void setFocusable(boolean v){focusable=v;}void setMinimumHeight(int v){min=v;}void setDuplicateParentStateEnabled(boolean v){duplicateParent=v;}
 }
 static int dp(float n){return Math.round(n);}
 java.util.ArrayList<Runnable> palette=new java.util.ArrayList<>();
 void bindPalette(Runnable r){palette.add(r);r.run();}
 static void req(boolean b,String why){if(!b)throw new AssertionError(why);}
 void run(){
   int[] fill={0xff181818},ink={0xffaf90df};View v=new View();
   paintTarget(v,()->fill[0],()->ink[0],18);
   req(v.focusable&&v.min==48,"native focus/48dp target");
   req(YumiorTokens.lastFill==fill[0]&&YumiorTokens.lastInk==ink[0]&&YumiorTokens.lastRatio==3,"actual backing passed to contrast");
   verify(v,ink[0]);
   Drawable previous=v.foreground;
   fill[0]=0xffefefef;ink[0]=0xff151515;
   for(Runnable r:palette)r.run();
   req(v.foreground!=previous&&palette.size()==1,"one palette rebind when theme changes");
   req(YumiorTokens.lastFill==fill[0]&&YumiorTokens.lastInk==ink[0],"fresh palette suppliers");
   verify(v,ink[0]);
   View release=new View(),copy=new View();
   paintTarget(release,copy,()->fill[0],()->ink[0],18);
   req(release.focusable&&release.min==48&&release.foreground==null,"whole release remains operable; progress can stay visible");
   req(copy.duplicateParent&&copy.foreground!=null&&!copy.focusable,"non-interactive copy inherits release state");
   verify(copy,ink[0]);
   System.out.println("PASS source-extracted hub state composition: 48dp native focus, transparent rest/press/focus/disabled, strong pressed outline, live palette rebinding");
 }
 void verify(View v,int ink) {
   StateListDrawable state=(StateListDrawable)v.foreground;
   for(boolean enabled:new boolean[]{false,true})
    for(boolean focused:new boolean[]{false,true})
     for(boolean pressed:new boolean[]{false,true}) {
       GradientDrawable d=(GradientDrawable)state.select(focused,pressed,enabled);
       req(d.color==0,"no fill overlay in any state");
       req(d.radius==18,"same target radius");
       int expected=enabled?(pressed?3:focused?2:0):0;
       req(d.strokeWidth==expected,"actual state border width");
       if(expected>0)req(d.stroke==ink,"same focus/press ink");
     }
 }
 public static void main(String[] args){new FeedbackCheck().run();}
}
'''
with tempfile.TemporaryDirectory() as tmp:
    f=Path(tmp)/'FeedbackCheck.java'
    f.write_text(stub.replace('SHARED',shared)[:-2]+paint+'\n}')
    subprocess.run([os.environ.get('JAVAC','javac'),'-d',tmp,str(f)],check=True)
    subprocess.run([os.environ.get('JAVA','java'),'-cp',tmp,'FeedbackCheck'],check=True)
