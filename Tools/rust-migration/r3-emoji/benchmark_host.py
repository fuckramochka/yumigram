#!/usr/bin/env python3
"""Compare exact Java, equivalent Java ASCII preflight, and Rust/JNI+decode.
Uses only synthetic local fixture input; benchmark FFI never ships.
"""
import os
from pathlib import Path
import re
import subprocess
import tempfile
from check_exact_oracle import HERE, REPO, JAVA_ORACLE, DATA_DECL, make_cases, encode_units

def main():
    toolbin=REPO.parent/"Yumigram-Rust-Toolchain/bin"
    env=os.environ.copy()
    if toolbin.exists():env["PATH"]=str(toolbin)+os.pathsep+env["PATH"]
    jni_headers=Path(os.environ.get("JNI_HEADERS",str(REPO.parent/"Yumigram-Rust-Toolchain/jni-headers")))
    with tempfile.TemporaryDirectory(prefix="r3-emoji-bench-") as raw:
        d=Path(raw)
        table=d/"table.rs"
        table.write_text("&["+",".join(re.findall("0x[0-9a-fA-F]+",DATA_DECL))+"]")
        env["EMOJI_TABLE_FILE"]=str(table)
        obj=d/"libkernel.a"
        so=d/"libbench.so"
        subprocess.run(["rustc","--edition=2024","-O","--crate-type","staticlib",str(HERE/"benchmark_ffi.rs"),"-o",str(obj)],env=env,check=True)
        subprocess.run(["cc","-O2","-Wall","-Wextra","-shared","-fPIC","-I",str(jni_headers),"-I",str(jni_headers/"linux"),str(HERE/"benchmark_jni.c"),str(obj),"-ldl","-lpthread","-lm","-o",str(so)],check=True)
        source=d/"Oracle.java"
        source.write_text(JAVA_ORACLE[:JAVA_ORACLE.index("    public static void main(")]+(HERE/"benchmark.java.inc").read_text()+"\n}\n")
        command=["java","-Xms128m","-Xmx256m","-XX:+UseSerialGC",str(source),str(so)]
        _,cases=make_cases()
        payload="".join(f"{n} {encode_units(a)}\n" for n,a in cases).encode()
        subprocess.run(command+["--parity"],input=payload,check=True)
        subprocess.run(command,check=True)

if __name__=="__main__":main()
