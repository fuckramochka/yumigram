#!/usr/bin/env python3
"""Actual V2 tint methods in a synthetic drawable/holder palette model."""
from pathlib import Path
import os,subprocess,tempfile
root=Path(__file__).resolve().parents[2]
ui=root/"TMessagesProj/src/main/java/org/telegram/ui"
cell=(ui/"Cells/TextDetailCell.java").read_text()
profile=(ui/"ProfileActivity.java").read_text()
assert "clearProfileV2ActionImageTint();" in cell.split("public void setImage(Drawable drawable, CharSequence imageContentDescription)",1)[1].split("imageView.setImageDrawable",1)[0]
assert "updateProfileV2ActionImageTint();" in cell.split("public void updateColors()",1)[1]
assert "drawable.mutate()" in cell
assert "Theme.key_windowBackgroundWhiteBlueIcon" in cell
assert "detailCell.setProfileV2ActionImage(drawable, LocaleController.getString(R.string.GiftPremium));" in profile
assert "detailCell.setProfileV2ActionImage(drawable, LocaleController.getString(R.string.GetQRCode));" in profile
assert "detailCell.setImage(drawable, LocaleController.getString(R.string.GiftPremium));" in profile
assert "detailCell.setImage(drawable, LocaleController.getString(R.string.GetQRCode));" in profile
assert "if (!isProfileV2User() && giftRowIconDrawable != null)" in profile
assert "if (!isProfileV2User() && qrRowIconDrawable != null)" in profile
assert "if (areProfileGiftsDisabled() || isProfileV2User() && getProfileV2GiftInfo() == null)" in profile
def method(sig):
 i=cell.index(sig);j=cell.index("{",i)+1;d=1
 while d:
  d+=(cell[j]=="{")-(cell[j]=="}");j+=1
 return cell[i:j]
methods="\n".join(method(sig) for sig in [
 "public void setProfileV2ActionImage(",
 "private void clearProfileV2ActionImageTint()",
 "private void updateProfileV2ActionImageTint()"])
harness='''
class TintCheck {
 static class Color {static final int WHITE=0xffffffff;}
 static class PorterDuff{enum Mode{SRC_IN}}
 record PorterDuffColorFilter(int color, PorterDuff.Mode mode){}
 static class Drawable {
   PorterDuffColorFilter filter;int sets,clears;
   Drawable mutate(){return this;}
   void setColorFilter(PorterDuffColorFilter f){filter=f;sets++;}
   void clearColorFilter(){filter=null;clears++;}
 }
 static class ImageView{
   Drawable image;int invalidates;
   Drawable getDrawable(){return image;}
   void invalidate(){invalidates++;}
 }
 static class Theme{
   static final int key_windowBackgroundWhiteBlueIcon=1;
   static int getColor(int key, Provider provider){return provider.accent;}
 }
 static class Provider{int accent;}
 final Provider resourcesProvider;
 final ImageView imageView=new ImageView();
 boolean profileV2Layout,profileV2Colored,profileV2ActionImage,profileV2ActionTintApplied;
 int profileV2ActionTint;
 TintCheck(Provider p,boolean v2){resourcesProvider=p;profileV2Layout=v2;}
 void setImage(Drawable drawable,CharSequence description){
   clearProfileV2ActionImageTint();
   imageView.image=drawable;
 }
 METHODS
 static void require(boolean pass){if(!pass)throw new AssertionError();}
 public static void main(String[] args){
   int cases=0;
   for(int initial:new int[]{0xff379de5,0xff447799,0xffbbccdd})
    for(int changed:new int[]{0xff1683be,0xff762233,0xff221188})
      for(boolean peer:new boolean[]{false,true}) {
        Provider p=new Provider();p.accent=initial;
        TintCheck a=new TintCheck(p,true),b=new TintCheck(p,true);
        Drawable qr=new Drawable(),gift=new Drawable();
        a.profileV2Colored=b.profileV2Colored=peer;
        a.setProfileV2ActionImage(qr,"QR");b.setProfileV2ActionImage(gift,"gift");
        require(qr.filter.color==(peer?Color.WHITE:initial)&&gift.filter.color==(peer?Color.WHITE:initial));
        a.updateProfileV2ActionImageTint();b.updateProfileV2ActionImageTint();
        require(qr.sets==1&&gift.sets==1);
        p.accent=changed;a.updateProfileV2ActionImageTint();b.updateProfileV2ActionImageTint();
        require(qr.filter.color==(peer?Color.WHITE:changed)&&gift.filter.color==(peer?Color.WHITE:changed));
        a.profileV2Colored=b.profileV2Colored=!peer;
        a.updateProfileV2ActionImageTint();b.updateProfileV2ActionImageTint();
        require(qr.filter.color==(!peer?Color.WHITE:changed)&&gift.filter.color==(!peer?Color.WHITE:changed));
        a.setImage(null,null);
        require(qr.filter==null&&qr.clears==1&&gift.filter!=null);
        Drawable legacy=new Drawable();legacy.setColorFilter(new PorterDuffColorFilter(initial,PorterDuff.Mode.SRC_IN));
        a.setImage(legacy,"other");
        a.updateProfileV2ActionImageTint();
        require(legacy.filter.color==initial&&legacy.sets==1);
        TintCheck old=new TintCheck(p,false);
        old.setProfileV2ActionImage(legacy,"legacy");old.updateProfileV2ActionImageTint();
        require(legacy.filter.color==initial&&legacy.sets==1);
        cases++;
      }
   System.out.println(cases+" two-holder theme/peer/legacy action tint transitions passed");
 }
}
'''.replace("METHODS",methods)
with tempfile.TemporaryDirectory() as tmp:
 path=Path(tmp)/"TintCheck.java";path.write_text(harness)
 subprocess.run([os.environ.get("JAVAC","javac"),"-d",tmp,str(path)],check=True)
 subprocess.run(["java","-cp",tmp,"TintCheck"],check=True)
