#!/usr/bin/env python3
"""Execute actual width allocation helpers, assert real V2 measurement/legacy/route wiring."""
from pathlib import Path
import subprocess, tempfile, os
root=Path(__file__).resolve().parents[2]
cell=(root/'TMessagesProj/src/main/java/org/telegram/ui/Business/ProfileHoursCell.java').read_text()
page=(root/'TMessagesProj/src/main/java/org/telegram/ui/ProfileActivity.java').read_text()
def method(sig):
 i=cell.index(sig);j=cell.index('{',i)+1;n=1
 while n:
  n+=(cell[j]=='{')-(cell[j]=='}');j+=1
 return cell[i:j]
assert 'if (profileV2Layout) {\n            measureProfileV2Hours' in cell
assert 'frameAt(textView, statusWidth, statusHeight, statusTop, leading)' in cell
assert 'frameAt(todayTimeContainer, todayWidth, todayHeight + switchHeight, todayTop, trailing)' in cell
assert 'final int todayTop = stacked ? statusTop + statusHeight + dp(4) : statusTop' in cell
assert 'hoursTextHeight(time, todayTextWidth)' in cell and 'Layout.getDesiredWidth(switchLabel, switchText.getPaint())' in cell
assert 'final int timeWidth = remainingHoursWidth(available, titleWidth, gap)' in cell
assert 'row.setVisibility(expanded ? VISIBLE : GONE);' in cell
assert 'profileV2Layout ? todayTimeTextContainer2 : todayTimeTextContainer' in cell
assert 'return switchText.getClickBounds().contains((int) x, (int) y);' in cell
assert 'if (isProfileV2User()) hoursCell.setProfileV2Layout();' in page
assert 'isProfileV2User() ? position < infoEndRow : notificationsDividerRow < 0 && !myProfile || bizLocationRow >= 0' in page
assert 'hoursShownMine = !hoursShownMine;' in page and 'listAdapter.notifyItemChanged(bizHoursRow);' in page
assert 'TimezonesController.getInstance(UserConfig.selectedAccount)' in cell
assert 'OpeningHoursActivity.adaptWeeklyOpen(value.weekly_open, utcOffset)' in cell
assert 'expanded ? heightMeasureSpec : MeasureSpec.makeMeasureSpec(Math.max(dp(60)' in cell
source='''
class Check {
 METHODS
 public static void main(String[] args) {
 int count=0;
 for(int width:new int[]{208,240,288,328,674})for(int status:new int[]{30,49,85,120,230})
 for(int switchWidth:new int[]{0,90,150,240})for(int arrow:new int[]{0,20})for(boolean rtl:new boolean[]{false,true}) {
   int inner=width-32,gap=8,s=Math.min(inner,status);
   boolean stacked=stackHours(inner,s,gap,Math.max(80+arrow,switchWidth));
   int today=stacked?inner:remainingHoursWidth(inner,s,gap);
   int todayText=Math.max(1,today-arrow);
   if(todayText+arrow!=today)throw new AssertionError();
   int statusLeft=rtl?inner-s:0,statusRight=statusLeft+s;
   int todayLeft=rtl?0:inner-today,todayRight=todayLeft+today;
   if(!stacked && (rtl?todayRight+gap>statusLeft:statusRight+gap>todayLeft))throw new AssertionError();
   if(today>inner || today<1)throw new AssertionError();
   int titleWidth=Math.min(status,Math.max(1,inner-gap-80));
   int timeWidth=remainingHoursWidth(inner,titleWidth,gap);
   if(titleWidth+gap+timeWidth!=inner)throw new AssertionError();
   count++;
 }
 System.out.println("PASS: "+count+" V2 status/today/day width disjoint cases with both RTL and narrow stacked fallback");
 }
}
'''.replace('METHODS',method('private static int remainingHoursWidth(')+'\n'+method('private static boolean stackHours('))
with tempfile.TemporaryDirectory() as d:
 p=Path(d)/'Check.java';p.write_text(source)
 subprocess.run([os.environ.get('JAVAC','javac'),'-d',d,str(p)],check=True)
 subprocess.run(['java','-cp',d,'Check'],check=True)
