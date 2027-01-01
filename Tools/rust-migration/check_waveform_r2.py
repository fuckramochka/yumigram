#!/usr/bin/env python3
"""R2 FFI state parity against exact R1 and paired host CPU timing.

Synthetic decoded PCM, identical fixture/ABI call lengths. Not Android PCM decode
or phone performance. Pass --no-bench for correctness-only run.
"""
import argparse
import os
from pathlib import Path
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[2]
REV = "f04ace45b68add2621f5ff475fdb7a090ba56f4c"
SOURCE = "TMessagesProj/jni/yumi-core/src/waveform.rs"
BASE = subprocess.check_output(["git", "show", f"{REV}:{SOURCE}"], cwd=ROOT, text=True)
# Keep all exact R1 implementation text except the two symbol names to link both.
BASE = BASE.replace("yumi_core_waveform_", "r1_waveform_")
HARNESS = r'''
#[path="baseline.rs"] mod baseline;
#[path="candidate.rs"] mod candidate;
use std::{hint::black_box,time::Instant};

#[repr(C)]
#[derive(Clone,Copy,Debug,PartialEq,Eq)]
struct State {
    index:u64, bucket:u32, peak:u16, peaks:[u16;100], reserved:u16,
}
impl Default for State {
    fn default()->Self{Self{index:0,bucket:0,peak:0,peaks:[0;100],reserved:0}}
}
fn next(x:&mut u64)->u64{
    *x^=*x<<13;*x^=*x>>7;*x^=*x<<17;*x
}
fn run(r2:bool,state:&mut State,stride:u32,pcm:&[i16])->i32{
    unsafe {
        if r2 {
            candidate::yumi_core_waveform_accumulate_v1((state as *mut State).cast(),stride,pcm.as_ptr(),pcm.len())
        } else {
            baseline::r1_waveform_accumulate_v1((state as *mut State).cast(),stride,pcm.as_ptr(),pcm.len())
        }
    }
}
fn pack(r2:bool,state:&State,peak:u16,out:&mut [u8;63])->i32{
    unsafe{
        if r2 {candidate::yumi_core_waveform_pack_v1((state as *const State).cast(),peak,out.as_mut_ptr())}
        else {baseline::r1_waveform_pack_v1((state as *const State).cast(),peak,out.as_mut_ptr())}
    }
}
fn parity(){
    assert_eq!(std::mem::size_of::<State>(),216);
    let mut rng=0x31415adab1234567u64;
    let mut pcm=vec![0i16;65536];
    let mut cases=0u64;
    for i in 0..12000 {
        let mut a=State::default();
        let width=next(&mut rng) as usize % 129;
        let length=match i%9{0=>0,1=>1,2=>31,3=>960,4=>5760,5=>65536,6=>width,_=>next(&mut rng) as usize % 4096};
        let stride=match i%11{0=>1,1=>2,2=>3,3=>7,4=>u32::MAX,5=>65535,6=>960,7=>48000,8=>1<<31,9=>2500,_=>(next(&mut rng) as u32).max(1)};
        a.index=match i%6{0=>0,1=>u64::MAX-(width as u64),2=>u64::MAX,3=>u64::MAX-length as u64,4=>next(&mut rng),_=>1000};
        // Cover valid but not necessarily decoder-generated state: ABI permits
        // any u16 peak/peaks, a bucket 0..100 and arbitrary wrapped index.
        a.bucket=match i%5{0=>0,1=>99,2|3=>100,_=>next(&mut rng) as u32%101};
        a.peak=match i%4{0=>0,1=>32768,2=>u16::MAX,_=>next(&mut rng) as u16};
        for p in &mut a.peaks{*p=next(&mut rng) as u16}
        let mut b=a;
        for x in &mut pcm[..length]{
            *x=match i%5{0=>i16::MIN,1=>i16::MAX,2=>0,_=>next(&mut rng) as i16};
        }
        let chunk=match i%7{0=>1,1=>7,2=>32,3=>960,4=>5760,5=>65536,_=>length.max(1)};
        // A zero-length call is also part of the exact FFI contract.
        assert_eq!(run(false,&mut a,stride,&[]),0);
        assert_eq!(run(true,&mut b,stride,&[]),0);
        assert_eq!(a,b);
        for part in pcm[..length].chunks(chunk){
            assert_eq!(run(false,&mut a,stride,part),0);
            assert_eq!(run(true,&mut b,stride,part),0);
            assert_eq!(a,b,"state mismatch i={i} len={length} stride={stride} chunk={chunk}");
            cases+=1;
        }
        let normalize=2500+(next(&mut rng)%(65536-2500)) as u16;
        let mut out1=[0u8;63];let mut out2=[0u8;63];
        assert_eq!(pack(false,&a,normalize,&mut out1),0);
        assert_eq!(pack(true,&b,normalize,&mut out2),0);
        assert_eq!(out1,out2);
    }
    // Exact rejection preserves state/data under ABI-invalid parameters.
    for bad in 0..3{
        let mut a=State::default();
        if bad==1{a.bucket=101;}if bad==2{a.reserved=1;}
        let mut b=a;let input=a;
        let stride=if bad==0{0}else{19};
        assert_eq!(run(false,&mut a,stride,&pcm[..19]),-1);
        assert_eq!(run(true,&mut b,stride,&pcm[..19]),-1);
        assert_eq!(a,input);assert_eq!(b,input);
    }
    println!("PASS 12000 initial/final states and packed results; {cases} chunk-by-chunk state comparisons");
}
fn time_run(r2:bool,pcm:&[i16],stride:u32,chunk:usize,reps:usize)->f64{
    let begin=Instant::now();
    for _ in 0..reps{
        let mut state=State::default();
        for part in black_box(pcm).chunks(chunk){
            assert_eq!(run(r2,black_box(&mut state),stride,part),0);
        }
        let mut out=[0u8;63];assert_eq!(pack(r2,&state,2500,&mut out),0);
        black_box(state);black_box(out);
    }
    begin.elapsed().as_secs_f64()*1e3/reps as f64
}
fn median(xs:&mut [f64])->f64{xs.sort_by(|a,b|a.total_cmp(b));xs[xs.len()/2]}
fn timing(){
    let mut rng=0x8badf00d43217654u64;
    let pcm:Vec<i16>=(0..5_760_000).map(|i| {
      // Bounded voice-like envelope with signed values but no full-scale clipping.
      let gain=if i%24000<12000{13000}else{3500};
      ((next(&mut rng) as i16 as i32)*gain/32768) as i16
    }).collect();
    let cases=[
      ("normal_120s_960",pcm.len(),(pcm.len()/100) as u32,960,300),
      ("normal_120s_5760",pcm.len(),(pcm.len()/100) as u32,5760,300),
      ("normal_30s_65536",1_440_000,14_400,65536,1000),
      ("normal_100ms_960",4800,48,960,100000),
      ("reported_short_10s",480_000,48,960,1000),
      ("reported_stride1_65536",65536,1,5760,1000),
      ("reported_long_960",pcm.len(),u32::MAX,960,300),
    ];
    for (name,n,stride,chunk,reps) in cases {
        let pcm=&pcm[..n];
        // Warm both code paths; alternate order to avoid deterministic thermal bias.
        time_run(false,pcm,stride,chunk,1);time_run(true,pcm,stride,chunk,1);
        let mut a=[0f64;7];let mut b=[0f64;7];
        for i in 0..7{
            if i%2==0{a[i]=time_run(false,pcm,stride,chunk,reps);b[i]=time_run(true,pcm,stride,chunk,reps);}
            else{b[i]=time_run(true,pcm,stride,chunk,reps);a[i]=time_run(false,pcm,stride,chunk,reps);}
        }
        let am=median(&mut a);let bm=median(&mut b);
        println!("{name}: R1 {am:.6} ms; R2 {bm:.6} ms; {:.2}x (7 alternating rounds, {reps} repetitions/round)",am/bm);
    }
}
fn main(){
    parity();
    if !std::env::args().any(|x|x=="--no-bench"){timing()}
}
'''
args=argparse.ArgumentParser()
args.add_argument("--no-bench",action="store_true")
args=args.parse_args()
with tempfile.TemporaryDirectory(prefix="waveform-r2-") as d:
    p=Path(d)
    (p/"baseline.rs").write_text(BASE)
    (p/"candidate.rs").write_text((ROOT/SOURCE).read_text())
    (p/"main.rs").write_text(HARNESS)
    subprocess.run([os.environ.get("RUSTC","rustc"),"--edition=2024","-C","opt-level=3","-C","debuginfo=0","-A","dead_code",str(p/"main.rs"),"-o",str(p/"test")],check=True)
    subprocess.run([str(p/"test")]+(["--no-bench"] if args.no_bench else []),check=True)
