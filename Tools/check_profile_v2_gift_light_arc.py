from pathlib import Path
import tempfile, subprocess, sys
p=Path('TMessagesProj/src/main/java/org/telegram/ui/Stars/ProfileGiftsView.java')
root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[1]
s=(root/p).read_text()
def method(n):
    start=s.index(n);a=s.index('{',start);end=a+1;d=1
    while d:d+=(s[end]=='{')-(s[end]=='}');end+=1
    return s[start:end]
candidate=method('    private void drawGiftLightArc(')
smooth=method('    private static float giftLightSmoothstep(')
old_loop="        for (int i = 0; i < segments; i++) {"
new_loop="        int previousDrawnSegment = -2;\n        float previousDrawnX = 0f, previousDrawnY = 0f;\n        for (int i = 0; i < segments; i++) {"
old_line="""            canvas.drawLine(cx + (float) Math.cos(a0) * radius, cy + (float) Math.sin(a0) * radius,
                    cx + (float) Math.cos(a1) * radius, cy + (float) Math.sin(a1) * radius, profileGiftLightPaint);"""
new_line="""            // Adjacent segment angles are bit-identical. Reuse only a
            // previously emitted endpoint, never a point across an alpha gap.
            final boolean contiguous = previousDrawnSegment == i - 1;
            final float x0 = contiguous ? previousDrawnX : cx + (float) Math.cos(a0) * radius;
            final float y0 = contiguous ? previousDrawnY : cy + (float) Math.sin(a0) * radius;
            final float x1 = cx + (float) Math.cos(a1) * radius;
            final float y1 = cy + (float) Math.sin(a1) * radius;
            canvas.drawLine(x0, y0, x1, y1, profileGiftLightPaint);
            previousDrawnSegment = i;
            previousDrawnX = x1;
            previousDrawnY = y1;"""
a=candidate
for x,y in [(new_loop,old_loop),(new_line,old_line)]:
    assert a.count(x)==1,x
    a=a.replace(x,y)
if len(sys.argv)>2:
    original=(Path(sys.argv[2])/p).read_text();assert a in original, 'inverse endpoint edits differ from exact baseline'
b=candidate.replace('drawGiftLightArc(', 'candidateArc(')
# Count endpoint and facing calls without modifying float order. The wrappers
# call the same java.lang.Math methods once per source invocation.
def counted(x):return x.replace('if (alpha <= 0) continue;', 'if (alpha <= 0 || (syntheticGaps && i % 4 == 2)) continue;').replace('Math.cos(a0)','endpointCos(a0)').replace('Math.cos(a1)','endpointCos(a1)').replace('Math.sin(a0)','endpointSin(a0)').replace('Math.sin(a1)','endpointSin(a1)')
h=r'''
import java.util.*;
class GiftArcAudit {
 static class Utilities{static float clamp01(float x){return Math.max(0f,Math.min(x,1f));}}
 static class Color{static int red(int c){return c>>>16&255;}static int green(int c){return c>>>8&255;}static int blue(int c){return c&255;}static int argb(int a,int r,int g,int b){return a<<24|r<<16|g<<8|b;}}
 static class Paint{float stroke;int col;void setStrokeWidth(float x){stroke=x;}void setColor(int c){col=c;}}
 static class Canvas{int count;int[] values=new int[32*6];void drawLine(float x0,float y0,float x1,float y1,Paint p){int o=count++*6;values[o]=Float.floatToRawIntBits(x0);values[o+1]=Float.floatToRawIntBits(y0);values[o+2]=Float.floatToRawIntBits(x1);values[o+3]=Float.floatToRawIntBits(y1);values[o+4]=p.col;values[o+5]=Float.floatToRawIntBits(p.stroke);}}
 Paint profileGiftLightPaint=new Paint(); float density=1f;long calls; boolean syntheticGaps; static volatile int sink;float dp(float v){return (float)Math.ceil(v*density);}
 double endpointCos(float x){calls++;return Math.cos(x);}double endpointSin(float x){calls++;return Math.sin(x);}
 ORIGINAL
 CANDIDATE
 BASEBENCH
 OPTBENCH
 SMOOTH
 long arcs,segments,oldCalls,newCalls,zero,allSaved,checks;
 void test(float cx,float cy,float rr,float angle,float half,int color,float intensity,float stroke){Canvas a=new Canvas(),b=new Canvas();calls=0;drawGiftLightArc(a,cx,cy,rr,angle,half,color,intensity,stroke);long old=calls;calls=0;candidateArc(b,cx,cy,rr,angle,half,color,intensity,stroke);long now=calls;
  if(a.count!=b.count)throw new AssertionError("draw counts");checks++;
  for(int i=0;i<a.count*6;i++){if(a.values[i]!=b.values[i])throw new AssertionError("raw bits differ "+i);checks++;}
  if(old!=4L*a.count||now>old)throw new AssertionError("endpoint count");checks+=2;
  arcs++;segments+=a.count;oldCalls+=old;newCalls+=now;if(a.count==0)zero++;if(now==2L*a.count+2&&a.count>0)allSaved++;
 }
 void run(){Random r=new Random(712943);for(boolean gaps:new boolean[]{false,true}){syntheticGaps=gaps;for(float d:new float[]{1f,1.25f,1.5f,2f,2.625f,3f,3.5f,4f}){density=d;
 for(float rad:new float[]{.01f,1f,4f,18f,27f,44f,60f,100f,300f})for(float half:new float[]{.5f,.6f,1f,1.57f,2.07f,2.47f,2.57f})for(float alpha:new float[]{0f,.002f,.003f,.005f,.01f,.03f,.1f,.4f,1f,1.8f})for(float angle:new float[]{-(float)Math.PI,-2.73f,-1.12f,0f,1.89f,(float)Math.PI})test(r.nextInt(2000)-1000,r.nextInt(2000)-1000,rad*d,angle,half,r.nextInt(),alpha,2*d);
 }}System.out.printf(Locale.ROOT,"PASS %,d arcs %,d raw-bit checks; %,d drawn segments, %,d zero-output arcs, %,d contiguous arcs; endpoint calls %,d→%,d (%.2f%% reduction)%n",arcs,checks,segments,zero,allSaved,oldCalls,newCalls,100.0*(oldCalls-newCalls)/oldCalls);
 }
 long bench(boolean opt,float[][] inputs,int repeats){Canvas c=new Canvas();long start=System.nanoTime();int acc=0;
  for(int j=0;j<repeats;j++)for(float[] v:inputs){c.count=0;if(opt)optBench(c,v[0],v[1],v[2],v[3],v[4],0xffacdef0,v[5],2f);else baseBench(c,v[0],v[1],v[2],v[3],v[4],0xffacdef0,v[5],2f);acc=31*acc+c.count+(c.count>0?c.values[c.count*6-1]:0);}
  long elapsed=System.nanoTime()-start;sink=acc;return elapsed;
 }
 void benchmark(){syntheticGaps=false;density=2.625f;Random r=new Random(1771);float[][] v=new float[256][6];for(float[] q:v){q[0]=r.nextFloat()*1100-550;q[1]=r.nextFloat()*600;q[2]=15f+r.nextFloat()*100;q[3]=r.nextFloat()*6.28f-3.14f;q[4]=.5f+r.nextFloat()*2.07f;q[5]=.025f+r.nextFloat()*1.775f;}
  bench(false,v,60);bench(true,v,60);long[] old=new long[7],opt=new long[7];for(int i=0;i<7;i++){if(i%2==0){old[i]=bench(false,v,120);opt[i]=bench(true,v,120);}else{opt[i]=bench(true,v,120);old[i]=bench(false,v,120);}}Arrays.sort(old);Arrays.sort(opt);System.out.printf(Locale.ROOT,"HotSpot synthetic Canvas sink, median 7 paired runs x 30,720 arcs: original %.2f ms candidate %.2f ms (no Android timing inference)%n",old[3]/1e6,opt[3]/1e6);
 }
 public static void main(String[]args){GiftArcAudit g=new GiftArcAudit();g.run();g.benchmark();}
}
'''.replace('ORIGINAL',counted(a)).replace('CANDIDATE',counted(b)).replace('BASEBENCH',a.replace('drawGiftLightArc(', 'baseBench(')).replace('OPTBENCH',b.replace('candidateArc(', 'optBench(')).replace('SMOOTH',smooth)
with tempfile.TemporaryDirectory() as t:
    p=Path(t)/'GiftArcAudit.java';p.write_text(h)
    subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-d',t,str(p)],check=True)
    subprocess.run(['java','-cp',t,'GiftArcAudit'],check=True)
