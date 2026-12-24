#!/usr/bin/env python3
"""Exact Java draw extent plus extracted AGSL halo expressions (synthetic CPU; no GPU)."""
from pathlib import Path
from types import SimpleNamespace as Vec
import math,re,sys,tempfile,subprocess
root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[2]
src=(root/'TMessagesProj/src/main/java/org/telegram/ui/Stars/ProfileGiftsView.java').read_text()
def block(s,at):
 a=s.index('{',at); e=a+1; depth=1
 while depth:
  depth+=(s[e]=='{')-(s[e]=='}');e+=1
 return s[a:e]
a=src.index('private void drawDropShader(')
method=src[a:src.index('{',a)]+block(src,a)
harness=r'''
class Color {
 static int red(int c){return (c>>16)&255;}static int green(int c){return (c>>8)&255;}static int blue(int c){return c&255;}
}
class Paint{}
class RuntimeShader{
 float bodyExtent=Float.NaN;
 void setFloatUniform(String k,float... v){if(k.equals("bodyExtent"))bodyExtent=v[0];}
}
class Canvas{
 float left,top,right,bottom;int count;
 void drawRect(float l,float t,float r,float b,Paint p){left=l;top=t;right=r;bottom=b;count++;}
}
class GiftHaloCheck{
 static int checks;
 Paint profileGiftDropPaint=new Paint();
 METHOD
 void check(boolean ok,String s){checks++;if(!ok)throw new AssertionError(s);}
 void run(){
  for(float density:new float[]{1f,1.25f,1.5f,2f,2.625f,3f,3.5f,4f})
   for(float r:new float[]{.03f,.1f,.5f,1f,4f,12f,27f,45f,81f})
    for(float sx:new float[]{.5f,1f,1.25f,1.52f})
     for(float sy:new float[]{.5f,1f,1.25f,1.52f})
      for(float pull:new float[]{0f,.1f,.55f}) {
       float radius=r*density,px=radius*pull,py=radius*pull*.1f;
       float stretch=Math.max(.5f,Math.max(sx,sy));
       float base=radius*stretch*(1.08f+Math.min((float)Math.hypot(px,py)/radius*.45f,.36f));
       float haloWidth=Math.max(2f,Math.min(radius*.12f,4.5f));
       float expectedPad=Math.min(haloWidth*5f*stretch,base);
       for(float layer:new float[]{0f,1f}) {
         Canvas c=new Canvas();RuntimeShader s=new RuntimeShader();
         drawDropShader(c,s,0,0,radius,sx,sy,0,0xff7a52c4,0,0,1,0,1,0,0,0,0,px,py,0,0,layer);
         float extent=layer==0?base+expectedPad:base;
         check(c.count==1,"single draw pass");
         check(Math.abs(c.right-extent)<.001f&&Math.abs(c.bottom-extent)<.001f&&Math.abs(c.left+extent)<.001f&&Math.abs(c.top+extent)<.001f,"body extent/front exact radius="+radius+" layer="+layer+" actual="+c.right+" expected="+extent);
         check(c.right<=base*2+.001f,"bounded area");
         check(Math.abs(s.bodyExtent-base)<.001f,"original geometry limit sent to shader");
       }
      }
  System.out.println("PASS "+checks+" exact Java draw extent/front/one pass/bounded overdraw checks");
 }
 public static void main(String[] args){new GiftHaloCheck().run();}
}
'''.replace('METHOD',method)
with tempfile.TemporaryDirectory() as t:
 f=Path(t)/'GiftHaloCheck.java';f.write_text(harness)
 subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-d',t,str(f)],check=True)
 subprocess.run(['java','-cp',t,'GiftHaloCheck'],check=True)
# Execute the actual scalar AGSL lines as scalar CPU expressions. For geometry, model original
# deformation to supply edge/mask; the unchanged body/front formulas are source assertions only.
lines=re.findall(r'"([^"\n]*?)\\n"',src)
def statement(name):
 found=[l.strip() for l in lines if l.strip().startswith('float '+name+' = ')]
 assert len(found)==1,(name,found)
 return found[0].split('=',1)[1].strip().rstrip(';')
def smoothstep(a,b,x):
 x=max(0.,min(1.,(x-a)/(b-a)))
 return x*x*(3.-2.*x)
def clamp(x,a,b):return max(a,min(x,b))
allowed=dict(max=max,min=min,abs=abs,exp=math.exp,clamp=clamp,smoothstep=smoothstep)
def formula(name,scope):
 return eval(statement(name),{"__builtins__":{}},dict(allowed,**scope))
halo_lines=[l.strip().split('*=',1)[1].strip().rstrip(';') for l in lines if l.strip().startswith('halo *=')]
assert len(halo_lines)==2
assert 'float3 bodyColor = body * bodyMask + tint.rgb * halo;' in src
assert 'float alpha = (bodyAlpha * bodyMask + halo) * opacity;' in src
assert 'return half4(half3(color * mask * opacity), half(alpha));' in src # front
def distance_mask(x,y,r,sx,sy,px,py,rotation,flow,wobble,sqx,sqy):
 c,s=math.cos(rotation),math.sin(rotation)
 qx=(c*x+s*y)/r/sx;qy=(-s*x+c*y)/r/sy
 ux=(c*px+s*py)/r/sx;uy=(-s*px+c*py)/r/sy
 vx=(c*sqx+s*sqy)/sx;vy=(-s*sqx+c*sqy)/sy
 pull=math.hypot(ux,uy); wx,wy=(ux/pull,uy/pull) if pull>.01 else (1.,0.)
 side=(-wy,wx);st=min(pull,.8);along=1+.7*st;across=1+.3*st
 a=(qx*wx+qy*wy-.45*pull)/along;a-=.12*st*a*a
 b=(qx*side[0]+qy*side[1])*across
 qx=a*wx+b*side[0];qy=a*wy+b*side[1]
 ju=(1-.24*st*a)/along;jv=across
 dent=math.hypot(vx,vy)
 if dent>.001:
  tx,ty=vx/dent,vy/dent;bump=smoothstep(.2,1.,qx*tx+qy*ty)
  qx+=tx*dent*(1.6*bump)-qx*dent*.25
  qy+=ty*dent*(1.6*bump)-qy*dent*.25
 angle=math.atan2(qy,qx)
 edgeRadius=1+wobble*(.050*math.sin(2*angle+flow*.9)+.032*math.sin(3*angle-flow*1.3+1)+.008*math.sin(4*angle+flow*1.7+2))
 d=math.hypot(qx,qy);nx,ny=(qx/d,qy/d) if d>1e-3 else (0.,-1.)
 grad=max(math.hypot((nx*wx+ny*wy)*ju,(nx*side[0]+ny*side[1])*jv),.3)
 edge=(d-edgeRadius)/grad
 # synthetic non-zero anti-alias coverage; GPU fwidth is not claimed.
 mask=1-smoothstep(-.012,.012,edge)
 return edge,mask
checks=0
def check(x,msg):
 global checks;checks+=1
 assert x,msg
for density in (1.,1.5,2.,3.,4.):
 for rad in (.03,.1,.5,1.,4.,12.,27.,81.):
  r=rad*density
  for sx,sy in ((1.,1.),(1.52,1.),(1.,1.52),(1.52,1.52)):
   for pull,rot,squash,wobble in ((0.,0.,0.,0.),(.2,.4,.1,1.05),(.55,1.1,.3,1.4)):
    px=r*pull;py=r*pull*.1
    base=r*max(sx,sy)*(1.08+min(math.hypot(px,py)/r*.45,.36))
    for glow in (0.,.3,.8,1.):
     scope=dict(uRadius=r,stretch=Vec(x=sx,y=sy),bodyExtent=base,glow=glow,center=Vec(x=0.,y=0.))
     scope['haloWidth']=formula('haloWidth',scope)
     scope['haloPadding']=formula('haloPadding',scope)
     scope['haloExtent']=formula('haloExtent',scope)
     ext=scope['haloExtent']
     check(base<ext<=base*2+1e-9,"positive bounded old→halo draw extent")
     for x,y in ((ext,0.),(-ext,0.),(0.,ext),(0.,-ext),(ext,ext),(ext-.02*scope['haloPadding'],0.),(0.,0.),(base*.99,0.),(base*1.001,0.),(base*1.05,0.)):
      scope['p']=Vec(x=x,y=y)
      scope['edge'],scope['mask']=distance_mask(x,y,r,sx,sy,px,py,rot,0.7,wobble,squash,0.)
      scope['screenDistance']=formula('screenDistance',scope)
      halo=formula('halo',scope)
      for h in halo_lines:halo*=eval(h,{"__builtins__":{}},dict(allowed,**scope))
      check(halo>=0. and math.isfinite(halo),"finite nonnegative halo")
      if abs(scope['screenDistance']-ext)<1e-10:check(abs(halo)<1e-10,"halo exactly zero at rectangle edges")
      if scope['edge']*r>=5*scope['haloWidth']:check(abs(halo)<1e-10,"halo zero at native distance cutoff")
      # Interpret exact ternary expression preserving the prior solid body clip.
      expr=statement('bodyMask')
      assert expr=='screenDistance <= bodyExtent ? mask : 0.0'
      body_mask=scope['mask'] if scope['screenDistance']<=scope['bodyExtent'] else 0.
      check(body_mask==(scope['mask'] if scope['screenDistance']<=base else 0.),"old body mask preserved; extra region halo only")
# Exact synthetic rest edge: old rect abruptly drops nonzero halo; new body extends with smooth cutoff.
r=27.;base=r*1.08;w=r*.12
old=math.exp(-(base-r)/w)*.18
assert old>.09
print("PASS",checks,"extracted AGSL scalar halo/radial cutoff/padded-edge/body-mask checks; rest old edge alpha",round(old,4))
