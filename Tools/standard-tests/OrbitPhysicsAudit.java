package org.telegram.ui.Components.yumior;
import java.lang.reflect.Field;

public final class OrbitPhysicsAudit {
    static int checks;
    static void yes(boolean pass,String reason) { checks++; if(!pass) throw new AssertionError(reason); }
    static void near(double actual,double expected,double tolerance,String reason) {
        yes(Double.isFinite(actual)&&Math.abs(actual-expected)<=tolerance,
            reason+" actual="+actual+" expected="+expected+" tolerance="+tolerance);
    }
    static float wrap(float a){return (float)Math.atan2(Math.sin(a),Math.cos(a));}
    static void nearAngle(float a,float b,float t,String reason){near(wrap(a-b),0,t,reason);}
    static float f(Object obj,String name)throws Exception{
        Field field=obj.getClass().getDeclaredField(name);field.setAccessible(true);return field.getFloat(obj);
    }
    static Object body(YumiorOrbitPhysics e,int i)throws Exception{
        Field field=e.getClass().getDeclaredField("bodies");field.setAccessible(true);return ((Object[])field.get(e))[i];
    }
    static YumiorOrbitPhysics fresh(int n,int selected){YumiorOrbitPhysics e=new YumiorOrbitPhysics(n,selected);e.resize(390,228,300);return e;}
    static void bodyFinite(YumiorOrbitPhysics e,int i,float[] contour) {
        YumiorOrbitPhysics.Pose p=e.pose(i);
        for(float x:new float[]{p.angle,p.x,p.y,p.size,p.zoom,p.depth,p.homeX,p.homeY})
            yes(Float.isFinite(x),"finite pose");
        yes(p.size>0&&p.zoom>0,"positive geometry");
        e.contour(i,0,contour);
        yes(contour[0]==contour[96]&&contour[1]==contour[97],"closed contour");
        for(float x:contour)yes(Float.isFinite(x)&&Math.abs(x)<10,"finite bounded contour");
    }
    static double displacement(YumiorOrbitPhysics.Pose p){return Math.hypot(p.x-p.homeX,p.y-p.homeY);}
    public static void main(String[] args)throws Exception {
        // One real compiled Java class; no simulated source or alternate implementation.
        float[] contour=new float[98];
        for(int hz:new int[]{30,60,90,120})for(int n:new int[]{1,4,7}) {
            YumiorOrbitPhysics e=fresh(n,n-1);
            float[] before=new float[n];
            for(int i=0;i<n;i++)before[i]=e.pose(i).angle;
            nearAngle(e.pose(n-1).angle,(float)Math.PI/2,0.00001f,"selected front at initialization");
            for(int k=0;k<2*hz;k++)e.step(1f/hz);
            for(int i=0;i<n;i++)nearAngle(e.pose(i).angle,before[i]+.7f,.0003f,".35 rad/s at "+hz+" Hz");
            yes(e.selected()==n-1,"idle does not alter selected identity");
            e.begin(n-1);float held=e.pose(n-1).angle;float free=e.pose(0).angle;
            for(int k=0;k<hz;k++)e.step(1f/hz);
            nearAngle(e.pose(n-1).angle,held,.00001f,"held phase frozen");
            if(n>1)nearAngle(e.pose(0).angle,free+.35f,.0003f,"other body still cruises");
            e.drag(0,80);float x=e.pose(n-1).x,y=e.pose(n-1).y;
            e.release(120,-50,false);
            near(e.pose(n-1).x,x,.0001,"release no horizontal teleport");
            near(e.pose(n-1).y,y,.0001,"release no vertical teleport");
            for(int k=0;k<hz*8;k++)e.step(1f/hz);
            yes(displacement(e.pose(n-1))<1,"return settles within 1dp");
            yes(!e.pose(n-1).held&&!e.pose(n-1).returning,"transient retired");
            yes(e.selected()==n-1,"release keeps exact logical selection");
        }
        YumiorOrbitPhysics e=fresh(7,0);
        e.beginSpin();e.spinBy(-165);e.endSpin(-350,false);
        int selected=e.selected();
        float angle=e.pose(0).angle,spinVelocity=f(e,"spinVelocity");
        e.step(.016f);
        near(f(e,"spinVelocity"),spinVelocity*Math.exp(-.016/.55),.0001,"global fling decay");
        float d=wrap(e.pose(0).angle-angle);
        yes(Math.abs(d)>.35*.016,"fling displaces beyond cruise");
        e.step(60);yes(Math.abs(wrap(e.pose(0).angle-angle))<1,"long frame is capped");
        for(int i=0;i<600;i++)e.step(.016f);
        yes(e.selected()==selected,"inertial motion does not toggle selection");
        near(f(e,"spinVelocity"),0,.02,"spin comes to rest");
        e.select(5,false);nearAngle(e.pose(5).angle,(float)Math.PI/2,.0001f,"explicit selection aligns");
        e.setReducedMotion(true);
        angle=e.pose(5).angle;e.step(1f);nearAngle(e.pose(5).angle,angle,.0001f,"reduced motion static");
        e.begin(5);e.drag(0,80);yes(e.pose(5).held,"reduced motion holds");
        e.release(300,300,false);
        yes(!e.pose(5).held&&!e.pose(5).returning&&displacement(e.pose(5))<.001,"reduced release settles now");
        e.contour(5,0,contour);
        for(int i=0;i<49;i++)near(Math.hypot(contour[2*i],contour[2*i+1]),1,.0001,"reduced contour circle");
        e.setReducedMotion(false);
        e.begin(5);e.drag(0,-100); e.step(.016f);e.contour(5,0,contour);
        float minX=99,maxX=-99,minY=99,maxY=-99;
        for(int i=0;i<49;i++){minX=Math.min(minX,contour[2*i]);maxX=Math.max(maxX,contour[2*i]);minY=Math.min(minY,contour[2*i+1]);maxY=Math.max(maxY,contour[2*i+1]);}
        yes(maxY-minY>(maxX-minX)*1.12,"pulled liquid shape extends along pull, not rigid circle");
        e.release(0,0,true);
        e.stop();
        for(int i=0;i<7;i++)yes(displacement(e.pose(i))<.001&&!e.pose(i).held&&!e.pose(i).returning,"stop retires all");
        e.begin(0);e.drag(0,80);e.resize(320,166,230);
        yes(!e.pose(0).held,"resize cancels hold");
        // Exercise varied widths/heights, invalid elapsed and long stalls, repeated drag/release.
        for(int width:new int[]{240,320,360,390,430,480}) {
            e=fresh(7,0);e.resize(width,166,238);
            for(int turn=0;turn<12;turn++){
                e.begin(turn%7);e.drag(turn%2==0?-10000:10000,turn%2==0?7000:-7000);
                e.release(turn%2==0?1500:-1500,900,false);
                e.step(Float.NaN);e.step(Float.POSITIVE_INFINITY);e.step(-2f);e.step(400);
                for(int t=0;t<120;t++)e.step(.016f);
                for(int i=0;i<7;i++)bodyFinite(e,i,contour);
            }
            e.stop();
            for(int i=0;i<7;i++)yes(displacement(e.pose(i))<.001,"repeat throw settlement");
            // Resting hit-test relative center: highest actual drawn body wins any overlap.
            for(int t=0;t<40;t++){
                e.step(.0333333f);
                for(int i=0;i<7;i++){
                    YumiorOrbitPhysics.Pose p=e.pose(i);
                    int hit=e.hit(p.x,p.y);
                    yes(hit>=0&&e.drawOrder(hit)>=e.drawOrder(i),"depth-aware center hit");
                    double rx=p.size*p.zoom/2;
                    // This test validates nominal center/bubble rectangle, not a rendered pixel edge.
                    yes(p.x+rx<=width+10 && p.x-rx>=-10,"resting nominal horizontal geometry");
                }
                yes(e.hit(-500,-500)==-1,"far-out blank not grabbed");
            }
        }
        // A deterministic released bubble overlaps neighbors and imparts real offset.
        e=fresh(7,0);e.begin(5);e.drag(0,80);e.release(0,600,false);
        double maxDent=0,maxNeighbor=0;
        for(int k=0;k<100;k++){
            e.step(.016f);
            for(int i=0;i<7;i++){
                if(i!=5)maxNeighbor=Math.max(maxNeighbor,displacement(e.pose(i)));
                Object b=body(e,i);
                maxDent=Math.max(maxDent,Math.hypot(f(b,"dentX"),f(b,"dentY")));
            }
        }
        // Native fixture chooses actual collision orientation; positive dent and neighbor movement verified externally.
        System.out.printf(java.util.Locale.US,"collision max dent %.5f, neighbor displacement %.5fdp%n",maxDent,maxNeighbor);
        yes(maxDent>.1&&maxNeighbor>5,"collision has measured neighbor response");
        System.out.println("PASS "+checks+" native orbit physics checks (actual Java, no Android renderer)");
    }
}
