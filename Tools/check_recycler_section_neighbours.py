#!/usr/bin/env python3
"""Compare exact extracted RecyclerListView methods on a synthetic geometry API.
No Android rendering or device timings are measured. Host probes are deterministic.
"""
import pathlib, subprocess, os, sys, tempfile
ROOT = pathlib.Path(__file__).resolve().parents[1]
P = pathlib.Path("TMessagesProj/src/main/java/org/telegram/ui/Components/RecyclerListView.java")
CAND = (ROOT / P).read_text()
# Reconstruct exactly the prior two independent lookups from the reviewed
# inverse change. Optional frozen baseline validates byte-for-byte equivalence.
candidate_lookup = """        final int neighbours = getVisualSectionNeighbours(getChildAdapterPosition(child));
        boolean prev = (neighbours & SECTION_NEIGHBOUR_ABOVE) != 0;
        boolean next = (neighbours & SECTION_NEIGHBOUR_BELOW) != 0;
"""
original_lookup = """        boolean prev, next;
        int position = getChildAdapterPosition(child);
        if (position == RecyclerView.NO_POSITION) {
            prev = next = false;
        } else {
            final View prevChild = findViewByPosition(position - 1);
            final View nextChild = findViewByPosition(position + 1);
            prev = isSectionNeighbour(prevChild, true);
            next = isSectionNeighbour(nextChild, false);
        }
"""
assert CAND.count(candidate_lookup) == 2
BASE = CAND.replace(candidate_lookup, original_lookup)
start = BASE.index("    private static final int SECTION_NEIGHBOUR_ABOVE = 1;")
end = BASE.index("    private BitmapSectionsItemDecoration bitmapSectionsItemDecoration;", start)
BASE = BASE[:start] + BASE[end:]
if len(sys.argv) > 1:
    assert BASE == pathlib.Path(sys.argv[1]).read_text(), "inverse differs from exact prior source"
def method(src, sig):
    start = src.index(sig)
    p = src.index('{', start)
    level = 1
    i = p + 1
    while level:
        level += (src[i] == '{') - (src[i] == '}')
        i += 1
    return src[start:i]
sigs = [
'public View findViewByPosition(int position)',
'public boolean hasSections()',
'private float sectionsEdgeTop()',
'private float sectionsEdgeBottom()',
'private boolean isSectionNeighbour(View neighbour, boolean above)',
'protected boolean shouldClipChildToSection(View child)',
'private void clipChild(Canvas canvas, View child)',
'public static float top(View child)',
'public static float bottom(View child)',
'public Drawable getClipBackground(View child)',
'public Drawable getClipBackground(View child, boolean forceRound)',
'private boolean isVisualSectionItem(View view)']
assert method(BASE,sigs[0]) == method(CAND,sigs[0])
for sig in sigs:
    if sig not in (sigs[6],sigs[10]):
        assert method(BASE,sig) == method(CAND,sig)
for sig in (sigs[6],sigs[10]):
    old=method(BASE,sig)
    new=method(CAND,sig)
    end = '        AndroidUtilities.rectTmp.set(' if sig==sigs[6] else '        final RectF rect ='
    assert old[old.index(end):]==new[new.index(end):]
def cls(src,name):
    methods = '\n'.join(method(src,s) for s in sigs)
    if name=='Candidate':
        methods += '\nprivate static final int SECTION_NEIGHBOUR_ABOVE = 1;\nprivate static final int SECTION_NEIGHBOUR_BELOW = 2;\n'+method(src,'private int getVisualSectionNeighbours(int position)')
    return 'static class '+name+' extends Model {\n'+methods+'\nvoid testClip(Canvas c,View v){clipChild(c,v);}\n}\n'
head=r"""
import java.util.*;
class NeighbourTest {
    @interface NonNull {}
    @interface Nullable {}
    static class RecyclerView { static final int NO_POSITION = -1; }
    static class R { static class id { static final int dragging=1; } }
    static class PixelFormat { static final int TRANSPARENT=0; }
    static class ColorFilter {}
    static class ColorUtils { static int setAlphaComponent(int c,int a) {return c^a;} }
    static class RectF {
        float left,top,right,bottom;
        void set(float a,float b,float c,float d){left=a;top=b;right=c;bottom=d;}
        public String toString(){return "["+left+","+top+","+right+","+bottom+"]";}
    }
    static class Path {
        enum Direction { CW }
        String data="";
        void rewind(){data="";}
        void addRoundRect(RectF rect,float a,float b,Direction d){data=rect+":round:"+a+":"+b;}
        void addRoundRect(RectF rect,float[] a,Direction d){data=rect+":corners:"+Arrays.toString(a);}
    }
    static class Canvas {
        StringBuilder output = new StringBuilder();
        void save(){output.append("save;");}
        void restore(){output.append("restore;");}
        void translate(float x,float y){output.append("translate:").append(x).append(",").append(y).append(";");}
        void clipPath(Path path){output.append("clip:").append(path.data).append(";");}
        void drawRect(RectF rect, Paint p){output.append("rect:").append(rect).append(":").append(p.color).append(";");}
        public String toString(){return output.toString();}
    }
    static abstract class Drawable {
        abstract void draw(Canvas c);
        abstract void setAlpha(int a);
        abstract void setColorFilter(ColorFilter f);
        abstract int getOpacity();
    }
    static class Paint {
        static final int ANTI_ALIAS_FLAG=1;
        int alpha=255,color;
        Paint(int flags){}
        int getAlpha(){return alpha;}
        void setAlpha(int a){alpha=a;}
        void setColor(int c){color=c;}
    }
    static class Theme {
        static final int key_windowBackgroundWhite=9;
        static int getColor(int k,Object provider){return 12345;}
        static Drawable createRoundRectDrawable(int r,int c){return new Drawable(){
            void draw(Canvas canvas){canvas.output.append("flat:").append(r).append(":").append(c);}
            void setAlpha(int a){}
            void setColorFilter(ColorFilter cf){}
            int getOpacity(){return 0;}
        };}
    }
    static class AndroidUtilities { static final RectF rectTmp=new RectF(); }
    static class View {
        int id,pos, h=50,w=100, layoutTop;
        float y,x=3;
        boolean visual,drag,shouldClip=true;
        Model parent;
        View(int id,int pos,boolean visual,int y,boolean drag){
            this.id=id;this.pos=pos;this.visual=visual;this.y=y;
            this.drag=drag;this.layoutTop=y+9;
        }
        Object getTag(int tag){return drag?this:null;}
        int getTop(){return layoutTop;}
        int getBottom(){return layoutTop+h;}
        float getY(){return y;}
        float getX(){return x;}
        int getWidth(){return w;}
        int getHeight(){return h;}
        Object getParent(){return parent;}
    }
    static class Model {
        static final int NO_POSITION=-1;
        final Path clipPath=new Path();
        final List<View> children=new ArrayList<>();
        final List<Integer> predicates=new ArrayList<>();
        long probes;
        int height=350;
        int paddingTop=14,paddingBottom=17;
        float sectionRadius=12;
        float[] sectionRadiusTop={12,12,12,12,0,0,0,0};
        float[] sectionRadiusBottom={0,0,0,0,12,12,12,12};
        int sectionsOverscanTop=8;
        boolean applyPaddingToSections;
        Object resourcesProvider;
        class Predicate { boolean run(View v){predicates.add(v.id);return v.visual;} }
        class Sections { Predicate isSectionItem = new Predicate(); }
        class BitmapSections { boolean isSectionItem(View v){predicates.add(v.id);return v.visual;} }
        Sections sectionsItemDecoration=new Sections();
        BitmapSections bitmapSectionsItemDecoration;
        int getChildCount(){return children.size();}
        View getChildAt(int i){return children.get(i);}
        int getChildAdapterPosition(View v){probes++;return v.pos;}
        int getPaddingTop(){return paddingTop;}
        int getPaddingBottom(){return paddingBottom;}
        int getHeight(){return height;}
        void configure(boolean bitmap,boolean present,boolean padding,int height){
            sectionsItemDecoration=present?new Sections():null;
            bitmapSectionsItemDecoration=bitmap?new BitmapSections():null;
            applyPaddingToSections=padding;this.height=height;
        }
        void add(View v){v.parent=this;children.add(v);}
        void reset(){probes=0;predicates.clear();}
        void testClip(Canvas c,View v){throw new AssertionError("stub");}
        Drawable getClipBackground(View v,boolean forceRound){throw new AssertionError("stub");}
    }
"""
tail=r"""
    static long oldProbes,newProbes, checked, calls;
    static String output(Model m,View v,int mode,boolean force){
        Canvas c=new Canvas();
        if(mode==0){
            if(v==null || m.sectionsItemDecoration!=null || m.bitmapSectionsItemDecoration!=null)
                m.testClip(c,v);
        }else{
            Drawable d=m.getClipBackground(v,force);
            if(d==null)c.output.append("null");
            else {d.setAlpha(129);d.draw(c);c.output.append("opacity:").append(d.getOpacity());}
        }
        return c.toString();
    }
    static void match(Baseline b,Candidate a,int i,int mode,boolean force){
        View v0=i>=0?b.children.get(i):null;
        View v1=i>=0?a.children.get(i):null;
        b.reset();a.reset();
        String o0=output(b,v0,mode,force);
        String o1=output(a,v1,mode,force);
        if(!o0.equals(o1)||!b.predicates.equals(a.predicates)||a.probes>b.probes)
            throw new AssertionError("geometry/first match/probes mismatch: "+o0+" vs "+o1+" "+b.predicates+" vs "+a.predicates+" "+b.probes+"/"+a.probes);
        oldProbes+=b.probes;newProbes+=a.probes;calls++;checked++;
    }
    static void fixture(int[] positions,boolean[] visual,int[] ys,boolean[] drags,boolean bitmap,boolean present,boolean padding,int height,boolean excluded){
        Baseline b=new Baseline();Candidate a=new Candidate();
        b.configure(bitmap,present,padding,height);a.configure(bitmap,present,padding,height);
        for(int i=0;i<positions.length;i++){
            View v0=new View(i,positions[i],visual[i],ys[i],drags[i]),v1=new View(i,positions[i],visual[i],ys[i],drags[i]);
            b.add(v0);a.add(v1);
            if(excluded && i%7==0){v0.parent=null;v1.parent=null;}
        }
        match(b,a,-1,0,false);
        for(int i=0;i<positions.length;i++){
            match(b,a,i,0,false);match(b,a,i,1,false);match(b,a,i,1,true);
        }
        // Re-evaluate after changing attached order, position and section status in place.
        // No frame cache; repeated calls must observe updated children and predicate.
        if(positions.length>2){
            Collections.swap(b.children,0,2);Collections.swap(a.children,0,2);
            b.children.get(0).pos=-1;a.children.get(0).pos=-1;
            b.children.get(1).visual=!b.children.get(1).visual;a.children.get(1).visual=!a.children.get(1).visual;
            for(int i=0;i<positions.length;i++) match(b,a,i,1,false);
        }
    }
    static void regular(int n){
        Baseline b=new Baseline();Candidate a=new Candidate();
        for(int i=0;i<n;i++){b.add(new View(i,100+i,true,20+12*i,false));a.add(new View(i,100+i,true,20+12*i,false));}
        long before=oldProbes,after=newProbes;
        for(int i=0;i<n;i++)match(b,a,i,0,false);
        System.out.println("regular "+n+" rows incl target position reads: "+(oldProbes-before)+" -> "+(newProbes-after));
    }
    public static void main(String[] args){
        regular(24);regular(48);
        int[] pos={101,100,100,102,102,-1,0,1,99,103};
        boolean[] visual={true,false,true,false,true,true,true,true,true,true};
        int[] ys={10,30,70,100,140,170,200,230,260,400};
        boolean[] drags={false,true,false,true,false,true,false,true,false,true};
        for(boolean bitmap:new boolean[]{false,true})
          for(boolean padding:new boolean[]{false,true})
            for(boolean present:new boolean[]{false,true})
                fixture(pos,visual,ys,drags,bitmap,present,padding,200,true);
        Random random=new Random(591177);
        for(int k=0;k<20000;k++){
            int n=1+random.nextInt(48);
            int[] p=new int[n];int[] y=new int[n];boolean[] v=new boolean[n],d=new boolean[n];
            for(int i=0;i<n;i++){int q=random.nextInt(5);p[i]=q==0?-1:q==1?i:random.nextInt(n+1);y[i]=random.nextInt(440)-70;v[i]=random.nextBoolean();d[i]=random.nextBoolean();}
            fixture(p,v,y,d,random.nextInt(5)==0,random.nextInt(15)!=0,random.nextBoolean(),120+random.nextInt(250),random.nextBoolean());
        }
        System.out.println("PASS "+checked+" exact method calls, child-position reads "+oldProbes+" -> "+newProbes);
    }
}
"""
with tempfile.TemporaryDirectory(prefix="section-neighbours-") as directory:
    directory = pathlib.Path(directory)
    java = directory / "NeighbourTest.java"
    java.write_text(head+cls(BASE,'Baseline')+cls(CAND,'Candidate')+tail)
    javac = os.environ.get("JAVAC", "javac")
    subprocess.run([javac, "-d", str(directory), str(java)], check=True)
    subprocess.run(["java", "-cp", str(directory), "NeighbourTest"], check=True)
