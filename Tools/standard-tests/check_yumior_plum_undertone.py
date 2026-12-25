#!/usr/bin/env python3
"""Actual palette math on source-based fixtures and randomized themes; no Android rendering."""
import subprocess, tempfile, sys
from pathlib import Path
root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[2]
src=root/"TMessagesProj/src/main/java"
pkg=src/"org/telegram/ui/Components/yumior"
with tempfile.TemporaryDirectory() as t:
 t=Path(t)
 def put(n,s):
  p=t/n;p.parent.mkdir(parents=True,exist_ok=True);p.write_text(s);return str(p)
 theme=put("org/telegram/ui/ActionBar/Theme.java",'''package org.telegram.ui.ActionBar;public class Theme{public interface ResourcesProvider{}
 public static int getColor(int k,ResourcesProvider p){return 0;}
 public static final int key_windowBackgroundWhite=1,key_dialogBackground=2,key_windowBackgroundWhiteInputField=3,key_windowBackgroundWhiteBlackText=4,key_windowBackgroundWhiteGrayText=5,key_windowBackgroundWhiteBlueText=6,key_windowBackgroundWhiteGrayText4=7,key_chat_inBubbleSelected=8,key_text_RedRegular=9,key_chat_messagePanelBackground=10,key_chat_inBubble=11,key_chat_outBubble=12;}''')
 test=put("org/telegram/ui/Components/yumior/Test.java",'''package org.telegram.ui.Components.yumior;import java.util.*;
public class Test{
 static int n,changed;static void ok(boolean b){n++;if(!b)throw new AssertionError();}
 static void ratio(int a,int b,double r){ok(YumiorTokens.contrast(a,b)>=r);}
 static YumiorTokens take(int bg,int dialog,int primary,int secondary,int accent,int outline,int error){
 YumiorTokens t=YumiorTokens.fromColors(bg,dialog,primary,secondary,accent,outline,error);
 bg|=0xff000000;
 int brand=YumiorTokens.over(accent,bg);
 int body=YumiorTokens.mix(bg,YumiorTokens.over(dialog,bg),.24);
 int old=YumiorTokens.mix(body,brand,t.dark?(t.oled?.06:.055):.035);
 int r=body>>16&255,g=body>>8&255,b=body&255;
 int spread=Math.max(r,Math.max(g,b))-Math.min(r,Math.min(g,b));
 if(!t.dark||t.oled||spread>=64){ok(t.surface==old);}
 else{
  if(t.surface!=old)changed++;
  double weight=.18*Math.max(0,1-spread/64.0);
  ok(t.surface==YumiorTokens.mix(old,0xff332334,weight));
  // Restrained, bounded movement in each sRGB channel.
  for(int shift:new int[]{0,8,16})ok(Math.abs((t.surface>>shift&255)-(old>>shift&255))<=51);
 }
 ok(t.hero==(t.oled?bg:t.dark?YumiorTokens.mix(t.surface,0xff000000,.42):YumiorTokens.mix(t.surface,primary,.035)));
 ok(t.headerSurface==t.hero&&t.sectionSurface==t.surface);
 int proposed=YumiorTokens.mix(t.surface,t.dark?0xffffffff:0xff000000,t.dark?.045:.025);
 ok(t.rowSurface==(YumiorTokens.sharedNeutralContrast(t.surface,proposed)>=4.5?proposed:t.surface));
 ratio(t.ink,t.rowSurface,4.5);ratio(t.secondaryInk,t.rowSurface,YumiorTokens.sharedNeutralContrast(t.surface,t.rowSurface)>=5?5:4.5);ratio(t.secondaryInk,t.surface,YumiorTokens.sharedNeutralContrast(t.surface,t.rowSurface)>=5?5:4.5);ratio(t.accent,t.rowSurface,4.5);
 ratio(t.controlOutline,t.rowSurface,3);ratio(t.error,t.rowSurface,4.5);ratio(t.disabledInk,t.rowSurface,4.5);
 ratio(t.sectionInk,t.sectionSurface,YumiorTokens.sharedNeutralContrast(t.sectionSurface,t.sectionSurface)>=5?5:4.5);
 ok(t.heroAccent==YumiorTokens.ensure(brand,t.hero,4.5));
 ratio(t.ink,t.surface,4.5);ratio(t.secondaryInk,t.surface,4.5);ratio(t.accent,t.surface,4.5);
 ratio(t.onAccent,t.accent,4.5);ratio(t.quickInk,t.quickSurface,4.5);ratio(t.quickAccent,t.quickSurface,4.5);
 ratio(t.controlOutline,t.surface,3);ratio(t.error,t.surface,4.5);
 return t;
 }
 public static void main(String[] args){
 YumiorTokens dark=take(0xff222b33,0xff222b33,0xffffffff,0x7fffffff,0xff4092cd,0xff808080,0xffee686f);
 YumiorTokens light=take(0xffffffff,0xffffffff,0xff1a1d21,0xff808384,0xff4092cd,0xff808080,0xffcc2929);
 YumiorTokens pink=take(0xff2b202f,0xff2b202f,0xfffaf0f4,0xffc8a4c2,0xffe5486b,0xff806682,0xffef7474);
 YumiorTokens oled=take(0xff000000,0xff101010,0xffffffff,0xffaaaaaa,0xff9f8cf3,0xff666666,0xfff75f77);
 ok(dark.surface!=0xff263847);ok(light.surface!=0xfff2f7fb);ok(oled.hero==0xff000000&&oled.surface!=oled.hero);
 System.out.printf("Source fixtures after: dark=%08x light=%08x pink=%08x OLED=%08x%n",dark.surface,light.surface,pink.surface,oled.surface);
 Random rng=new Random(829);for(int i=0;i<5000;i++)take(rng.nextInt()|0xff000000,rng.nextInt(),rng.nextInt(),rng.nextInt(),rng.nextInt(),rng.nextInt(),rng.nextInt());
 ok(changed>0);System.out.println("PASS "+n+" assertions, "+changed+" low-chroma dark surfaces changed; contrast across body+rows and revised hero preserved.");
 }}
''')
 subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main","-d",str(t),theme,str(src/"org/telegram/messenger/yumigram/style/ThemeRoles.java"),str(pkg/"YumiorTokens.java"),test],check=True)
 subprocess.run(["java","-cp",str(t),"org.telegram.ui.Components.yumior.Test"],check=True)
