package org.telegram.ui.Stars;
import java.lang.reflect.*;
import java.util.*;
import java.lang.management.ManagementFactory;
public class OrbitProof {
    static long checks;
    static volatile double sink;
    static void exact(double a,double b,String name) {
        checks++;
        if(Double.doubleToRawLongBits(a)!=Double.doubleToRawLongBits(b)) throw new AssertionError(name+" "+a+" != "+b);
    }
    static void exact(boolean a,boolean b,String n){checks++;if(a!=b)throw new AssertionError(n);}
    static void scalarFields(Object a,Object b)throws Exception {
        for(Field f:a.getClass().getDeclaredFields()){
            if(Modifier.isStatic(f.getModifiers())||!f.getType().isPrimitive())continue;
            Field g=b.getClass().getDeclaredField(f.getName());
            f.setAccessible(true);g.setAccessible(true);
            if(f.getType()==double.class)exact(f.getDouble(a),g.getDouble(b),f.getName());
            else if(f.getType()==float.class)exact(f.getFloat(a),g.getFloat(b),f.getName());
            else {checks++;if(!f.get(a).equals(g.get(b)))throw new AssertionError(f.getName());}
        }
    }
    static void state(ProfileGiftOrbitLegacy a,ProfileGiftOrbit b)throws Exception{
        scalarFields(a,b);
        checks++;if(a.satellites.size()!=b.satellites.size())throw new AssertionError("count");
        for(int j=0;j<a.satellites.size();j++)scalarFields(a.satellites.get(j),b.satellites.get(j));
        exact(a.hasTouch(),b.hasTouch(),"hasTouch");exact(a.isSpinning(),b.isSpinning(),"isSpinning");
        exact(a.isMoving(),b.isMoving(),"isMoving");
        checks++;if((a.holding()==null?0:a.holding().id)!=(b.holding()==null?0:b.holding().id))throw new AssertionError("holding");
    }
    static void bounds(ProfileGiftOrbitLegacy a,ProfileGiftOrbit b){
        float[] x=new float[2],y=new float[2];
        a.ringsExtent(x);b.ringsExtent(y);
        exact(x[0],y[0],"extent W");exact(x[1],y[1],"extent H");
        Arrays.fill(y,9);b.ringsExtent(y);
        exact(x[0],y[0],"extent cache W");exact(x[1],y[1],"extent cache H");
    }
    static void parity()throws Exception{
        Random rng=new Random(171628);
        for(int test=0;test<36;test++){
            var a=new ProfileGiftOrbitLegacy();var b=new ProfileGiftOrbit();
            var pulse=new ProfileMusicPulseSource();pulse.music.recentCount=5;
            int n=1+rng.nextInt(18);
            long[] ids=new long[n];for(int j=0;j<n;j++)ids[j]=j+1;
            a.setIds(ids,true);b.setIds(ids,true);
            a.centerX=b.centerX=180;a.centerY=b.centerY=190;a.scale=b.scale=.8;
            for(int k=0;k<600;k++){
                if(k%23==0){ a.centerX=b.centerX=120+rng.nextDouble()*100;a.centerY=b.centerY=130+rng.nextDouble()*120;a.scale=b.scale=.4+rng.nextDouble()*.6; }
                if(k%63==0){long[] revised=Arrays.copyOf(ids,Math.max(1,n-rng.nextInt(n)));a.setIds(revised,true);b.setIds(revised,true);}
                if(k%63==31){a.setIds(ids,true);b.setIds(ids,true);}
                if(k%17==0){
                    int branch=rng.nextInt(3);var target=a.satellites.get(rng.nextInt(a.satellites.size()));
                    if(branch==0){a.grab(target,k*.016);b.grab(b.find(target.id),k*.016);}
                    else if(branch==1){a.startSpin();b.startSpin();}
                    else {a.cancelTouch();b.cancelTouch();}
                }
                if(k%17==7){ double tx=rng.nextDouble()*200-100,ty=rng.nextDouble()*200-100;a.drag(tx,ty);b.drag(tx,ty); }
                if(k%17==14){ double vx=rng.nextDouble()*3500-1750,vy=rng.nextDouble()*3500-1750; boolean reduced=k%5==0;int r1=a.release(90,40,vx,vy,k*.016,reduced),r2=b.release(90,40,vx,vy,k*.016,reduced);if(r1!=r2)throw new AssertionError("release");}
                if(k%89==0){double cruise=k%2==0?0:.35;a.setCruise(cruise);b.setCruise(cruise);}
                pulse.on=rng.nextDouble();pulse.music.beat=rng.nextDouble();pulse.music.bass=rng.nextDouble();pulse.music.energy=rng.nextDouble();
                for(int j=0;j<5;j++){pulse.music.recentSince[j]=rng.nextDouble()*3;pulse.music.recentAccent[j]=rng.nextDouble();}
                double dt=k%53==0?0:k%11==0?.1:.016;boolean reduced=k%5==0;
                a.step(dt,k*.016,reduced,pulse);b.step(dt,k*.016,reduced,pulse);
                bounds(a,b);state(a,b);
                double hx=rng.nextDouble()*400,hy=rng.nextDouble()*400;
                var ah=a.hit(hx,hy);var bh=b.hit(hx,hy);
                checks++;if((ah==null?0:ah.id)!=(bh==null?0:bh.id))throw new AssertionError("hit");
            }
        }
        var a=new ProfileGiftOrbitLegacy();var b=new ProfileGiftOrbit();
        for(double x:new double[]{0,-0.0,-1,1,Double.MAX_VALUE,Double.POSITIVE_INFINITY,Double.NaN})for(double y:new double[]{0,-0.0,1,Double.NaN})for(double scale:new double[]{0,-0.0,-1,Double.MIN_VALUE,1,Double.NaN,Double.MAX_VALUE}){
            a.centerX=b.centerX=x;a.centerY=b.centerY=y;a.scale=b.scale=scale;bounds(a,b);
        }
        System.out.println("PASS "+checks+" exact old/new state/bounds/gesture/hit checks");
    }
    static void timing() {
        final int n=12;
        var a=new ProfileGiftOrbitLegacy();var b=new ProfileGiftOrbit();
        long[] ids=new long[n];for(int j=0;j<n;j++)ids[j]=j+1;a.setIds(ids,false);b.setIds(ids,false);
        a.centerX=b.centerX=180;a.centerY=b.centerY=190;a.scale=b.scale=.8;
        float[] out=new float[2];
        var bean=(com.sun.management.ThreadMXBean)ManagementFactory.getThreadMXBean();bean.setThreadAllocatedMemoryEnabled(true);
        long tid=Thread.currentThread().getId();
        long[][] time=new long[4][801],alloc=new long[4][801];
        for(int i=-2000;i<801;i++){
            for(int m=0;m<4;m++){
                long allocated=bean.getThreadAllocatedBytes(tid),start=System.nanoTime();
                if(m==0){a.ringsExtent(out);sink=out[1];}
                if(m==1){b.ringsExtent(out);sink=out[1];}
                if(m==2){a.step(.016,i*.016,false,null);a.ringsExtent(out);sink=out[1]+a.satellites.get(0).x;}
                if(m==3){b.step(.016,i*.016,false,null);b.ringsExtent(out);sink=out[1]+b.satellites.get(0).x;}
                long elapsed=System.nanoTime()-start;
                if(i>=0){ time[m][i]=elapsed;alloc[m][i]=bean.getThreadAllocatedBytes(tid)-allocated; }
            }
        }
        for(int m=0;m<4;m++){Arrays.sort(time[m]);Arrays.sort(alloc[m]);System.out.printf(Locale.ROOT,"mode=%d median_us=%.3f p95_us=%.3f allocated_B=%d%n",m,time[m][400]/1000.,time[m][760]/1000.,alloc[m][400]);}
    }
    public static void main(String[]args)throws Exception{parity();timing();}
}
