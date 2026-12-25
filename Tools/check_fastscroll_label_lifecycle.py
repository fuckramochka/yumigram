#!/usr/bin/env python3
"""Actual FastScroll label binding and native Gallery/Contacts label lookup.
Synthetic dates/section data, stub layouts and position APIs. No media/user data.
"""
from pathlib import Path
import subprocess
import sys
import tempfile

root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[1]
relative=Path('TMessagesProj/src/main/java/org/telegram/ui')
candidate=(Path(sys.argv[2]) if len(sys.argv)>2 else root/relative/'Components/RecyclerListView.java').read_text()
g=(root/relative/'Stories/recorder/GalleryListView.java').read_text()
c=(root/relative/'Adapters/ContactsAdapter.java').read_text()
def method(t,a,start=0):
    i=t.index(a,start);e=t.index('{',i)+1;d=1
    while d:
        d+=(t[e]=='{')-(t[e]=='}');e+=1
    return t[i:e]
actual=method(candidate,'private void getCurrentLetter(boolean updatePosition)')
reset='''                            currentLetter = null;
                            if (type == DATE_TYPE) {
                                // A draft/header row has no date label. A later label is a
                                // fresh appearance, not a continuation of the hidden transition.
                                replaceLayoutProgress = 1f;
                                outLetterLayout = inLetterLayout = stableLetterLayout = null;
                            }
'''
assert actual.count(reset)==candidate.count(reset)==1
baseline=candidate.replace(reset,'')
if len(sys.argv)>3:
    assert baseline==Path(sys.argv[3]).read_text(),'outside null-label lifecycle edits'
old=method(baseline,'private void getCurrentLetter(boolean updatePosition)').replace('getCurrentLetter(boolean','getCurrentLetterLegacy(boolean',1)
gallery_letter=method(g,'public String getLetter(int position)')
gallery_count=method(g,'public int getTotalItemsCount()',g.index('public String getLetter(int position)'))
gallery_pos=method(g,'public void getPositionForScrollProgress(RecyclerListView listView, float progress, int[] position)')
contact_letter=method(c,'public String getLetter(int position)')
contact_pos=method(c,'public void getPositionForScrollProgress(RecyclerListView listView, float progress, int[] position)')
layout_fallback='StaticLayout layoutToDraw = letterLayout != null ? letterLayout : oldLetterLayout;'
assert candidate.count(layout_fallback)==1
assert 'replaceLayoutStartTime = SystemClock.elapsedRealtime();' in actual  # O2
assert 'updateFloatingDateProgress();' in candidate  # O5

java=r'''
import java.util.*;
class LabelLifecycle {
 static int checks, layouts;
 static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
 static class SystemClock{static long elapsedRealtime(){return 1000;}}
 static class AndroidUtilities{
   static class Size{int y=200;}static Size displaySize=new Size();
   static int dp(int n){return n;}static int lerp(int a,int b,float f){return (int)(a+(b-a)*f);}
 }
 static class Build{static class VERSION{static int SDK_INT=30;}}
 static class MediaController{static class PhotoEntry{long dateTaken;PhotoEntry(long t){dateTaken=t;}}}
 static class StoryEntry{long draftDate;}
 static class LocaleController{
   static String formatYearMont(long date,boolean value){
     switch((int)date){case 1:return "Jan 2026";case 2:return "Feb 2026";case 3:return "Mar 2025";default:throw new AssertionError();}
   }
 }
 static class TextPaint{float measureText(CharSequence s){return s.length()*7;}}
 static class Layout{enum Alignment{ALIGN_NORMAL}}
 static class StaticLayout{
   CharSequence value;int width;
   StaticLayout(CharSequence v,TextPaint p,int w,Layout.Alignment a,float l,float s,boolean b){value=v;width=w;layouts++;}
   CharSequence getText(){return value;}int getWidth(){return width;}
   int getLineCount(){return 1;}float getLineWidth(int i){return value.length()*7;}float getLineLeft(int i){return 0;}int getHeight(){return 20;}
 }
 static class SpannableStringBuilder implements CharSequence{
   String s;SpannableStringBuilder(String s){this.s=s;}public int length(){return s.length();}public char charAt(int i){return s.charAt(i);}
   public CharSequence subSequence(int a,int b){return s.subSequence(a,b);}public String toString(){return s;}void setSpan(Object obj,int a,int b,int flags){}
 }
 static class EmptyStubSpan{}
 static class Adapter{}
 static abstract class FastScrollAdapter extends Adapter {
   abstract String getLetter(int position);
   abstract void getPositionForScrollProgress(RecyclerListView r,float p,int[] pos);
 }
 static class LayoutManager{}
 static class LinearLayoutManager extends LayoutManager{
   static final int VERTICAL=1;
   int calls,lastPosition,lastOffset;
   int getOrientation(){return VERTICAL;}int getSpanCount(){return 3;}
   void scrollToPositionWithOffset(int p,int o){calls++;lastPosition=p;lastOffset=o;}
 }
 static class RecyclerListView{
   final LinearLayoutManager layoutManager=new LinearLayoutManager();
   FastScrollAdapter adapter;
   LayoutManager getLayoutManager(){return layoutManager;}
   Adapter getAdapter(){return adapter;}
   int getWidth(){return 300;}int getPaddingLeft(){return 0;}int getPaddingRight(){return 0;}int getPaddingTop(){return 0;}int getPaddingBottom(){return 0;}
   int sectionOffset;
   class FastScroll{
     static final int LETTER_TYPE=0,DATE_TYPE=1;
     final TextPaint letterPaint=new TextPaint();
     final int[] positionWithOffset=new int[2];
     boolean isRtl,fromTop;
     String currentLetter;
     StaticLayout letterLayout,oldLetterLayout,outLetterLayout,inLetterLayout,stableLetterLayout;
     float progress,lastLetterY,fromWidth,textX,textY,replaceLayoutProgress=1f;
     long replaceLayoutStartTime;
     int type=DATE_TYPE;
     boolean legacy;
     float getProgress(){return progress;}
     ACTUAL
     BASELINE
     StaticLayout visibleLetter(){FALLBACK return layoutToDraw;}
     void update(float p,boolean move){
       progress=p;
       int before=layoutManager.calls;
       if(legacy)getCurrentLetterLegacy(move);else getCurrentLetter(move);
       ok(layoutManager.calls==before+(move?1:0),"native gesture scroll route");
       if(move)ok(layoutManager.lastPosition==positionWithOffset[0]&&layoutManager.lastOffset==-positionWithOffset[1]+sectionOffset,"native target/offset unchanged");
     }
   }
 }
 static class Gallery extends FastScrollAdapter{
   final LinearLayoutManager layoutManager=new LinearLayoutManager();
   final float ASPECT_RATIO=1f;
   boolean containsDraftFolder=true,containsDrafts=false;
   List<MediaController.PhotoEntry> photos=new ArrayList<>();
   List<StoryEntry> drafts=new ArrayList<>();
   GALLERY_LETTER
   GALLERY_COUNT
   GALLERY_POS
 }
 static class ContactsController{
   static final ContactsController instance=new ContactsController();
   static ContactsController getInstance(int a){return instance;}
   ArrayList<String> sortedUsersSectionsArray=new ArrayList<>(List.of("A","B"));
   ArrayList<String> sortedUsersMutualSectionsArray=new ArrayList<>(List.of("A","B"));
 }
 static class Contacts extends FastScrollAdapter{
   static final int SORT_TYPE_BY_TIME=7;
   int sortType,onlyUsers=1,currentAccount;
   boolean includeSearch=true,isEmpty,isAdmin;
   int getItemCount(){return 10;}
   int getSectionForPosition(int i){return i<4?0:1;}
   CONTACT_LETTER
   CONTACT_POS
 }
 static void setGallery(RecyclerListView r){
   Gallery a=new Gallery();for(int i=0;i<45;i++)a.photos.add(new MediaController.PhotoEntry(i<20?1:i<35?2:3));r.adapter=a;
 }
 static void checkDate(RecyclerListView.FastScroll f,String label){
   ok(label.equals(f.currentLetter)&&f.letterLayout!=null&&label.contentEquals(f.letterLayout.getText()),"correct visible date "+label);
 }
 static void checkNoDateTransition(RecyclerListView.FastScroll f){
   ok(f.replaceLayoutProgress==1f&&f.outLetterLayout==null&&f.inLetterLayout==null&&f.stableLetterLayout==null,"date replacement state cleared");
 }
 static void candidateGallery(boolean drag){
   RecyclerListView r=new RecyclerListView();setGallery(r);RecyclerListView.FastScroll f=r.new FastScroll();
   f.update(.15f,drag);checkDate(f,"Jan 2026");
   StaticLayout first=f.letterLayout;int p=f.positionWithOffset[0];int oldLayouts=layouts;
   f.update(.15f,drag);ok(f.letterLayout==first&&layouts==oldLayouts,"repeated valid label keeps layout");
   f.update(0,drag);ok(f.positionWithOffset[0]==2&&f.letterLayout==null&&f.currentLetter==null,"draft row null clears label key");
   checkNoDateTransition(f);ok(f.oldLetterLayout==first,"old layout retained for existing fallback");
   f.update(.15f,drag);checkDate(f,"Jan 2026");
   ok(f.positionWithOffset[0]==p&&f.letterLayout!=first,"same-month return rebuilds visible layout");
   checkNoDateTransition(f);
   f.update(.55f,drag);checkDate(f,"Feb 2026");
   ok(f.replaceLayoutProgress==0&&f.stableLetterLayout!=null&&f.inLetterLayout!=null&&f.fromTop,"native same-year date tween retained");
   f.update(0,drag);checkNoDateTransition(f);
   f.update(.55f,drag);checkDate(f,"Feb 2026");checkNoDateTransition(f);
   f.update(.9f,drag);checkDate(f,"Mar 2025");
   ok(f.replaceLayoutProgress==0&&f.stableLetterLayout==null&&f.inLetterLayout!=null,"different-year tween retained");
   f.update(0,drag);checkNoDateTransition(f);
   f.update(.15f,drag);checkDate(f,"Jan 2026");checkNoDateTransition(f);
   f.update(.55f,drag);checkDate(f,"Feb 2026");
   f.update(0,drag);checkNoDateTransition(f);
   f.update(0,drag);checkNoDateTransition(f);
   f.update(.15f,drag);checkDate(f,"Jan 2026");checkNoDateTransition(f);
 }
 static void contacts(boolean drag){
   RecyclerListView r=new RecyclerListView();Contacts contacts=new Contacts();r.adapter=contacts;
   RecyclerListView.FastScroll f=r.new FastScroll();f.type=f.LETTER_TYPE;
   f.update(.2f,drag);ok("A".equals(f.currentLetter)&&f.letterLayout!=null,"native contacts section A");
   StaticLayout original=f.letterLayout;
   // Verify null lifecycle only resets DATE_TYPE transition fields.
   f.replaceLayoutProgress=.4f;f.outLetterLayout=original;f.inLetterLayout=original;f.stableLetterLayout=original;
   f.update(0,drag);
   ok(f.positionWithOffset[0]==0&&f.currentLetter==null&&f.letterLayout==null&&f.visibleLetter()==original,"header null retains old letter bubble fallback");
   ok(f.replaceLayoutProgress==.4f&&f.outLetterLayout==original&&f.inLetterLayout==original&&f.stableLetterLayout==original,"letter mode date state untouched");
   f.update(0,drag);ok(f.visibleLetter()==original,"repeated null retains fade-out old letter");
   f.update(.2f,drag);ok("A".equals(f.currentLetter)&&f.letterLayout!=null&&f.letterLayout!=original&&f.oldLetterLayout==null,"same contact letter reappears");
   f.update(.8f,drag);ok("B".equals(f.currentLetter),"different contact section normal");
   contacts.isEmpty=true;f.update(.8f,drag);ok(f.currentLetter==null&&f.letterLayout==null,"empty contacts null");
   contacts.isEmpty=false;f.update(.8f,drag);ok("B".equals(f.currentLetter)&&f.letterLayout!=null,"empty contacts return same B");
   contacts.sortType=contacts.SORT_TYPE_BY_TIME;f.update(.8f,drag);ok(f.currentLetter==null,"sort route null");
   contacts.sortType=0;f.update(.8f,drag);ok("B".equals(f.currentLetter)&&f.letterLayout!=null,"sort route restores B");
 }
 static void legacyProof(boolean drag){
   RecyclerListView r=new RecyclerListView();setGallery(r);RecyclerListView.FastScroll f=r.new FastScroll();f.legacy=true;
   f.update(.15f,drag);checkDate(f,"Jan 2026");
   f.update(0,drag);f.update(.15f,drag);
   ok(f.letterLayout==null&&"Jan 2026".equals(f.currentLetter),"old same-month blank regression reproduced");
   f.currentLetter=null;f.update(.15f,drag);
   f.update(.55f,drag);checkDate(f,"Feb 2026");
   f.update(0,drag);f.update(.15f,drag);checkDate(f,"Jan 2026");
   ok(f.replaceLayoutProgress==0f&&f.inLetterLayout!=null&&"Feb 2026".contentEquals(f.inLetterLayout.getText()),"old wrong stale incoming date reproduced");
   RecyclerListView x=new RecyclerListView();x.adapter=new Contacts();
   RecyclerListView.FastScroll a=x.new FastScroll();a.legacy=true;a.type=a.LETTER_TYPE;
   a.update(.2f,drag);a.update(0,drag);a.update(.2f,drag);
   ok(a.letterLayout==null&&"A".equals(a.currentLetter),"old same contact letter blank reproduced");
 }
 public static void main(String[] args){
   for(boolean drag:new boolean[]{false,true}){
     legacyProof(drag);candidateGallery(drag);contacts(drag);
   }
   java.lang.System.out.println("PASS "+checks+" actual FastScroll/Gallery/Contacts label lifecycle and native drag/scroll checks");
 }
}
'''
for key,val in [('ACTUAL',actual),('BASELINE',old),('FALLBACK',layout_fallback),('GALLERY_LETTER',gallery_letter),('GALLERY_COUNT',gallery_count),('GALLERY_POS',gallery_pos),('CONTACT_LETTER',contact_letter),('CONTACT_POS',contact_pos)]:
    java=java.replace(key,val)
with tempfile.TemporaryDirectory() as temp:
    f=Path(temp)/'LabelLifecycle.java';f.write_text(java)
    subprocess.run(['java',str(f)],check=True)
