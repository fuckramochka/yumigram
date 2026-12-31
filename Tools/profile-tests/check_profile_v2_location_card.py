#!/usr/bin/env python3
"""Execute actual no-map/empty-map predicate and V2 reservation; verify profile bind and legacy."""
from tl_fixture_aliases import normalize_tl_fixture_names
from pathlib import Path
import subprocess, tempfile, os
root=Path(__file__).resolve().parents[2]
cell=normalize_tl_fixture_names((root/'TMessagesProj/src/main/java/org/telegram/ui/Business/ProfileLocationCell.java').read_text())
page=normalize_tl_fixture_names((root/'TMessagesProj/src/main/java/org/telegram/ui/ProfileActivity.java').read_text())
def method(sig):
 i=cell.index(sig);j=cell.index('{',i)+1;n=1
 while n:
  n+=(cell[j]=='{')-(cell[j]=='}');j+=1
 return cell[i:j]
assert 'addView(textView2, 0, labelParams);' in cell
assert 'textView1.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 17);' in cell
assert 'textView2.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);' in cell
assert 'setMinimumHeight(dp(64));' in cell
assert 'if (profileV2Layout ? profileV2HasMap : value.geo_point != null)' in cell
assert 'if (!profileV2Layout || profileV2HasMap)' in cell
assert 'profileV2Layout ? 0 : needDivider ? 1 : 0' in cell
assert 'AndroidUtilities.dpf2(.66f)' in cell
assert 'isProfileV2User() ? position < infoEndRow : notificationsDividerRow < 0 && !myProfile' in page
assert 'profileV2 && view instanceof ProfileLocationCell' in page
assert 'if (isProfileV2User()) locationCell.setProfileV2Layout();' in page
assert 'LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.FILL_HORIZONTAL | Gravity.TOP, LocaleController.isRTL ? 70 : 18' in cell
source='''
class Check {
 static class TLRPC {
 static class GeoPoint {}
 static class TL_geoPointEmpty extends GeoPoint {}
 static class TL_businessLocation {GeoPoint geo_point;}
 }
 METHODS
 public static void main(String[] args) {
 int n=0;for(int width:new int[]{208,240,288,320,674})for(boolean rtl:new boolean[]{false,true})
 for(int mode=0;mode<4;mode++) {
   TLRPC.TL_businessLocation loc=mode==0?null:new TLRPC.TL_businessLocation();
   if(mode==2)loc.geo_point=new TLRPC.TL_geoPointEmpty();
   if(mode==3)loc.geo_point=new TLRPC.GeoPoint();
   boolean map=hasProfileV2Map(loc);
   if(map!=(mode==3))throw new AssertionError();
   int end=profileV2TrailingInsetDp(map),leading=16;
   int left=rtl?end:leading,right=rtl?leading:end;
   int available=width-left-right;
   int old=width-70-18;
   if(!map && available-old!=56)throw new AssertionError();
   if(map && (end!=68||available!=width-84))throw new AssertionError();
   if(available<=0)throw new AssertionError();
   n++;
 }
 System.out.println("PASS: "+n+" exact location map/null/empty/RTL and card reservation cases");
 }
}
'''.replace('METHODS',method('private static boolean hasProfileV2Map(')+'\n'+method('private static int profileV2TrailingInsetDp('))
with tempfile.TemporaryDirectory() as d:
 p=Path(d)/'Check.java';p.write_text(source)
 subprocess.run([os.environ.get('JAVAC','javac'),'-d',d,str(p)],check=True)
 subprocess.run(['java','-cp',d,'Check'],check=True)
