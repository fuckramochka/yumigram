#!/usr/bin/env python3
"""Differentially test the exact two MessageObject range guards against F07.

Only the range contract is covered: no span rendering, sort/identity, wire
behavior, JNI or device integration. Input is synthetic and has no chat data.
"""
from pathlib import Path
import os
import random
import re
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[2]
SOURCE = "TMessagesProj/src/main/java/org/telegram/messenger/MessageObject.java"
RUST = ROOT / "Tools/rust-migration/f07-text/src/lib.rs"
PAT = (r"if \(entity\.length <= 0 \|\| entity\.offset < 0 \|\| entity\.offset >= text\.length\(\)\)\s*\{"
       r"\s*continue;\s*\} else if \(entity\.offset \+ entity\.length > text\.length\(\)\)\s*\{"
       r"\s*entity\.length = text\.length\(\) - entity\.offset;\s*\}")
source = (ROOT / SOURCE).read_text() if (ROOT / SOURCE).exists() else subprocess.check_output(
    ["git", "show", "HEAD:" + SOURCE], cwd=ROOT, text=True)
guards = re.findall(PAT, source)
assert len(guards) == 2, f"unexpected oracle guard count: {len(guards)}"
assert guards[0] == guards[1], "two production guards diverged"
JAVA = '''
import java.io.*;
class RangeOracle {
    static class Entity { int length,offset; Entity(int a,int b){offset=a;length=b;} }
    static class LengthOnly { int n; LengthOnly(int n){this.n=n;} int length(){return n;} }
    public static void main(String[] args)throws Exception {
        BufferedReader in=new BufferedReader(new InputStreamReader(System.in));
        PrintWriter out=new PrintWriter(System.out); String s;
        if("A\\uD83D\\uDE00B".length()!=4 || "e\\u0301x".length()!=3)throw new AssertionError();
        while((s=in.readLine())!=null) {
            String[] p=s.split(" ");
            Entity entity=new Entity(Integer.parseInt(p[0]),Integer.parseInt(p[1]));
            LengthOnly text=new LengthOnly(Integer.parseInt(p[2]));
            boolean skipped=true; int end=0;
            for(int i=0;i<1;i++){
                GUARD
                skipped=false; end=entity.offset+entity.length;
            }
            if(skipped)out.println("skip");
            else out.println(entity.offset+" "+end+" "+entity.length);
        }
        out.flush();
    }
}
'''.replace("GUARD", guards[0])
RUST_MAIN = '''use std::io::{self,BufRead,Write};
#[path="ORACLE_PATH"] mod oracle;
use oracle::{EntityRange, RangeResult, normalize_java_entity_range};
fn main(){
    assert_eq!(oracle::java_utf16_len("A😀B"),4);
    assert_eq!(oracle::java_utf16_len("e\\u{301}x"),3);
    let mut out=io::BufWriter::new(io::stdout().lock());
    for line in io::stdin().lock().lines(){
        let line=line.unwrap();
        let v:Vec<i32>=line.split_whitespace().map(|s|s.parse().unwrap()).collect();
        let e=EntityRange{offset:v[0],length:v[1]};
        match normalize_java_entity_range(e,v[2] as usize){
            RangeResult::Skip => writeln!(out,"skip").unwrap(),
            RangeResult::Keep{start_utf16,end_utf16} => writeln!(out,"{} {} {}",start_utf16,end_utf16,end_utf16-start_utf16).unwrap(),
            RangeResult::KeepWithWrappedEnd{start_utf16,end_utf16} => writeln!(out,"{} {} {}",start_utf16,end_utf16,e.length).unwrap(),
        }
    }
}
'''.replace("ORACLE_PATH", str(RUST))
rng=random.Random(74949)
edges=[-(2**31),-100,-1,0,1,2,3,4,5,100,2**30,2**31-2,2**31-1]
sizes=[0,1,2,3,4,5,8,16,100,65536,2**30,2**31-1]
cases=[(o,l,n) for o in edges for l in edges for n in sizes]
for i in range(50000):
    n=rng.choice(sizes) if i%2 else rng.randrange(0,2**31)
    o=rng.choice(edges) if i%3 else rng.randrange(-(2**31),2**31)
    l=rng.choice(edges) if i%5 else rng.randrange(-(2**31),2**31)
    cases.append((o,l,n))
# Frequent ordinary in-range and clamped cases, not only malformed inputs.
for i in range(50000):
    n=rng.randrange(0,65536)
    o=rng.randrange(-5,n+6)
    l=rng.randrange(-5,n+6)
    cases.append((o,l,n))
corpus="".join(f"{o} {l} {n}\n" for o,l,n in cases)
with tempfile.TemporaryDirectory() as directory:
    d=Path(directory)
    (d/"RangeOracle.java").write_text(JAVA)
    (d/"range.rs").write_text(RUST_MAIN)
    subprocess.run([os.environ.get("JAVAC","javac"),"--release","17",str(d/"RangeOracle.java")],check=True)
    subprocess.run([os.environ.get("RUSTC","rustc"),"--edition=2024","-O",str(d/"range.rs"),"-o",str(d/"range")],check=True)
    java=subprocess.run([os.environ.get("JAVA","java"),"-cp",str(d),"RangeOracle"],input=corpus,text=True,capture_output=True,check=True).stdout.splitlines()
    rust=subprocess.run([str(d/"range")],input=corpus,text=True,capture_output=True,check=True).stdout.splitlines()
assert len(java)==len(rust)==len(cases)
for row,j,r in zip(cases,java,rust):
    assert j==r, (row,j,r)
print(f"PASS {len(cases)} differential range guards; exact Java source vs Rust, no span/device claim")
