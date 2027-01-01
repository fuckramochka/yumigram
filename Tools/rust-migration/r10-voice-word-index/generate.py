"""Extract exact old/current voice-dust owner lookup and ordering proof."""
from pathlib import Path
import sys
src=Path(sys.argv[1]).read_text();cur=Path(sys.argv[2]).read_text();out=Path(sys.argv[3]);out.mkdir(exist_ok=True,parents=True)
def method(text,sig):
    a=text.index(sig);b=text.index("{",a)+1;depth=1
    while depth:
        depth+=(text[b]=="{")-(text[b]=="}");b+=1
    return text[a:b]
old_word=method(src,"private TmWord wordAt(")
new_index=method(cur,"private VoiceDustWordIndex dustWordIndex(")
old_add=method(src,"private void tmPlaceNew(")
a=old_add.index("                    TmWord w = null;");b=old_add.index("                    if (w == null) continue;",a)
old_added=old_add[a:b]
old_sort=method(src,"private int rbSample(")
a=old_sort.index("        final float[] fs = s;");b=old_sort.index("        if (old) rbOldS",a)
sort=old_sort[a:b]
(out/"VoiceSortLegacy.java").write_text("package org.telegram.ui.VoiceLive;final class VoiceSortLegacy {static void sort(float[] s,int n){\n"+sort+"\n}}")
# All random call sites and exact particle motion payload formulas retained.
for sig in ("private boolean tmBegin(", "private void tmPlaceNew(", "private int rbSample("):
    a=method(src,sig);b=method(cur,sig)
    assert a.count("rbDust.rand()") == b.count("rbDust.rand()")
    for line in a.splitlines():
        if "rbDust.rand()" in line or "tmAddS[tmAddN" in line or "rbDust.spawn(" in line:
            assert line in b, line
assert "VoiceDustTripletSort.sort(tmAddS, tmAddN, BuildConfig.YUMI_CORE_QA_EXPERIMENT)" in cur
assert "VoiceDustTripletSort.sort(s, n, BuildConfig.YUMI_CORE_QA_EXPERIMENT)" in cur
assert "words.find(x, y)" in method(cur,"private boolean tmBegin(")
assert "words.find(x, y)" in method(cur,"private void tmPlaceNew(")
(out/"VoiceWordOwnerAudit.java").write_text(r'''
package org.telegram.ui.VoiceLive;
import java.util.*;
public final class VoiceWordOwnerAudit {
    static final class TmWord { boolean cut,added; float ox,oTop,oBot,nx; int nst; }
    static final class Layout {
        int calls;
        int getLineForOffset(int nst){calls++;return nst;}
        int getLineTop(int line){return line*22;}
        int getLineBottom(int line){return line*22+22;}
    }
    final Layout layout=new Layout();
    final ArrayList<TmWord> tmWords=new ArrayList<>();
    int dp(int value){return value*2;}
    OLD_WORD
    NEW_INDEX
    TmWord oldAdded(float x,float y){
        OLD_ADDED
        return w;
    }
    public static void main(String[]args){
        long checks=0;Random r=new Random(101);
        for(int n:new int[]{0,1,10,100,400})for(int turn=0;turn<32;turn++){
            VoiceWordOwnerAudit owner=new VoiceWordOwnerAudit();
            int added=0;
            for(int i=0;i<n;i++){
                TmWord w=new TmWord();w.cut=r.nextBoolean();w.added=r.nextBoolean();if(w.added)added++;
                w.nst=r.nextInt(30);w.nx=(i%12)*32;w.ox=w.nx;
                w.oTop=w.nst*22;w.oBot=w.oTop+22;
                if(i%17==0)w.nx=w.ox=Float.NaN;
                if(i%19==0)w.nx=w.ox=-0f;
                if(i%23==0)w.oTop=Float.NaN;
                owner.tmWords.add(w);
            }
            VoiceDustWordIndex cut=owner.dustWordIndex(false);
            VoiceDustWordIndex add=owner.dustWordIndex(true);
            if(owner.layout.calls!=added)throw new AssertionError("layout looked up more than once per added word");
            for(int i=0;i<500;i++){
                float x=r.nextFloat()*500-20,y=i%5==0?22f*(i%30):r.nextFloat()*700;
                int a=cut.find(x,y),b=add.find(x,y);
                if((a<0?null:owner.tmWords.get(a))!=owner.wordAt(x,y)
                    ||(b<0?null:owner.tmWords.get(b))!=owner.oldAdded(x,y))throw new AssertionError("owner word identity mismatch");
                checks+=2;
            }
        }
        System.out.println("PASS "+checks+" exact extracted VoiceFieldOverlay cut/add word identities and one layout lookup per added word");
    }
}
'''.replace("OLD_WORD",old_word).replace("NEW_INDEX",new_index).replace("OLD_ADDED",old_added))
