#!/usr/bin/env python3
"""Run actual balance formatting/style/width methods with real Java locale formats."""
from pathlib import Path
import subprocess,tempfile,sys,re
root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[2]
p=root/"TMessagesProj/src/main/java/org/telegram/ui/Components/ProfileBalanceView.java"
s=p.read_text()
def method(sig):
 a=s.index(sig);b=s.index("{",a)+1;d=1
 while d:
  d+=(s[b]=="{")-(s[b]=="}");b+=1
 return s[a:b]
methods="\n".join(method(x) for x in ("public void setBalance(","public void setProfileV2(", "private void updateBalanceText(", "protected float getPillWidth(", "protected float getProfileV2ContentScale(", "protected float getContentWidth("))
actual_fields=re.search(r'private final DecimalFormat balanceFormat[^;]+;',s).group(0)
harness=r"""
import java.math.*;
import java.text.*;
import java.util.*;
class LocaleController {
 static Locale locale;static final LocaleController instance=new LocaleController();
 static LocaleController getInstance(){return instance;}
 Locale getSystemDefaultLocale(){return locale;}
}
class RelativeSizeSpan {float scale;RelativeSizeSpan(float s){scale=s;}}
class SpannableString implements CharSequence {
 final String text;int spanStart=-1,spanEnd=-1;float spanScale;
 SpannableString(CharSequence t){text=t.toString();}
 public int length(){return text.length();}
 public char charAt(int i){return text.charAt(i);}
 public CharSequence subSequence(int start,int end){return text.subSequence(start,end);}
 public String toString(){return text;}
 void setSpan(RelativeSizeSpan span,int start,int end,int flags){spanStart=start;spanEnd=end;spanScale=span.scale;}
}
class Text {
 final CharSequence content; final float size;float limit=-1;
 Text(CharSequence t,float s,Object font){content=t;size=s;}
 void ellipsize(float f){limit=f;}
 float getWidth(){
  float width=content.length()*size*.6f;
  if(content instanceof SpannableString ss && ss.spanStart>=0)
   width-=(ss.spanEnd-ss.spanStart)*size*.6f*(1-ss.spanScale);
  return limit<0?width:Math.min(width,limit);
 }
}
class AndroidUtilities {
 static Object regular(){return null;}static Object bold(){return null;}
}
class R {static class string {static int StarsBalance=1;}}
class Base {
 public void setProfileV2(boolean enabled){}
 protected float getPillWidth(float maxWidth){return 0;}
 protected float getProfileV2ContentScale(float width){return 1;}
 protected float getContentWidth(float maxWidth){return 0;}
}
class BalanceTypographyCheck extends Base {
 Text label,amount;
 String formattedBalance="0"; boolean profileV2Layout;
 float profileV2NaturalContentWidth;
 String desc;
 FORMAT_FIELD
 void setContentDescription(String s){desc=s;}
 void invalidate(){}
 static int dp(float v){return Math.round(v);}
 static String getString(int id){return "Balance";}
 METHODS
 static int checks;
 static void check(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
 public static void main(String[] args){
  long[] sums={1_234_560_000_000L,1_234_000_000_000L,-1_234_560_000_000L,-1_234_000_000_000L,
     0L,100_000_000L,1L,-1L,Long.MIN_VALUE,Long.MAX_VALUE,1_234_500_000_000L};
  for(String lang:new String[]{"de-DE","uk-UA","ru-RU","en-US","fr-FR","ar-EG","fa-IR","he-IL","hi-IN","ar-EG-u-nu-latn","de-CH"}){
   LocaleController.locale=Locale.forLanguageTag(lang);
   BalanceTypographyCheck p=new BalanceTypographyCheck();p.setProfileV2(true);
   char dec=p.balanceFormat.getDecimalFormatSymbols().getDecimalSeparator();
   for(long value:sums){
    p.setBalance(value);
    String expected=p.balanceFormat.format(BigDecimal.valueOf(value,9).setScale(2,RoundingMode.DOWN).stripTrailingZeros());
    SpannableString ss=(SpannableString)p.amount.content;
    int pos=expected.indexOf(dec);
    boolean hasFraction=pos>=0&&pos+1<expected.length();
    String context=lang+" "+expected;
    check(ss.text.equals(expected)&&p.desc.endsWith(expected),context+" preserve formatted number and spoken text");
    check(ss.spanStart==(hasFraction?pos:-1),context+" fraction starts at locale decimal; expected "+pos+" got "+ss.spanStart);
    check(ss.spanEnd==(hasFraction?expected.length():-1),context+" fractional end");
    check(!hasFraction||ss.spanScale==.75f,context+" native 9/12 ratio");
    check(p.amount.size==12&&p.label.size==12,context+" integral/label full size");
    for(int max:new int[]{32,72,120,288,600}){
      float width=p.getPillWidth(max);
      float available=Math.max(0,width-24);
      float scale=p.getProfileV2ContentScale(available);
      check(width<=max&&scale>=0&&scale<=1,context+" width/scale bounded");
      check(p.profileV2NaturalContentWidth*scale<=available+.001f,context+" scaled content fits capsule");
    }
    p.setProfileV2(false);
    SpannableString legacy=(SpannableString)p.amount.content;
    check(legacy.text.equals(expected)&&legacy.spanStart==-1&&p.amount.size==11,context+" legacy text unchanged");
    p.setProfileV2(true);
    SpannableString restored=(SpannableString)p.amount.content;
    check(restored.spanStart==ss.spanStart&&restored.spanEnd==ss.spanEnd,context+" V2 rebind restores same fraction");
   }
  }
  System.out.println("PASS: "+checks+" real locale formatter + actual balance style/scale cases (11 locales, synthetic values only)");
 }
}
""".replace("FORMAT_FIELD",actual_fields).replace("METHODS",methods)
with tempfile.TemporaryDirectory() as t:
 f=Path(t)/"BalanceTypographyCheck.java";f.write_text(harness)
 subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main","-d",t,str(f)],check=True)
 subprocess.run(["java","-cp",t,"BalanceTypographyCheck"],check=True)
