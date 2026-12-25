#!/usr/bin/env python3
"""Actual shared image/GIF panel wiring + visibility/count animator methods.
Fake UI/AnimatorSet and synthetic selection counts; no Android, media, sends or user data."""
from pathlib import Path
import subprocess, tempfile, sys
root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[2]
rel=Path("TMessagesProj/src/main/java/org/telegram/ui")
p="PhotoPickerActivity.java"
q="PhotoPickerSearchActivity.java"
s=(root/rel/p).read_text()
outer=(root/rel/q).read_text()
def block(src, sig):
    a=src.index(sig);b=src.index("{",a)+1;d=1
    while d:d+=(src[b]=="{")-(src[b]=="}");b+=1
    return src[a:b]
show=block(s,"private boolean showCommentTextView(boolean show, boolean animated)")
count=block(s,"public void updatePhotosButton(int animated)")
wiring=block(s,"public void setLayoutViews(")
a=outer.index("gifsSearch.setLayoutViews(")
outer_call=outer[a:outer.index(";",a)+1]
assert "imagesSearch = new PhotoPickerActivity(0, null, selectedPhotos, selectedPhotosOrder," in outer
assert "gifsSearch = new PhotoPickerActivity(1, null, selectedPhotos, selectedPhotosOrder," in outer
assert outer.count("gifsSearch.setLayoutViews(")==1

if len(sys.argv)>2:
    base=Path(sys.argv[2]).resolve()/rel
    old=s.replace("    private PhotoPickerActivity sharedLayoutOwner;\n","",1).replace(
        wiring,
        """public void setLayoutViews(FrameLayout f2, FrameLayout button, View count, View s, EditTextEmoji emoji) {
        frameLayout2 = f2;
        writeButtonContainer = button;
        commentTextView = emoji;
        selectedCountView = count;
        shadow = s;
        needsBottomLayout = false;
    }""",1).replace(
        """        // The image and GIF tabs share one panel; its visibility animation must have one owner.
        if (sharedLayoutOwner != null) {
            return sharedLayoutOwner.showCommentTextView(show, animated);
        }
""","",1)
    assert old==(base/p).read_text(),"unrelated picker behavior changed"
    assert outer.replace(outer_call,"gifsSearch.setLayoutViews(imagesSearch.frameLayout2, imagesSearch.writeButtonContainer, imagesSearch.selectedCountView, imagesSearch.shadow, imagesSearch.commentTextView );",1)==(base/q).read_text(),"other outer behavior changed"

java=r"""
import java.util.*;
class PickerSharedPanelFixture {
    static int checks,scenarios;
    static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
    static class View{
        static final int VISIBLE=0,INVISIBLE=4;
        static final int SCALE_X=1,SCALE_Y=2,ALPHA=3,TRANSLATION_Y=4;
        int visibility=INVISIBLE,invalidates;
        float scaleX=.2f,scaleY=.2f,alpha=0,translationY=48,pivotX,pivotY;
        Object tag;
        void setVisibility(int i){visibility=i;}
        Object getTag(){return tag;}
        void setTag(Object o){tag=o;}
        void setScaleX(float f){scaleX=f;}
        void setScaleY(float f){scaleY=f;}
        void setAlpha(float f){alpha=f;}
        void setTranslationY(float f){translationY=f;}
        void setPivotX(float f){pivotX=f;}
        void setPivotY(float f){pivotY=f;}
        void invalidate(){invalidates++;}
        void apply(int prop,float f){switch(prop){case SCALE_X:setScaleX(f);break;case SCALE_Y:setScaleY(f);break;case ALPHA:setAlpha(f);break;case TRANSLATION_Y:setTranslationY(f);break;}}
    }
    static class FrameLayout extends View{}
    static class EditText extends View{boolean focused;boolean isFocused(){return focused;}}
    static class EditTextEmoji{
        final EditText edit=new EditText();
        int popups;
        EditText getEditText(){return edit;}
        void hidePopup(boolean b){ok(b,"native popup hide");popups++;}
    }
    static class AndroidUtilities{
        static int keyboardHides;
        static int dp(int x){return x;}
        static void hideKeyboard(EditText edit){keyboardHides++;}
    }
    static class Animator{}
    static class AnimatorListenerAdapter{
        public void onAnimationEnd(Animator a){}
        public void onAnimationCancel(Animator a){}
    }
    static class ObjectAnimator extends Animator{
        final View target;final int prop;final float val;
        ObjectAnimator(View v,int p,float f){target=v;prop=p;val=f;}
        static Animator ofFloat(View v,int p,float... vals){return new ObjectAnimator(v,p,vals[vals.length-1]);}
        void apply(){target.apply(prop,val);}
    }
    static class DecelerateInterpolator{}
    static class OvershootInterpolator{}
    static class AnimatorSet extends Animator{
        static final ArrayList<AnimatorSet> all=new ArrayList<>();
        ArrayList<Animator> animators=new ArrayList<>();
        AnimatorListenerAdapter listener;
        Object interpolator;
        long duration;
        boolean canceled,started,ended;
        int cancels;
        AnimatorSet(){all.add(this);}
        void playTogether(ArrayList<Animator> a){animators.addAll(a);}
        void playTogether(Animator... a){animators.addAll(Arrays.asList(a));}
        void setInterpolator(Object i){interpolator=i;}
        void setDuration(long d){duration=d;}
        void addListener(AnimatorListenerAdapter a){listener=a;}
        void start(){started=true;}
        void cancel(){
            cancels++;canceled=true;
            if(listener!=null){listener.onAnimationCancel(this);listener.onAnimationEnd(this);}
        }
        void end(){
            ended=true;
            if(!canceled){for(Animator a:animators)((ObjectAnimator)a).apply();}
            // A previously queued end callback can arrive after cancellation; owner must reject.
            if(listener!=null)listener.onAnimationEnd(this);
        }
        static AnimatorSet latest(){return all.get(all.size()-1);}
    }
    static class PhotoPickerActivity{
        FrameLayout frameLayout2=new FrameLayout(),writeButtonContainer=new FrameLayout();
        EditTextEmoji commentTextView=new EditTextEmoji();
        View selectedCountView=new View(),shadow=new View();
        HashMap<Object,Object> selectedPhotos;
        boolean needsBottomLayout=true;
        AnimatorSet animatorSet;
        PhotoPickerActivity sharedLayoutOwner;
        PhotoPickerActivity(HashMap<Object,Object> selection){selectedPhotos=selection;}
WIRE
SHOW
COUNT
    }
    static class Pair{
        final HashMap<Object,Object> selected=new HashMap<>();
        final PhotoPickerActivity imagesSearch=new PhotoPickerActivity(selected),gifsSearch=new PhotoPickerActivity(selected);
        Pair(){OUTER
            ok(imagesSearch.frameLayout2==gifsSearch.frameLayout2&&imagesSearch.writeButtonContainer==gifsSearch.writeButtonContainer&&imagesSearch.selectedCountView==gifsSearch.selectedCountView&&imagesSearch.shadow==gifsSearch.shadow&&imagesSearch.commentTextView==gifsSearch.commentTextView&&!gifsSearch.needsBottomLayout,"actual outer shared panel wiring");
        }
        PhotoPickerActivity child(boolean gif){return gif?gifsSearch:imagesSearch;}
    }
    static void reset(){AnimatorSet.all.clear();AndroidUtilities.keyboardHides=0;}
    static void visible(PhotoPickerActivity p,boolean show){
        ok(p.frameLayout2.visibility==(show?View.VISIBLE:View.INVISIBLE)&&p.writeButtonContainer.visibility==(show?View.VISIBLE:View.INVISIBLE),"shared write/caption visibility must match selection");
        ok((p.frameLayout2.getTag()!=null)==show,"native panel tag");
        ok(p.writeButtonContainer.alpha==(show?1f:0f)&&p.selectedCountView.alpha==(show?1f:0f),"native alpha");
        ok(p.writeButtonContainer.scaleX==(show?1f:.2f)&&p.selectedCountView.scaleY==(show?1f:.2f),"native scale");
        ok(p.frameLayout2.translationY==(show?0:48)&&p.shadow.translationY==(show?0:48),"native translation");
    }
    static void terminal(AnimatorSet a){
        ok(a.duration==180&&a.interpolator instanceof DecelerateInterpolator,"unchanged 180ms native panel curve");
    }
    static void hideThenShow(boolean firstGif,boolean secondGif,boolean animated,boolean obsoleteAfterNew){
        scenarios++;reset();
        var pair=new Pair();
        var first=pair.child(firstGif);var second=pair.child(secondGif);var panel=pair.imagesSearch;
        pair.selected.put("old",new Object());first.updatePhotosButton(0);visible(panel,true);
        pair.selected.clear();first.updatePhotosButton(2);var old=AnimatorSet.latest();terminal(old);
        pair.selected.put("new",new Object());second.updatePhotosButton(animated?1:0);
        var current=animated?AnimatorSet.latest():null;
        if(obsoleteAfterNew&&current!=null)current.end();
        old.end(); // exact baseline old tab completion hides currently selected panel
        if(!obsoleteAfterNew&&current!=null)current.end();
        visible(panel,true);
        ok(old.cancels==1,"opposite tab must cancel same visibility animation exactly once");
        ok(pair.selected.size()==1&&pair.selected.containsKey("new"),"selection only synthetic count, unchanged by animation");
        ok(panel.commentTextView.popups==3,"native popup calls preserved");
        if(current!=null)terminal(current);
    }
    static void showThenHide(boolean firstGif,boolean secondGif,boolean animated,boolean obsoleteAfterNew){
        scenarios++;reset();var pair=new Pair();var first=pair.child(firstGif);var second=pair.child(secondGif);var panel=pair.imagesSearch;
        pair.selected.put("row",new Object());first.updatePhotosButton(1);var old=AnimatorSet.latest();terminal(old);
        pair.selected.clear();second.updatePhotosButton(animated?2:0);var current=animated?AnimatorSet.latest():null;
        if(obsoleteAfterNew&&current!=null)current.end();
        old.end();if(!obsoleteAfterNew&&current!=null)current.end();
        visible(panel,false);ok(old.cancels==1,"reverse panel cancels prior same visibility animation");
        if(current!=null)terminal(current);
    }
    static void standaloneAndCount(){
        scenarios++;reset();
        var a=new PhotoPickerActivity(new HashMap<>());var b=new PhotoPickerActivity(new HashMap<>());
        a.selectedPhotos.put("a",new Object());a.updatePhotosButton(1);var animA=AnimatorSet.latest();
        b.selectedPhotos.put("b",new Object());b.updatePhotosButton(1);var animB=AnimatorSet.latest();
        ok(animA!=animB&&animA.cancels==0&&animB.cancels==0,"independent standalone panels");
        animA.end();animB.end();visible(a,true);visible(b,true);
        a.selectedPhotos.put("second",new Object());a.updatePhotosButton(1);var bounce=AnimatorSet.latest();
        ok(bounce.interpolator instanceof OvershootInterpolator&&bounce.duration==180&&a.selectedCountView.pivotX==21&&a.selectedCountView.pivotY==12,"native count bounce remains separate");
        bounce.end();
        var pair=new Pair();pair.selected.put("a",new Object());pair.imagesSearch.updatePhotosButton(0);
        pair.selected.put("b",new Object());pair.gifsSearch.updatePhotosButton(1);bounce=AnimatorSet.latest();
        ok(bounce.interpolator instanceof OvershootInterpolator&&bounce.duration==180&&pair.imagesSearch.selectedCountView.pivotX==21,"GIF count bounce remains native");
        bounce.end();visible(pair.imagesSearch,true);
    }
    public static void main(String[]args){
        hideThenShow(false,true,true,false); // exact baseline red: stale image hide completion
        for(boolean first:new boolean[]{false,true})for(boolean second:new boolean[]{false,true})
        for(boolean animated:new boolean[]{false,true})for(boolean late:new boolean[]{false,true}){
            hideThenShow(first,second,animated,late);showThenHide(first,second,animated,late);
        }
        standaloneAndCount();
        System.out.println("PASS "+scenarios+" shared/standalone panel scenarios, "+checks+" actual native visibility/count animation assertions");
    }
}
"""
java=java.replace("WIRE",wiring).replace("SHOW",show).replace("COUNT",count).replace("OUTER",outer_call)
with tempfile.TemporaryDirectory() as tmp:
    f=Path(tmp,"PickerSharedPanelFixture.java");f.write_text(java)
    subprocess.run(["java",str(f)],check=True)
