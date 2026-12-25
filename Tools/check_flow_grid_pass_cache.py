#!/usr/bin/env python3
"""Compile the entire exact flow-grid class against fake native layout entry points.
No Android device or actual media. Legacy reconstructed only by reversing cache bookkeeping.
"""
from pathlib import Path
import hashlib, os, re, subprocess, sys, tempfile
root=Path(__file__).resolve().parents[1]
source=Path(sys.argv[1]).read_text() if len(sys.argv)>1 else (root/'TMessagesProj/src/main/java/org/telegram/ui/Components/ExtendedGridLayoutManager.java').read_text()
size=Path(sys.argv[2]).read_text() if len(sys.argv)>2 else (root/'TMessagesProj/src/main/java/org/telegram/ui/Components/Size.java').read_text()
def once(s,a,b):
    if s.count(a)!=1: raise AssertionError('unexpected source '+a[:60])
    return s.replace(a,b)

def reverse_cache(s):
    s=once(s,'''    private int lastFlowItemCount;
    private int flowPassDepth;
    private long flowLayoutGeneration;
    private long preparedFlowLayoutGeneration = -1;
''','')
    start=s.index('    private void invalidateFlowLayout()');end=s.index('    private void prepareLayout(',start)
    s=s[:start]+s[end:]
    s=once(s,'''        final long generation = flowLayoutGeneration;
        // A failed/partial calculation must not become reusable on a retry.
        preparedFlowLayoutGeneration = -1;
        calculatedWidth = (int) viewPortAvailableSize;
''','')
    s=once(s,'''        final int itemsCount = getFlowItemCount();
        final int spanCount = getSpanCount();
        lastFlowItemCount = itemsCount;
        lastSpanCount = spanCount;
        if (itemsCount == 0) {
            preparedFlowLayoutGeneration = generation;
            return;
        }

        final int preferredRowSize = AndroidUtilities.dp(100);''','''        final int itemsCount = getFlowItemCount();
        lastSpanCount = itemsCount;
        if (itemsCount == 0) {
            return;
        }

        final int preferredRowSize = AndroidUtilities.dp(100);
        final int spanCount = getSpanCount();''')
    s=once(s,'        preparedFlowLayoutGeneration = generation;\n    }\n\n    private Size sizeForItem','    }\n\n    private Size sizeForItem')
    s=once(s,'''    private void checkLayout() {
        checkLayout(getWidth());
    }

    private void checkLayout(int width) {
        if (flowPassDepth == 0 || preparedFlowLayoutGeneration != flowLayoutGeneration
                || lastFlowItemCount != getFlowItemCount() || calculatedWidth != width
                || lastSpanCount != getSpanCount()) {
            prepareLayout(width);
        }
    }''','''    private void checkLayout() {
        if (itemSpans.size() != getFlowItemCount() || calculatedWidth != getWidth() || lastSpanCount != getSpanCount()) {
            calculatedWidth = getWidth();
            prepareLayout(getWidth());
        }
    }''')
    s=once(s,'''    public int getRowsCount(int width) {
        checkLayout(width);
        return rowsCount;
    }''','''    public int getRowsCount(int width) {
        if (rowsCount == 0) {
            prepareLayout(width);
        }
        return rowsCount;
    }''')
    return s
before=reverse_cache(source)
assert hashlib.sha256(before.encode()).hexdigest()=="e7fc8b4365a33afc6528dbaabf6e2c7059925b88c63e4e0ad3084baa64cb36c5", "layout formulas/source outside approved cache changes differ"
if len(sys.argv)>3: assert before==Path(sys.argv[3]).read_text(),'actual legacy mismatch'

def class_source(s,name):
    s=s[s.index('public class ExtendedGridLayoutManager'):].replace('public class ExtendedGridLayoutManager','class ExtendedGridLayoutManager')
    return re.sub(r'\bExtendedGridLayoutManager\b',name,s)
size=size[size.index('public class Size'):].replace('public class Size','class Size')
java='''import java.util.*;
class Context{}
class RecyclerView {static class Adapter{} static class Recycler{} static class State{int getItemCount(){return 0;}}}
class GridLayoutManager {
 int spans,count,width=480,callbacks; Runnable layoutWork,verticalWork,horizontalWork;
 GridLayoutManager(Context c,int s){spans=s;}
 int getItemCount(){return count;} int getSpanCount(){return spans;} int getWidth(){return width;}
 public boolean supportsPredictiveItemAnimations(){return true;}
 public int getRowCountForAccessibility(RecyclerView.Recycler r,RecyclerView.State s){return 0;}
 public int getColumnCountForAccessibility(RecyclerView.Recycler r,RecyclerView.State s){return 1;}
 public void onLayoutChildren(RecyclerView.Recycler r,RecyclerView.State s){if(layoutWork!=null)layoutWork.run();}
 public int scrollVerticallyBy(int d,RecyclerView.Recycler r,RecyclerView.State s){if(verticalWork!=null)verticalWork.run();return d;}
 public int scrollHorizontallyBy(int d,RecyclerView.Recycler r,RecyclerView.State s){if(horizontalWork!=null)horizontalWork.run();return d;}
 public void onAdapterChanged(RecyclerView.Adapter oldAdapter,RecyclerView.Adapter newAdapter){callbacks++;}
 public void onItemsChanged(RecyclerView v){callbacks++;}
 public void onItemsAdded(RecyclerView v,int pos,int count){callbacks++;}
 public void onItemsRemoved(RecyclerView v,int pos,int count){callbacks++;}
 public void onItemsUpdated(RecyclerView v,int pos,int count){callbacks++;}
 public void onItemsUpdated(RecyclerView v,int pos,int count,Object payload){callbacks++;}
 public void onItemsMoved(RecyclerView v,int from,int to,int count){callbacks++;}
}
class SparseIntArray {TreeMap<Integer,Integer> m=new TreeMap<>();void clear(){m.clear();}void put(int k,int v){m.put(k,v);}int get(int k){return get(k,0);}int get(int k,int d){return m.getOrDefault(k,d);}int size(){return m.size();}}
class AndroidUtilities{static int dp(float v){return Math.round(v);}}
'''+size+class_source(before,'LegacyGrid')+class_source(source,'CandidateGrid')+'''
public class FlowGridPassCacheTest {
 record Spec(float width,float height,boolean full,boolean absent){Size make(){if(absent)return null;Size s=new Size(width,height);s.full=full;return s;}}
 record Result(int span,boolean first,boolean last){}
 static final RecyclerView.Recycler R=new RecyclerView.Recycler();static final RecyclerView.State STATE=new RecyclerView.State();static final RecyclerView V=new RecyclerView();
 static int checks;
 static void ok(boolean yes,String why){checks++;if(!yes)throw new AssertionError(why);}
 static class Old extends LegacyGrid {
  Spec[] data;int calls;Old(Spec[] data,int span,int width,boolean last,boolean first){super(new Context(),span,last,first);this.data=data;count=data.length;this.width=width;}
  protected Size getSizeForItem(int i){calls++;return data[i].make();}
  Result query(int i){return new Result(getSpanSizeForItem(i),isFirstRow(i),isLastInRow(i));}
 }
 static class New extends CandidateGrid {
  Spec[] data;int calls,throwAt=-1;Runnable onRead;
  New(Spec[] data,int span,int width,boolean last,boolean first){super(new Context(),span,last,first);this.data=data;count=data.length;this.width=width;}
  protected Size getSizeForItem(int i){calls++;if(i==throwAt)throw new IllegalStateException("synthetic failed calculation");if(onRead!=null){Runnable h=onRead;onRead=null;h.run();}return data[i].make();}
  Result query(int i){return new Result(getSpanSizeForItem(i),isFirstRow(i),isLastInRow(i));}
 }
 static Spec[] regular(int n){Spec[] d=new Spec[n];for(int i=0;i<n;i++)d[i]=new Spec(80+(i%11)*10,100,false,false);return d;}
 static Result expected(New g,int i,boolean last,boolean first){return new Old(g.data,g.spans,g.width,last,first).query(i);}
 static void measured(int n){
  Spec[] d=regular(n);Old old=new Old(d,100,480,false,false);New g=new New(d,100,480,false,false);
  final ArrayList<Result> expected=new ArrayList<>();old.layoutWork=()->{for(int i=0;i<n;i++)expected.add(old.query(i));};old.onLayoutChildren(R,STATE);
  g.layoutWork=()->{for(int i=0;i<n;i++)ok(g.query(i).equals(expected.get(i)),"stable geometry");};g.onLayoutChildren(R,STATE);
  ok(g.calls==n,"one candidate pass");ok(old.calls==(n==100?n:3*n*n),"exact baseline repeated calculation");
  java.lang.System.out.printf("N=%d span100 actual legacy size probes %d -> %d scoped, no device timing%n",n,old.calls,g.calls);
 }
 static void geometry(){
  Random rng=new Random(8139);
  for(boolean first:new boolean[]{false,true})for(boolean last:new boolean[]{false,true})for(int span:new int[]{3,7,100})for(int width:new int[]{0,100,320,480,1024})for(int n:new int[]{0,1,2,8,21,100}){
   Spec[] d=new Spec[n];for(int i=0;i<n;i++)d[i]=new Spec(rng.nextInt(11)==0?0:1+rng.nextInt(500),rng.nextInt(11)==0?0:1+rng.nextInt(500),rng.nextInt(8)==0,rng.nextInt(13)==0);
   Old old=new Old(d,span,width,last,first);New g=new New(d,span,width,last,first);final int expectedRows=new Old(d,span,width,last,first).getRowsCount(width);
   g.layoutWork=()->{ok(g.getRowsCount(width)==expectedRows,"rows count parity requested exact width");for(int i=0;i<n;i++)ok(g.query(i).equals(old.query(i)),"span/first/last parity");};g.onLayoutChildren(R,STATE);
   int expectedProbes=Math.max(0,n-(first&&n>0?1:0));ok(g.calls==expectedProbes,"single pass for first/last/full/null including extra row");
  }
 }
 static void mutation(){
  New g=new New(regular(30),100,480,false,false);g.layoutWork=()->{g.query(0);ok(g.calls==30,"initial pass probes");g.query(1);ok(g.calls==30,"cache within pass");};g.onLayoutChildren(R,STATE);
  g.data[0]=new Spec(490,100,false,false);g.layoutWork=()->{ok(g.query(0).equals(expected(g,0,false,false)),"unnotified geometry change between passes fresh");ok(g.calls==60,"next pass one recompute");};g.onLayoutChildren(R,STATE);
  g.data[0]=new Spec(30,100,false,false);ok(g.query(0).equals(expected(g,0,false,false)),"outside unknown mutation fresh");ok(g.calls==150,"outside query recomputes each method conservatively");
  g.layoutWork=()->{
    g.query(0);int start=g.calls;
    for(int mode=0;mode<7;mode++){
      g.data[0]=new Spec(30+mode*40,100,false,false);
      switch(mode){case 0:g.onItemsChanged(V);break;case 1:g.onItemsAdded(V,0,1);break;case 2:g.onItemsRemoved(V,0,1);break;case 3:g.onItemsMoved(V,0,1,1);break;case 4:g.onItemsUpdated(V,0,1);break;case 5:g.onItemsUpdated(V,0,1,new Object());break;case 6:g.onAdapterChanged(new RecyclerView.Adapter(),new RecyclerView.Adapter());break;}
      ok(g.query(0).equals(expected(g,0,false,false)),"same count data callback fresh "+mode);ok(g.calls==start+30*(mode+1),"one recompute per mutation");
    }
    ok(g.callbacks==7,"native superclass callback forwarded");int count=g.calls;
    g.onItemsChanged(V);g.onItemsChanged(V);g.query(0);ok(g.calls==count+30,"duplicate callbacks before next query collapse");count=g.calls;
    g.width=640;g.query(0);ok(g.calls==count+30&&g.query(0).equals(expected(g,0,false,false)),"width key invalidates and stabilizes");count=g.calls;
    g.spans=7;g.query(0);ok(g.calls==count+30&&g.query(0).equals(expected(g,0,false,false)),"span key invalidates and stabilizes");count=g.calls;
    g.data=regular(31);g.count=31;g.query(0);ok(g.calls==count+31,"count key invalidates even without callback");count=g.calls;
    int rows=g.getRowsCount(333);ok(rows==new Old(g.data,g.spans,g.width,false,false).getRowsCount(333)&&g.calls==count+31,"alternate requested width");
    g.query(0);ok(g.calls==count+62,"actual width restored after alternate");
  };g.onLayoutChildren(R,STATE);
 }
 static void nestingAndFailure(){
   New g=new New(regular(30),100,480,false,false);
   g.verticalWork=()->{g.query(0);ok(g.calls==30,"nested vertical shares parent cache");};
   g.horizontalWork=()->{g.query(1);ok(g.calls==30,"nested horizontal shares parent cache");};
   g.layoutWork=()->{g.query(0);ok(g.scrollVerticallyBy(13,R,STATE)==13,"native vertical result");ok(g.scrollHorizontallyBy(17,R,STATE)==17,"native horizontal result");g.query(2);ok(g.calls==30,"outer depth preserved");};g.onLayoutChildren(R,STATE);
   g.verticalWork=()->{g.query(0);g.query(1);};ok(g.scrollVerticallyBy(7,R,STATE)==7&&g.calls==60,"standalone vertical fresh pass");
   g.horizontalWork=()->{g.query(0);g.query(1);};ok(g.scrollHorizontallyBy(9,R,STATE)==9&&g.calls==90,"standalone horizontal fresh pass");
   g.layoutWork=()->{g.query(0);g.onItemsChanged(V);g.throwAt=5;try{g.query(0);throw new AssertionError("expected failure");}catch(IllegalStateException e){}g.throwAt=-1;int before=g.calls;g.query(0);ok(g.calls==before+30,"partial failure never cached");};g.onLayoutChildren(R,STATE);
   g.layoutWork=()->{throw new IllegalStateException("native pass failure");};try{g.onLayoutChildren(R,STATE);throw new AssertionError();}catch(IllegalStateException e){}int before=g.calls;g.query(0);ok(g.calls==before+90,"exception unwinds pass depth");
   g.layoutWork=()->{g.onRead=()->g.onItemsChanged(V);int b=g.calls;g.getSpanSizeForItem(0);ok(g.calls==b+30,"first generation read");g.getSpanSizeForItem(0);ok(g.calls==b+60,"reentrant generation mutation forces retry");g.getSpanSizeForItem(0);ok(g.calls==b+60,"retry now stable");};g.onLayoutChildren(R,STATE);
 }
 public static void main(String[] args){for(int n:new int[]{30,100,500,1000})measured(n);geometry();mutation();nestingAndFailure();System.out.println("PASS "+checks+" actual full-class flow parity/pass/geometry/cache assertions");}
}
'''
with tempfile.TemporaryDirectory(prefix='flow-grid-cache-') as d:
    p=Path(d)/'FlowGridPassCacheTest.java';p.write_text(java)
    subprocess.run([os.environ.get('JAVAC','javac'),str(p)],check=True)
    subprocess.run(['java','-cp',d,'FlowGridPassCacheTest'],check=True)
