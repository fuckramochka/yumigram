#!/usr/bin/env python3
"""Extracted actual note-measure branch: retained native layout and footer."""
from pathlib import Path
import os
import tempfile
import subprocess
root=Path(__file__).resolve().parents[2]
ui=root/"TMessagesProj/src/main/java/org/telegram/ui"
src=(ui/"Cells/TextDetailCell.java").read_text()
profile=(ui/"ProfileActivity.java").read_text()
assert "if (profileV2Note) textParams.height = LayoutHelper.WRAP_CONTENT;" in src
assert "if (profileV2NotePreview && (y < 0 || y >= getHeight())) return null;" in src
assert "if (!profileV2Layout || !profileV2SecondaryLine)" in src
assert "showMoreTextView.setOnClickListener" in src and "if (!profileV2NotePreview) return;" in src
assert "if (profileV2NoteExpandAction != null) profileV2NoteExpandAction.run();" in src
recycler=(ui/"Components/RecyclerListView.java").read_text()
assert "if (child.isClickable())" in recycler
assert "setProfileV2NoteMoreVisible(profileV2NotePreview);" in src
assert src.count("setProfileV2NoteMoreVisible(false);")>=5
mi=src.index("    private void setProfileV2NoteMoreVisible(boolean visible)")
mj=src.index("\n    private void clearProfileV2Note",mi)
visibility_helper=src[mi:mj]
assert "detailCell.setProfileV2Note(text, getString(R.string.ProfileNotes)," in profile
assert "profileV2ExpandedNote.get() == note" in profile
assert "current.note == note" in profile
assert "profileV2ExpandedNote = new java.lang.ref.WeakReference<>(note);" in profile
assert "invalidateProfileV2RowMeasurements();" in profile
assert profile.count("editNotes(view, position);")>=2
assert "MessageObject.formatTextWithEntities(MessageObject.removeLinks(note))" in profile
assert "AndroidUtilities.addLinksSafe((SpannableStringBuilder) text, Linkify.WEB_URLS, false, false);" in profile
i=src.index("        if (profileV2Note) {\n            final Layout noteLayout")
j=src.index("        if (hasExtra) {",i)
branch=src[i:j]
harness='''
package org.telegram.ui.Cells;
final class NotePreviewCheck {
 static final int VISIBLE=0,GONE=8;
 record Layout(int count,int linePx){
   int getLineCount(){return count;} int getLineBottom(int line){return linePx*(line+1);}
 }
 static class FrameLayout {static class LayoutParams {int height=-2,topMargin;}}
 class Text {
   Layout layout;
   boolean clickable;
   int scroll,visibility,top,bottom;
   FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams();
   Layout getLayout(){return layout;}
   int getCompoundPaddingTop(){return top;} int getCompoundPaddingBottom(){return bottom;}
   int getScrollY(){return scroll;}
   void scrollTo(int x,int y){scroll=y;}
   Object getLayoutParams(){return lp;}
   void setVisibility(int state){visibility=state;}
   void setClickable(boolean state){clickable=state;}
 }
 boolean profileV2Note,profileV2NoteExpanded,profileV2NotePreview;
 Text textView=new Text(),showMoreTextView=new Text();
 float density=1f;
 int dp(float size){return (int)Math.ceil(density*size);}
 int measure(int bodyHeight, FrameLayout.LayoutParams textParams){BRANCH return bodyHeight;}
 HELPER
 static void require(boolean pass){if(!pass)throw new AssertionError();}
 public static void main(String[] args){
  int checks=0;
  for(float density:new float[]{.75f,1,1.25f,1.5f,2,2.625f,3,4})
    for(int lines=0;lines<=30;lines++)
      for(boolean expanded:new boolean[]{false,true})
        for(boolean enabled:new boolean[]{false,true}) {
          NotePreviewCheck n=new NotePreviewCheck();
          n.density=density;n.profileV2Note=enabled;n.profileV2NoteExpanded=expanded;
          final int px=n.dp(20);
          n.textView.layout=new Layout(lines,px);
          n.textView.scroll=2;
          FrameLayout.LayoutParams t=new FrameLayout.LayoutParams();t.topMargin=n.dp(37);
          int fullHeight=lines*px;
          int result=n.measure(fullHeight,t);
          boolean preview=enabled&&!expanded&&lines>4;
          require(n.profileV2NotePreview==preview);
          if(preview){
           require(t.height==3*px);
           require(n.textView.layout.count==lines);
           require(n.textView.scroll==0);
           require(n.showMoreTextView.visibility==VISIBLE);
           require(n.showMoreTextView.clickable);
           require(n.showMoreTextView.lp.topMargin==t.topMargin+t.height+n.dp(2));
           require(result==t.height+n.dp(2)+n.dp(28));
           require(result<fullHeight);
          }else{
           require(t.height==-2);require(result==fullHeight);
           if(enabled){require(n.showMoreTextView.visibility==GONE);require(!n.showMoreTextView.clickable);}
          }
          // A stale footer's rectangle can remain unchanged after hiding.
          // RecyclerListView probes its clickable flag, not its visibility.
          n.setProfileV2NoteMoreVisible(true);
          require(n.showMoreTextView.clickable);
          n.setProfileV2NoteMoreVisible(false);
          require(n.showMoreTextView.visibility==GONE && !n.showMoreTextView.clickable);
          checks++;
        }
  System.out.println(checks+" note-only preview/expanded/legacy layout cases passed");
 }
}
'''.replace("BRANCH",branch).replace("HELPER",visibility_helper)
with tempfile.TemporaryDirectory() as tmp:
 path=Path(tmp)/"NotePreviewCheck.java";path.write_text(harness)
 subprocess.run([os.environ.get("JAVAC","javac"),"-d",tmp,
   str(ui/"Cells/ProfileBioCellLayout.java"),str(path)],check=True)
 subprocess.run(["java","-cp",tmp,"org.telegram.ui.Cells.NotePreviewCheck"],check=True)
