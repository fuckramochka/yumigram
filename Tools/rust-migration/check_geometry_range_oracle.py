#!/usr/bin/env python3
"""Exact Java stateless profile geometry and stream budget arithmetic oracle.

No JNI, no full pose/settling or real FileLoader/Media3 ownership evidence.
"""
import math
import os
import pathlib
import random
import subprocess
import tempfile

R = pathlib.Path(__file__).resolve().parents[2]
REV = "95edd4fe34b30ccc1e70583fba4dc9f607b48f76"
J = "TMessagesProj/src/main/java/org/telegram/"
def source(p):
    return subprocess.check_output(["git","show",f"{REV}:{J}{p}"],cwd=R,text=True)
orbit = source("ui/Stars/ProfileGiftOrbit.java")
view = source("ui/Stars/ProfileGiftsView.java")
stream = source("messenger/FileStreamLoadOperation.java")
# Bind fixture snippets to actual exact source, not a manually invented formula.
base = view[view.index("final float baseAngle ="):].split(";",1)[0] + ";"
assert "final float baseAngle = .6f + orbitSlot" in base
assert "if (dataSpec.position < 0 || dataSpec.position > document.size)" in stream
first = stream[stream.index("bytesRemaining = document.size - dataSpec.position;"):]
first = first[:first.index("opened = true;")]
final = stream[stream.index("bytesRemaining = Math.max(0, currentFile.length() - currentOffset);"):]
final = final[:final.index("}",final.index("bytesRemaining = Math.min"))+1]
limit = "int length = (int) Math.min(readLength, bytesRemaining);"
assert limit in stream
# Adapt only owner-bound names to pure synthetic inputs.
first = first.replace("document.size","size").replace("dataSpec.position","pos").replace("C.LENGTH_UNSET","-1")
final = final.replace("currentFile.length()","size").replace("C.LENGTH_UNSET","-1")

JAVA = f'''
package org.telegram.ui.Stars;
import java.util.*;
import java.io.*;
import java.lang.reflect.*;
public class GeometryRangeOracle {{
 static long initial(long size,long pos,long requestedLength) {{
   if(pos<0||pos>size)return -999;
   long bytesTransferred=0,bytesRemaining;
   {first}
   return bytesRemaining;
 }}
 static long finalized(long size,long currentOffset,long requestedLength,long bytesTransferred) {{
   long bytesRemaining;
   {final}
   return bytesRemaining;
 }}
 static int limit(int readLength,long bytesRemaining){{ {limit} return length; }}
 static float baseAngle(int orbitPosition){{int orbitSlot=orbitPosition%3;{base}return baseAngle;}}
 public static void main(String[] ignored) throws Exception {{
    BufferedReader br=new BufferedReader(new InputStreamReader(System.in));
    Method rp=ProfileGiftOrbit.class.getDeclaredMethod("ringPoint",ProfileGiftOrbit.Ring.class,double.class,double[].class);
    rp.setAccessible(true); ProfileGiftOrbit o=new ProfileGiftOrbit();
    for(String line;(line=br.readLine())!=null;) {{
      String[] t=line.split(" ");
      if(t[0].equals("G")) {{
        int ring=Integer.parseInt(t[1]), pos=Integer.parseInt(t[2]);
        o.scale=Double.parseDouble(t[3]);o.centerX=Double.parseDouble(t[4]);o.centerY=Double.parseDouble(t[5]);
        double angle=Double.parseDouble(t[6]),p[]=new double[3];float[] ext=new float[2];
        rp.invoke(o,ProfileGiftOrbit.RINGS[ring],angle,p);o.ringsExtent(ext);
        System.out.println("G "+ProfileGiftOrbit.ringIndex(pos)+" "+ProfileGiftOrbit.crowdScale(pos)+" "+
          Float.floatToIntBits(baseAngle(pos))+" "+p[0]+" "+p[1]+" "+p[2]+" "+ext[0]+" "+ext[1]);
      }} else {{
        long size=Long.parseLong(t[1]), pos=Long.parseLong(t[2]), req=Long.parseLong(t[3]), n=Long.parseLong(t[4]);
        int read=Integer.parseInt(t[5]); long rem=initial(size,pos,req),fin=finalized(size,pos,req,n);
        System.out.println("R "+rem+" "+fin+" "+(fin<=0?0:limit(read,fin)));
      }}
    }}
 }}
}}
'''
RUST = r'''
#[path="GEOMETRY_PATH"] mod geometry;
#[path="RANGE_PATH"] mod range_math;
use std::io::{self,BufRead};
fn main() {
 for line in io::stdin().lock().lines() {
  let line=line.unwrap(); let t:Vec<_>=line.split_ascii_whitespace().collect();
  if t[0]=="G" {
    let ring:usize=t[1].parse().unwrap();let pos:usize=t[2].parse().unwrap();
    let s=t[3].parse().unwrap();let x=t[4].parse().unwrap();let y=t[5].parse().unwrap();
    let angle=t[6].parse().unwrap();
    let p=geometry::ring_point(geometry::RINGS[ring],angle,s,x,y);
    let e=geometry::rings_extent(&geometry::RINGS,s,x,y);
    println!("G {} {} {} {} {} {} {} {}",geometry::ring_index(pos),geometry::crowd_scale(pos),(geometry::base_angle(pos) as f32).to_bits() as i32,p.0,p.1,p.2,f64::from(e.0),f64::from(e.1));
  } else {
    let s:u64=t[1].parse().unwrap();let p:u64=t[2].parse().unwrap();let req:i64=t[3].parse().unwrap();
    let n:u64=t[4].parse().unwrap();let read:usize=t[5].parse().unwrap();
    let cap=if req==-1{None}else{Some(req as u64)};
    let rem=range_math::initial_remaining(s,p,cap).map(|x|x as i64).unwrap_or(-999);
    let fin=range_math::finalized_remaining(s,p,cap,n);
    println!("R {} {} {}",rem,fin,range_math::read_limit(read,fin));
  }
 }
}
'''
rng=random.Random(260103)
rows=[]
for i in range(4096):
    rows.append(f"G {i%3} {rng.randrange(10000)} {rng.uniform(.1,2.5)} {rng.uniform(-500,1000)} {rng.uniform(-500,1000)} {rng.uniform(-math.pi*100,math.pi*100)}")
for size in [0,1,10,100,2147483647,2**40,2**63-2]:
    for pos in sorted({0,size//2,size,size+1}):
        for req in [-1,0,1,100,2**31,2**63-1]:
            for transferred in sorted({0,1,100,max(0,req),max(0,req-1),2**63-1}):
                rows.append(f"R {size} {pos} {req} {transferred} {rng.randrange(2**31)}")
with tempfile.TemporaryDirectory(prefix="geometry-range-oracle-") as td0:
    td=pathlib.Path(td0)
    (td/"ProfileGiftOrbit.java").write_text(orbit)
    (td/"ProfileMusicPulseSource.java").write_text("package org.telegram.ui.Stars; final class ProfileMusicPulseSource { double on; Music music; double ripple(double x){return 0;} static class Music { double beat,bass,energy; } }")
    (td/"GeometryRangeOracle.java").write_text(JAVA)
    cp=[os.environ.get("JAVAC","javac"),"-d",str(td),str(td/"ProfileGiftOrbit.java"),str(td/"ProfileMusicPulseSource.java"),str(td/"GeometryRangeOracle.java")]
    subprocess.run(cp,check=True)
    sr=R/"TMessagesProj/jni/yumi-core/src"
    (td/"oracle.rs").write_text(RUST.replace("GEOMETRY_PATH",str(sr/"geometry.rs")).replace("RANGE_PATH",str(sr/"range_math.rs")))
    subprocess.run([os.environ.get("RUSTC","rustc"),"--edition=2024",str(td/"oracle.rs"),"-o",str(td/"oracle")],check=True)
    inp="\n".join(rows)+"\n"
    a=subprocess.check_output([os.environ.get("JAVA","java"),"-cp",str(td),"org.telegram.ui.Stars.GeometryRangeOracle"],input=inp,text=True).splitlines()
    b=subprocess.check_output([str(td/"oracle")],input=inp,text=True).splitlines()
    assert len(a)==len(b)==len(rows)
    geom=ran=negative=0
    max_error=0.0
    for inp,j,r in zip(rows,a,b):
        j=j.split();r=r.split()
        if j[0]=="G":
            assert j[1]==r[1] and j[3]==r[3],(inp,j,r)
            assert math.isclose(float(j[2]),float(r[2]),rel_tol=0,abs_tol=1e-12)
            for x,y in zip(j[4:7],r[4:7]):
                max_error=max(max_error,abs(float(x)-float(y)))
                assert math.isclose(float(x),float(y),rel_tol=1e-12,abs_tol=1e-10),(inp,j,r)
            for x,y in zip(j[7:],r[7:]):
                # Java prints round-trippable decimal float; Rust prints f64 of f32.
                assert math.isclose(float(x),float(y),rel_tol=2e-7,abs_tol=2e-6),(inp,j,r)
            geom+=1
        else:
            assert j[1]==r[1] and j[3]==r[3],(inp,j,r)
            if int(j[2])<0:
                assert int(r[2])==0 # exact visible EOF, different internal signed value
                negative+=1
            else: assert j[2]==r[2],(inp,j,r)
            ran+=1
    print(f"PASS {geom} stateless exact Java profile geometry cases; max ring-point abs error {max_error:.3g} dp")
    print(f"PASS {ran} stream budget/read-decision cases; {negative} over-transfer cases clamp a negative internal budget to zero (EOF unchanged)")
