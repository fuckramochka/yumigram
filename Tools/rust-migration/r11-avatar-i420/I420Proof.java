package org.telegram.ui.Components.voip;
import java.nio.*;
import java.util.*;

public final class I420Proof {
    static volatile int sink;
    static long checks;
    record Planes(ByteBuffer y,ByteBuffer u,ByteBuffer v,int sy,int su,int sv) {}

    static void split(int[] argb,int w,int h,Planes p){
        AvatarI420Kernel.convert(argb,w,h,p.y,p.u,p.v,p.sy,p.su,p.sv,false);
    }

    static Planes planes(int w,int h,int pad,boolean direct){
        int cw=(w+1)/2,ch=(h+1)/2,sy=w+pad,su=cw+pad,sv=cw+pad*2;
        int yLen=sy*(h-1)+w,uLen=su*(ch-1)+cw,vLen=sv*(ch-1)+cw;
        ByteBuffer whole=direct?ByteBuffer.allocateDirect(yLen+uLen+vLen):ByteBuffer.allocate(yLen+uLen+vLen);
        for(int i=0;i<whole.capacity();i++)whole.put(i,(byte)0x67);
        ByteBuffer y=whole.slice(0,yLen),u=whole.slice(yLen,uLen),v=whole.slice(yLen+uLen,vLen);
        return new Planes(y,u,v,sy,su,sv);
    }

    static int[] image(int w,int h,int pattern,long seed){
        Random r=new Random(seed);int[] out=new int[w*h];
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){
            out[y*w+x]=switch(pattern){
                case 0->0xff1b1f23;case 1->0xffffffff;case 2->0;case 3->0xffff0000;
                case 4->0xff00ff00;case 5->0xff0000ff;
                case 6->((x+y)&1)==0?0x00ffffff:0xff000000;
                default->r.nextInt();
            };
        }
        return out;
    }

    static void exact(ByteBuffer a,ByteBuffer b){
        if(a.capacity()!=b.capacity())throw new AssertionError("capacity");
        for(int i=0;i<a.capacity();i++){if(a.get(i)!=b.get(i))throw new AssertionError("mismatch "+i+" "+a.get(i)+" "+b.get(i));checks++;}
    }
    static void compare(Planes a,Planes b){exact(a.y,b.y);exact(a.u,b.u);exact(a.v,b.v);}

    static void parity(){
        Random random=new Random(8713);
        for(int i=0;i<1000;i++){
            int w=1+random.nextInt(128),h=1+random.nextInt(128),pad=random.nextInt(8);
            int[] px=image(w,h,i%8,i);
            Planes a=planes(w,h,pad,true),b=planes(w,h,pad,true),c=planes(w,h,pad,true);
            AvatarI420Legacy.convert(px,w,h,a.y,a.u,a.v,a.sy,a.su,a.sv);
            split(px,w,h,b);
            if(!AvatarI420Kernel.nativeConvert(px,w,h,c.y,c.u,c.v,c.sy,c.su,c.sv))throw new AssertionError("declined");
            compare(a,b);compare(a,c);
        }
        for(int pattern=0;pattern<8;pattern++){
            int w=640,h=360;int[] px=image(w,h,pattern,pattern);
            Planes a=planes(w,h,0,true),b=planes(w,h,0,true),c=planes(w,h,0,true);
            AvatarI420Legacy.convert(px,w,h,a.y,a.u,a.v,a.sy,a.su,a.sv);
            split(px,w,h,b);
            if(!AvatarI420Kernel.nativeConvert(px,w,h,c.y,c.u,c.v,c.sy,c.su,c.sv))throw new AssertionError("declined");
            compare(a,b);compare(a,c);
        }
        int[] px=image(4,4,3,0);Planes p=planes(4,4,0,true);
        if(AvatarI420Kernel.nativeConvert(px,4,4,p.y,p.y,p.v,p.sy,p.su,p.sv)
            ||AvatarI420Kernel.nativeConvert(px,4,4,p.y.asReadOnlyBuffer(),p.u,p.v,p.sy,p.su,p.sv)
            ||AvatarI420Kernel.nativeConvert(px,4,4,p.y,ByteBuffer.allocate(4),p.v,p.sy,p.su,p.sv))throw new AssertionError("bad output accepted");
        p.y.limit(15);
        if(AvatarI420Kernel.nativeConvert(px,4,4,p.y,p.u,p.v,p.sy,p.su,p.sv))throw new AssertionError("short limit");
        p.y.limit(p.y.capacity());
        compare(p,planes(4,4,0,true));
        System.out.println("PASS "+checks+" exact Y/U/V bytes and untouched stride padding/invalid output");
    }

    static void timing(){
        int w=640,h=360;int[] px=image(w,h,7,111);var p=planes(w,h,0,true);
        long[][] times=new long[3][301];int[] order={0,1,2};Random r=new Random(191);
        for(int i=-400;i<301;i++){
            for(int j=2;j>0;j--){int k=r.nextInt(j+1),v=order[k];order[k]=order[j];order[j]=v;}
            for(int m:order){long start=System.nanoTime();
                if(m==0)AvatarI420Legacy.convert(px,w,h,p.y,p.u,p.v,p.sy,p.su,p.sv);
                else if(m==1)split(px,w,h,p);
                else if(!AvatarI420Kernel.nativeConvert(px,w,h,p.y,p.u,p.v,p.sy,p.su,p.sv))throw new AssertionError();
                long d=System.nanoTime()-start;sink^=p.y.get(Math.floorMod(i,w*h));if(i>=0)times[m][i]=d;
            }
        }
        for(int m=0;m<3;m++){Arrays.sort(times[m]);System.out.printf(Locale.ROOT,"backend=%d median_ms=%.4f p95_ms=%.4f%n",m,times[m][150]/1e6,times[m][285]/1e6);}
    }
    static void cold(int mode){
        int w=640,h=360;var p=planes(w,h,0,true);int[] px=image(w,h,7,11);
        long st=System.nanoTime();
        if(mode==0)AvatarI420Legacy.convert(px,w,h,p.y,p.u,p.v,p.sy,p.su,p.sv);
        else if(mode==1)split(px,w,h,p);
        else if(!AvatarI420Kernel.nativeConvert(px,w,h,p.y,p.u,p.v,p.sy,p.su,p.sv))throw new AssertionError();
        long elapsed=System.nanoTime()-st;
        System.out.printf(Locale.ROOT,"cold backend=%d ms=%.4f%n",mode,elapsed/1e6);
    }
    static void fallback(boolean qa){
        int w=640,h=360;int[] px=image(w,h,7,91);
        Planes a=planes(w,h,0,true),b=planes(w,h,0,true);
        AvatarI420Legacy.convert(px,w,h,a.y,a.u,a.v,a.sy,a.su,a.sv);
        AvatarI420Kernel.convert(px,w,h,b.y,b.u,b.v,b.sy,b.su,b.sv,qa);
        compare(a,b);
        System.out.println("PASS "+checks+" fallback bytes qa="+qa);
    }
    public static void main(String[]args){
        if(!args[0].equals("missing"))System.load(args[0]);
        if(args.length==1)parity();
        else if(args[1].equals("warm"))timing();
        else if(args[1].equals("fallback"))fallback(true);
        else if(args[1].equals("off"))fallback(false);
        else cold(Integer.parseInt(args[1]));
    }
}
