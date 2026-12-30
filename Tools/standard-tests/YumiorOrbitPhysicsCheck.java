import org.telegram.ui.Components.yumior.YumiorOrbitPhysics;
import java.util.Random;

/** Exercises the real engine without Android classes or fake implementation. */
public final class YumiorOrbitPhysicsCheck {
    private static int assertions;
    private static void check(boolean condition,String name){assertions++;if(!condition)throw new AssertionError(name);}
    private static void near(float a,float b,float e,String name){check(Math.abs(a-b)<=e,name+" "+a+" != "+b);}
    private static void step(YumiorOrbitPhysics m,int n,float dt){for(int i=0;i<n;i++)m.step(dt);}
    private static float angle(float a){return (float)Math.atan2(Math.sin(a),Math.cos(a));}
    private static float offset(YumiorOrbitPhysics.Pose p){return (float)Math.hypot(p.x-p.homeX,p.y-p.homeY);}
    private static void wellformed(YumiorOrbitPhysics m){
        float[] c=new float[98];
        for(int i=0;i<m.count();i++){
            YumiorOrbitPhysics.Pose p=m.pose(i);
            check(Float.isFinite(p.x)&&Float.isFinite(p.y)&&Float.isFinite(p.size)&&Float.isFinite(p.zoom)&&Float.isFinite(p.angle),"finite geometry");
            check(p.index==i,"stable identity");check(p.zoom>0&&p.size>0,"positive size");
            m.contour(i,0,c);for(float v:c)check(Float.isFinite(v),"finite shape");near(c[0],c[96],0,"contour X closure");near(c[1],c[97],0,"contour Y closure");
        }
    }
    public static void main(String[] args){
        YumiorOrbitPhysics m=new YumiorOrbitPhysics(7,2);m.resize(390,228,300);
        YumiorOrbitPhysics.Pose same=m.pose(2);
        near(same.angle,(float)Math.PI/2,.001f,"front initial");
        float a=same.angle;step(m,120,1f/120);near(angle(same.angle-a),.35f,.001f,"true cruise");
        check(m.selected()==2&&m.pose(2)==same,"stable model identity");
        m.begin(2);float held=same.angle,other=m.pose(1).angle;step(m,60,1f/60);near(angle(same.angle-held),0,.0001f,"held phase freeze");near(angle(m.pose(1).angle-other),.35f,.001f,"neighbor cruise");
        m.drag(0,90);check(same.held&&offset(same)>35,"real pull");float[] before=new float[98],after=new float[98];m.contour(2,0,before);step(m,6,1f/60);m.contour(2,0,after);
        float difference=0;for(int i=0;i<98;i++)difference+=Math.abs(before[i]-after[i]);check(difference>1,"real membrane deformation");
        m.release(50,800,false);check(!same.held&&same.returning,"release enters spring");
        float maxNeighbor=0;for(int i=0;i<360;i++){m.step(1f/60);for(int j=0;j<m.count();j++)if(j!=2)maxNeighbor=Math.max(maxNeighbor,offset(m.pose(j)));}
        check(maxNeighbor>1,"collision moves neighbor");check(offset(same)<1,"settles on moving home");
        m.beginSpin();m.spinBy(120);float spinAngle=same.angle;m.endSpin(1200,false);int selected=m.selected();step(m,60,1f/60);
        check(Math.abs(angle(same.angle-spinAngle))>.4f,"post-release inertial arc");check(m.selected()==selected,"no selection drift after fling");
        m.begin(3);m.drag(0,-90);m.setReducedMotion(true);check(m.pose(3).held,"preserve intended held selection when disabling motion");m.release(0,-1000,false);
        for(int i=0;i<m.count();i++)near(offset(m.pose(i)),0,.0001f,"reduced settles");a=m.pose(3).angle;step(m,120,.016f);near(m.pose(3).angle,a,0,"reduced stationary");m.contour(3,0,before);for(int i=0;i<98;i+=2)near((float)Math.hypot(before[i],before[i+1]),1,.0001f,"reduced ordinary round membrane");
        m.select(3,true);near(m.pose(3).angle,(float)Math.PI/2,.001f,"reduced selection immediate");check(m.hit(m.pose(3).x,m.pose(3).y)==3,"front hit");check(m.hit(-500,-500)==-1,"empty never hit");
        m.setReducedMotion(false);m.begin(3);m.drag(75,80);m.stop();check(!m.pose(3).held&&!m.pose(3).returning,"detach cancels");near(offset(m.pose(3)),0,0,"detach settle");
        Random random=new Random(123);for(int n=1;n<=12;n++){
            m=new YumiorOrbitPhysics(n,n/2);
            for(int k=0;k<300;k++){
                switch(random.nextInt(9)){
                    case 0:m.resize(320+random.nextInt(200),150+random.nextInt(150),400);break;
                    case 1:m.begin(random.nextInt(n));m.drag(random.nextFloat()*500-250,random.nextFloat()*500-250);break;
                    case 2:m.release(random.nextFloat()*5000-2500,random.nextFloat()*5000-2500,random.nextBoolean());break;
                    case 3:m.beginSpin();m.spinBy(random.nextFloat()*1000-500);m.endSpin(random.nextFloat()*3000-1500,random.nextBoolean());break;
                    case 4:m.setReducedMotion(random.nextBoolean());break;
                    case 5:m.select(random.nextInt(n),random.nextBoolean());break;
                    case 6:m.stop();break;
                    default:step(m,3,random.nextFloat()*1.5f);break;
                }
                wellformed(m);
            }
        }
        System.out.println("PASS "+assertions+" actual engine assertions; pure Java17; no Android rendering/device claim");
    }
}
