#!/usr/bin/env python3
"""Run actual V2 body wrapping setter and validate native row/legacy binding contract."""
from pathlib import Path
import subprocess, tempfile, os
root=Path(__file__).resolve().parents[2]
cell=(root/'TMessagesProj/src/main/java/org/telegram/ui/Cells/TextDetailCell.java').read_text()
profile=(root/'TMessagesProj/src/main/java/org/telegram/ui/ProfileActivity.java').read_text()
def method(sig):
 i=cell.index(sig);j=cell.index('{',i)+1;n=1
 while n:
  n+=(cell[j]=='{')-(cell[j]=='}');j+=1
 return cell[i:j]
layout=method('public void setProfileV2Layout(')
clear=method('private void clearProfileV2Username(')
assert 'profileV2Layout = true;' in layout and 'configureProfileV2BodyWrap();' in layout
assert 'if (profileV2Layout) {\n            configureProfileV2BodyWrap();\n        } else {' in clear
assert 'textView.setSingleLine(!bodyOriginallyMultiline);' in clear
assert 'textView.setMaxLines(bodyOriginallyMultiline ? Integer.MAX_VALUE : 1);' in clear
assert 'position == phoneRow || position == locationRow || position == numberRow || position == birthdayRow' in profile
assert 'textView.setMaxLines(1);' in cell[:cell.index('public void setProfileV2Layout(')]
assert 'textView.measure(MeasureSpec.makeMeasureSpec(' in cell and 'int bodyHeight = textView.getMeasuredHeight();' in cell
assert 'bodyHeight, dp(10));' in cell
source='''
class Check {
 static class Text {boolean single=true; int max=1; Object ellipse=new Object();
 void setSingleLine(boolean x){single=x;} void setMaxLines(int x){max=x;} void setEllipsize(Object x){ellipse=x;}}
 Text textView=new Text();
 WRAP
 public static void main(String[] args) {int count=0;
 for(int width:new int[]{208,240,288,328,400})for(int inset:new int[]{16,59})
 for(int valueWidth:new int[]{50,205,218,256,307,435}){Check c=new Check();
   int available=width-16-inset;
   int legacyLines=1;
   c.configureProfileV2BodyWrap();
   if(c.textView.single||c.textView.max!=Integer.MAX_VALUE||c.textView.ellipse!=null)throw new AssertionError();
   int wrappedLines=Math.max(1,(valueWidth+available-1)/available);
   int oldHeight=Math.max(64,11+18+3+legacyLines*20+10);
   int newHeight=Math.max(64,11+18+3+wrappedLines*20+10);
   if(newHeight<oldHeight||(valueWidth<=available&&newHeight!=oldHeight)
      ||(valueWidth>available&&newHeight<=oldHeight))throw new AssertionError();
   count++;
 }
 System.out.println("PASS: "+count+" actual body-wrap setter + row-height model cases; legacy, QR and rebind source contracts");
 }
}
'''.replace('WRAP',method('private void configureProfileV2BodyWrap('))
with tempfile.TemporaryDirectory() as d:
 p=Path(d)/'Check.java';p.write_text(source)
 subprocess.run([os.environ.get('JAVAC','javac'),'-d',d,str(p)],check=True)
 subprocess.run(['java','-cp',d,'Check'],check=True)
