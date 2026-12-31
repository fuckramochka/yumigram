#!/usr/bin/env python3
"""Actual constructor/callsite text + synthetic receiver and emoji-account operations (no media)."""
from pathlib import Path
import re, subprocess, sys, tempfile
root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[2]
java=root/'TMessagesProj/src/main/java/org/telegram'
sheet=(java/'ui/Stars/StarGiftSheet.java').read_text()
profile=(java/'ui/Stars/ProfileGiftsView.java').read_text()
image=(java/'messenger/ImageReceiver.java').read_text()
emoji=(java/'ui/Components/AnimatedEmojiDrawable.java').read_text()
loader=(java/'messenger/ImageLoader.java').read_text()
intro=(java/'ui/Stars/StarsIntroActivity.java').read_text()
def block(s,at):
    a=s.index('{',at); i=a+1; d=1
    while d:
        d+=(s[i]=='{')-(s[i]=='}');i+=1
    return s[a:i]
image_ctor=block(image,image.index('public ImageReceiver(View view)'))
image_set=block(image,image.index('public void setCurrentAccount(int value)'))
emoji_set=block(emoji,emoji.index('public void setCurrentAccount(int account)',emoji.index('public static class SwapAnimatedEmojiDrawable')))
emoji_account_expr=re.search(r'AnimatedEmojiDrawable\.make\((account != null \? account : UserConfig.selectedAccount), cacheType, document\)',emoji)
assert emoji_account_expr and 'final int currentAccount = imageReceiver.getCurrentAccount();' in loader
assert 'imageReceiver.setImage(' in block(intro,intro.index('public static void setGiftImage(ImageReceiver imageReceiver, TLRPC.Document'))
assert 'private final int currentAccount;' in profile and 'this.currentAccount = currentAccount;' in profile
assert 'getProfileGiftsList(dialogId)' in profile and 'StarsController.getInstance(currentAccount)' in profile
start=sheet.index('public static class StarGiftDrawableIcon')
end=sheet.index('public void setGradient',start)
constructors=sheet[start:end]
methods=[]
for m in re.finditer(r'(?m)^\s*(?:public\s+)?StarGiftDrawableIcon\(View view,',constructors):
    a=m.start()
    methods.append(constructors[a:constructors.index('{',a)]+block(constructors,a))
assert methods
start=profile.index('g.starGiftDrawable = new StarGiftSheet.StarGiftDrawableIcon(')
creation=profile[start:profile.index('\n            }\n        }',start)]
assert 'currentAccount, false)' in creation and 'g.starGiftDrawable.onAttachedToWindow();' in creation
harness=r'''
import java.util.ArrayList;
import java.util.List;
class UserConfig {static int selectedAccount;}
class View {boolean attached;View(boolean a){attached=a;}View(){this(false);}boolean isAttachedToWindow(){return attached;}}
class Paint {
 static final int ANTI_ALIAS_FLAG=1,FILTER_BITMAP_FLAG=2;
 Paint(){}Paint(int flags){}void setShader(RadialGradient s){}
}
class ImageReceiver {
 View parentView; Paint roundPaint; int currentAccount; int requestedAccount=-9;
 public ImageReceiver(View view) IMAGE_CTOR
 public void setCurrentAccount(int value) IMAGE_SET
 void setImage(){requestedAccount=currentAccount;}
}
class TLRPC {
 static class Document{}
}
class TL_stars {
 static class StarGift {
  TLRPC.Document sticker=new TLRPC.Document();
  String title="synthetic"; boolean sold_out=false; int availability_total=2;
  List<Object> attributes=new ArrayList<>();
 }
 static class TL_starGift extends StarGift {}
 static class TL_starGiftUnique extends StarGift {}
 static class starGiftAttributeBackdrop {int pattern_color,center_color,edge_color;}
 static class starGiftAttributeModel {TLRPC.Document document=new TLRPC.Document();}
 static class starGiftAttributePattern {TLRPC.Document document=new TLRPC.Document();}
}
class TLGen_StarGiftAttribute_starGiftAttributeBackdrop extends TL_stars.starGiftAttributeBackdrop {}
class TLGen_StarGiftAttribute_starGiftAttributeModel extends TL_stars.starGiftAttributeModel {}
class TLGen_StarGiftAttribute_starGiftAttributePattern extends TL_stars.starGiftAttributePattern {}
class AnimatedEmojiDrawable {
 static class SwapAnimatedEmojiDrawable {
  Integer account;
  int requestedAccount=-9;
  SwapAnimatedEmojiDrawable(View v,boolean b,int size){}
  public void setCurrentAccount(int account) EMOJI_SET
  void set(TLRPC.Document document,boolean ignored){
   if(document!=null) requestedAccount=EMOJI_ACCOUNT;
  }
  void setColor(int c){}
 }
}
class CompatDrawable {final boolean autoAttach;CompatDrawable(View view){this(view,true);}CompatDrawable(View view,boolean autoAttach){this.autoAttach=autoAttach;} final Paint paint=new Paint();}
class RadialGradient{ RadialGradient(float x,float y,float r,int[] c,float[] p,Shader.TileMode mode){} }
class Shader{enum TileMode{CLAMP}}
class Color{static final int WHITE=0xffffffff;}
class R{static class string{static int Gift2SoldOutTitle=1;}}
class Layout{ enum Alignment{ALIGN_CENTER} }
class AndroidUtilities{static Object bold(){return null;}}
class Text{Text(String s,int n,Object o){}Text(String s,int n){}void setColor(int c){}void setMaxWidth(int w){}void align(Layout.Alignment a){}void multiline(int n){}}
class StarsReactionsSheet{
 static class Particles{static int TYPE_RADIAL=1;Particles(int t,int n){}void setBounds(int a,int b,int c,int d){}void generateGrid(){}}
}
class StarGiftSheet{
 static class StarGiftDrawableIcon extends CompatDrawable {
  private final int sizeDp;
  private final TL_stars.StarGift starGift;
  private final View view;
  final ImageReceiver imageReceiver;
  final AnimatedEmojiDrawable.SwapAnimatedEmojiDrawable pattern;
  int profileSymbolColor;
  RadialGradient gradient;
  Text giftName,giftStatus;
  StarsReactionsSheet.Particles particles;
  float patternsScale;
  int attachModel=-9,attachPattern=-9;
  CTORS
  void onAttachedToWindow(){attachModel=imageReceiver.requestedAccount;attachPattern=pattern.requestedAccount;}
  StarGiftDrawableIcon setRounding(int r){return this;}
  void setProfileGiftStickerPlaying(boolean playing){}
  static void setGiftImage(ImageReceiver image,TLRPC.Document doc,int size){ if(doc!=null) image.setImage(); }
  static int dp(float x){return (int)x;}
  static float dpf2(float x){return x;}
  static String getString(int a){return "";}
  static String formatPluralString(String s,int a){return "";}
  static <T> T findAttribute(List<Object> attrs,Class<T> c){for(Object a:attrs)if(c.isInstance(a))return c.cast(a);return null;}
 }
}
class ProfileGiftsView extends View {
 final int currentAccount;
 ProfileGiftsView(int slot,boolean attached){super(attached);currentAccount=slot;}
 static class Gift{
  TL_stars.TL_starGiftUnique uniqueGift;
  StarGiftSheet.StarGiftDrawableIcon starGiftDrawable;
  boolean starGiftDrawableAttached;
 }
 int dp(float n){return (int)n;}
 StarGiftSheet.StarGiftDrawableIcon bind(TL_stars.TL_starGiftUnique uniqueGift){
  Gift g=new Gift();g.uniqueGift=uniqueGift;
  CREATION
  return g.starGiftDrawable;
 }
}
class GiftDrawableAccountCheck {
 static int checks;
 static void check(boolean ok,String label){checks++;if(!ok)throw new AssertionError(label);}
 static TL_stars.TL_starGiftUnique unique(){
   TL_stars.TL_starGiftUnique g=new TL_stars.TL_starGiftUnique();
   g.attributes.add(new TLGen_StarGiftAttribute_starGiftAttributeBackdrop());
   g.attributes.add(new TLGen_StarGiftAttribute_starGiftAttributeModel());
   g.attributes.add(new TLGen_StarGiftAttribute_starGiftAttributePattern());
   return g;
 }
 static void account(StarGiftSheet.StarGiftDrawableIcon d,int slot,boolean attached,String context){
    check(d.imageReceiver.currentAccount==slot,"receiver owner "+context);
    check(d.imageReceiver.requestedAccount==slot,"model requested before constructor return "+context);
    check(d.pattern.requestedAccount==slot,"pattern requested before constructor return "+context);
    check(d.attachModel==(attached?slot:-9)&&d.attachPattern==(attached?slot:-9),"owner before attachment "+context);
 }
 public static void main(String[] args){
  TL_stars.TL_starGiftUnique gift=unique();
  for(int selected=0;selected<4;selected++)
   for(int slot:new int[]{1,2,3,0})
    for(boolean attached:new boolean[]{false,true}){
     UserConfig.selectedAccount=selected;
     ProfileGiftsView v=new ProfileGiftsView(slot,attached);
     StarGiftSheet.StarGiftDrawableIcon d=v.bind(gift);
     account(d,slot,attached,"viewer "+slot+" selected "+selected);
     check(d.pattern.account!=null&&d.pattern.account==slot,"explicit selected profile pattern context");
     check(!d.autoAttach,"floating view owns attachment");
     UserConfig.selectedAccount=(selected+1)%4;
     check(d.imageReceiver.currentAccount==slot&&d.pattern.account==slot,"initialized scope stable across selection change");
     UserConfig.selectedAccount=selected;
     StarGiftSheet.StarGiftDrawableIcon legacy=new StarGiftSheet.StarGiftDrawableIcon(new View(attached),gift,54,.25f);
     account(legacy,selected,attached,"legacy "+selected);
     check(legacy.pattern.account==null,"legacy dynamic selected fallback preserved");
     check(legacy.autoAttach,"legacy native attachment remains automatic");
     TL_stars.TL_starGift standard=new TL_stars.TL_starGift();
     StarGiftSheet.StarGiftDrawableIcon plain=new StarGiftSheet.StarGiftDrawableIcon(new View(attached),standard,54,.25f);
     check(plain.imageReceiver.requestedAccount==selected,"ordinary standard gift untouched");
    }
  System.out.println("PASS "+checks+" source-extracted original/selected slot, constructor order, attachment and legacy checks");
 }
}
'''
harness=harness.replace('IMAGE_CTOR',image_ctor).replace('IMAGE_SET',image_set).replace('EMOJI_SET',emoji_set).replace('EMOJI_ACCOUNT',emoji_account_expr.group(1)).replace('CTORS','\n'.join(methods)).replace('CREATION',creation)
with tempfile.TemporaryDirectory() as t:
 f=Path(t)/'GiftDrawableAccountCheck.java';f.write_text(harness)
 subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-d',t,str(f)],check=True)
 subprocess.run(['java','-cp',t,'GiftDrawableAccountCheck'],check=True)
