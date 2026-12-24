#!/usr/bin/env python3
"""Exact profile channel title geometry + production route source checks (no real channels)."""
from pathlib import Path
import os, subprocess, tempfile, sys
root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[2]
cells=root/'TMessagesProj/src/main/java/org/telegram/ui/Cells'
s=(cells/'ProfileV2ChannelHeader.java').read_text(); cell=(cells/'ProfileChannelCell.java').read_text(); p=(cells.parent/'ProfileActivity.java').read_text()
assert 'title.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13)' in s and 'subscribers.setTextSize(AndroidUtilities.dpf2(13))' in s
assert 'title.setTypeface(AndroidUtilities.regular())' in s and 'subscribers.setTypeface(AndroidUtilities.regular())' in s
assert 'titleWidth(width, dp(16), dp(8), countWidth)' in s
assert s.count('LocaleController.isRTL')==2
assert 'title.setSingleLine(true)' in s and 'title.setEllipsize(TextUtils.TruncateAt.END)' in s
assert 'setMeasuredDimension(width, textHeight + 2 * dp(7))' in s
assert 'headerView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14)' in cell and 'subscribersView.setTextSize(dp(11))' in cell
assert 'profileV2Header.setSubscribersShown(subscribersShown)' in cell
assert 'if (profileV2Header == null)' in cell and 'dp(102), MeasureSpec.EXACTLY' in cell
assert 'dialogCell.getMeasuredHeight() + dp(8)' in cell
assert 'new ProfileChannelCell(ProfileActivity.this, isProfileV2User())' in p
assert 'dialogCell.setDialog(-channel.id' in cell and 'getOrCreateStoryViewer().open(' in cell
java='''package org.telegram.ui.Cells;
class Check {
 public static void main(String[]args){int n=0;
  for(int width=0;width<=2400;width+=3)for(int inset:new int[]{12,16,24,32,42,48,64})for(int gap:new int[]{6,8,12,16,21,24,32})
   for(int desired:new int[]{0,1,14,57,130,247,400,950,1600,3000}){
    int count=ProfileV2ChannelHeaderGeometry.subscribersWidth(width,inset,desired);
    int title=ProfileV2ChannelHeaderGeometry.titleWidth(width,inset,gap,count);
    if(count<0||title<0||count>width/2||count>desired)throw new AssertionError("bounds");
    for(boolean rtl:new boolean[]{false,true}){
      int tl=ProfileV2ChannelHeaderGeometry.titleLeft(width,inset,title,rtl);
      int cl=ProfileV2ChannelHeaderGeometry.subscribersLeft(width,inset,count,rtl);
      if(tl<0||cl<0||tl+title>width||cl+count>width)throw new AssertionError("outside");
      if(count>0&&title>0){
        if(rtl?cl+count+gap>tl:tl+title+gap>cl)throw new AssertionError("overlap");
      }
      if(width>=2*inset){if(rtl?cl!=inset:cl+count!=width-inset)throw new AssertionError("trailing");}
      n++;
    }
   }
  System.out.println(n+" actual personal-channel header placement/RTL/bounds cases passed");
 }
}
'''
with tempfile.TemporaryDirectory() as td:
    f=Path(td)/'Check.java';f.write_text(java)
    subprocess.run([os.environ.get('JAVAC','javac'),'-d',td,str(cells/'ProfileV2ChannelHeaderGeometry.java'),str(f)],check=True)
    subprocess.run(['java','-cp',td,'org.telegram.ui.Cells.Check'],check=True)
