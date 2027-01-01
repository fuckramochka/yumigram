package org.telegram.ui.Components.yumior;

import java.util.Arrays;
import java.util.Locale;
import java.util.Random;

public final class OrbitContourParity {
    private static long checks;
    private static volatile int sink;
    static void exact(float a, float b, String field) {
        if (Float.floatToRawIntBits(a) != Float.floatToRawIntBits(b)) {
            throw new AssertionError(field + " " + a + " vs " + b);
        }
        checks++;
    }
    static void exact(float[] a, float[] b, int offset, String field) {
        for (int i=0;i<a.length;i++) exact(a[i],b[offset+i],field);
    }

    static void parity() {
        Random r = new Random(0x99021eL);
        float[] a = new float[98], b = new float[98];
        for (int n:new int[]{1,3,4,7,12,24,64}) {
            var legacy=new YumiorOrbitPhysicsBaseline(n,n/2);
            var candidate=new YumiorOrbitPhysics(n,n/2);
            float[] batch=new float[(n+1)*98];
            for (int frame=0;frame<700;frame++) {
                int idx=r.nextInt(n);
                float x=(r.nextFloat()-.5f)*2000, y=(r.nextFloat()-.5f)*2000;
                boolean flag=r.nextBoolean();
                switch (r.nextInt(12)) {
                    case 0 -> { legacy.begin(idx); candidate.begin(idx); legacy.drag(x,y); candidate.drag(x,y); }
                    case 1 -> { legacy.release(x,y,flag); candidate.release(x,y,flag); }
                    case 2 -> { legacy.beginSpin(); candidate.beginSpin(); legacy.spinBy(x); candidate.spinBy(x);
                        legacy.endSpin(y,flag); candidate.endSpin(y,flag); }
                    case 3 -> { legacy.select(idx,flag); candidate.select(idx,flag); }
                    case 4 -> { legacy.setReducedMotion(flag); candidate.setReducedMotion(flag); }
                    case 5 -> { legacy.stop(); candidate.stop(); }
                    case 6 -> { float w=200+r.nextInt(400),h=100+r.nextInt(200),bottom=h+60;
                        legacy.resize(w,h,bottom); candidate.resize(w,h,bottom); }
                    default -> { }
                }
                float dt=switch (frame%7) {case 0->1f/30;case 1->1f/60;case 2->1f/90;case 3->1f/120;
                    case 4->0.12f;case 5->Float.NaN;default->2f;};
                legacy.step(dt); candidate.step(dt);
                int outline=(legacy.selected()+frame)%n;
                if (!candidate.batchContours(outline,batch)) throw new AssertionError("native candidate unavailable");
                for(int i=0;i<n;i++) {
                    legacy.contour(i,0,a); candidate.contour(i,0,b);
                    exact(a,b,0,"cached ordinary"); exact(a,batch,i*98,"native batch");
                    float extra = frame%4==0 ? .09f : frame%4==1 ? -.25f : frame%4==2 ? .5f : Float.NaN;
                    legacy.contour(i,extra,a); candidate.contour(i,extra,b);
                    exact(a,b,0,"cached extra");
                    var p=legacy.pose(i); var q=candidate.pose(i);
                    exact(p.x,q.x,"pose x"); exact(p.y,q.y,"pose y");
                    exact(p.angle,q.angle,"pose angle");
                    exact(p.homeX,q.homeX,"pose homeX"); exact(p.homeY,q.homeY,"pose homeY");
                    exact(p.size,q.size,"pose size"); exact(p.zoom,q.zoom,"pose zoom"); exact(p.depth,q.depth,"pose depth");
                    if (legacy.drawOrder(i)!=candidate.drawOrder(i) || p.held!=q.held || p.returning!=q.returning)
                        throw new AssertionError("pose owner/draw order");
                    if (i%3==0) {
                        if (legacy.hit(p.x,p.y)!=candidate.hit(p.x,p.y) ||
                            legacy.hit(p.x+p.size/2,p.y)!=candidate.hit(p.x+p.size/2,p.y))
                            throw new AssertionError("exact hit mismatch");
                        checks+=2;
                    }
                }
                legacy.contour(outline,.09f,a);
                exact(a,batch,n*98,"native selected outline");
            }
        }
        float[] bad=new float[98],p=new float[11],basis=new float[48];
        Arrays.fill(bad,42f);
        for(int count:new int[]{-1,0,1,66}) {
            if(YumiorOrbitPhysics.batchNative(basis,basis,basis,p,bad,count)) throw new AssertionError("invalid shape accepted");
            for(float f:bad)exact(f,42f,"rejected output unchanged");
        }
        Arrays.fill(basis,1f);
        Arrays.fill(p,1f);
        for(int cause=0;cause<3;cause++){
            float[] malformed=p.clone();
            if(cause==0)malformed[4]=0f; // divisor
            if(cause==1)malformed[1]=Float.NaN;
            if(cause==2){malformed[8]=Float.MAX_VALUE;malformed[9]=Float.MAX_VALUE;} // finite input, overflow output
            if(YumiorOrbitPhysics.batchNative(basis,basis,basis,malformed,bad,1))throw new AssertionError("malformed parameter accepted");
            for(float v:bad)exact(v,42f,"malformed output not published");
        }
        System.out.printf(Locale.ROOT,"PASS %,d raw-bit contour/pose/hit/native/invalid-input checks%n",checks);
    }

    static void fallback() throws ReflectiveOperationException {
        var model=new YumiorOrbitPhysics(7,1);
        float[] out=new float[8*98], wrong=new float[98];
        Arrays.fill(out,42f);
        if(model.batchContours(0,wrong))throw new AssertionError("unsupported length");
        var latch=model.getClass().getDeclaredField("nativeContourUnavailable");latch.setAccessible(true);
        var buffer=model.getClass().getDeclaredField("batchParams");buffer.setAccessible(true);
        if(latch.getBoolean(model)||buffer.get(model)!=null)throw new AssertionError("shape rejection allocated or retired");
        if(model.batchContours(0,out)||!latch.getBoolean(model))throw new AssertionError("missing capability not retired");
        float[] packed=(float[])buffer.get(model);Arrays.fill(packed,17f);
        model.step(1f/60);
        if(model.batchContours(6,out))throw new AssertionError("retired model retried");
        for(float v:packed)exact(v,17f,"retired capability did not repack");
        for(float v:out)exact(v,42f,"fallback output untouched");
        var baseline=new YumiorOrbitPhysicsBaseline(7,1);baseline.step(1f/60);
        float[] a=new float[98],b=new float[98];
        for(int i=0;i<7;i++){baseline.contour(i,0,a);model.contour(i,0,b);exact(a,b,0,"Java fallback");}
        System.out.println("PASS "+checks+" fallback/no repeated packing/Java contour checks");
    }

    static void timing() {
        Random order = new Random(0x9982);
        for (int n:new int[]{3,4,7,12,24,64}) {
            var legacy=new YumiorOrbitPhysicsBaseline(n,n/2);
            var candidate=new YumiorOrbitPhysics(n,n/2);
            var nativeModel=new YumiorOrbitPhysics(n,n/2);
            int samples=1001, warmups=2400;
            long[][] times=new long[3][samples];
            float[] scratch=new float[98],batch=new float[(n+1)*98];
            int[] modes={0,1,2};
            for(int frame=-warmups;frame<samples;frame++) {
                // Advance both states outside timed region: isolates the actual
                // renderer contour work for this frame, not the motion solver.
                if (frame%40==0) {
                    int index=Math.floorMod(frame,n);
                    legacy.begin(index); candidate.begin(index); nativeModel.begin(index);
                    legacy.drag(0,90); candidate.drag(0,90); nativeModel.drag(0,90);
                    legacy.release(50,600,false); candidate.release(50,600,false); nativeModel.release(50,600,false);
                }
                legacy.step(1f/60); candidate.step(1f/60); nativeModel.step(1f/60);
                for(int j=2;j>0;j--){int k=order.nextInt(j+1),tmp=modes[k];modes[k]=modes[j];modes[j]=tmp;}
                // Candidate Java and native batch use the same cache owner.
                // Each mode advances an independent candidate in real timing
                // below; retained shared cache would bias the second mode.
                for(int mode:modes){
                    long start=System.nanoTime();
                    if(mode==2){
                        if(!nativeModel.batchContours(nativeModel.selected(),batch))throw new AssertionError("native unavailable");
                        for(int i=0;i<=n;i++)sink^=Float.floatToRawIntBits(batch[i*98+37]);
                    }else {
                        for(int i=0;i<n;i++){
                            if(mode==0)legacy.contour(i,0,scratch);else candidate.contour(i,0,scratch);
                            sink^=Float.floatToRawIntBits(scratch[37]);
                        }
                        if(mode==0)legacy.contour(legacy.selected(),.09f,scratch);
                        else candidate.contour(candidate.selected(),.09f,scratch);
                        sink^=Float.floatToRawIntBits(scratch[37]);
                    }
                    long d=System.nanoTime()-start;
                    if(frame>=0)times[mode][frame]=d;
                }
            }
            String[] names={"java_exact","java_cached","rust_batch_jni"};
            for(int m=0;m<3;m++){
                Arrays.sort(times[m]);
                System.out.printf(Locale.ROOT,"n=%d mode=%s median_us=%.3f p95_us=%.3f%n",
                    n,names[m],times[m][samples/2]/1000.0,times[m][samples*95/100]/1000.0);
            }
        }
    }
    public static void main(String[] args) throws Exception {
        if(args.length==0){fallback();return;}
        System.load(args[0]);
        if(args.length==1)parity();else if(args[1].equals("fallback"))fallback();else timing();
    }
}
