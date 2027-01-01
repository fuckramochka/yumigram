#!/usr/bin/env python3
"""Prepare exact pinned Xiph sources and PIC host archives for D09 real JNI test.

Explicitly fetches three public Git source repositories into the requested
separate directory. Existing sources are accepted only at the expected pins.
No root/system installation needed. Does not alter production build settings.
"""
import argparse
import os
from pathlib import Path
import subprocess

PINS = {
    "ogg": "be05b13e98b048f0b5a0f5fa8ce514d56db5f822",
    "opus": "22244de5a79bd1d6d623c32e72bf1954b56235be",
    "opusfile": "a55c164e9891a9326188b7d4d216ec9a88373739",
}

def run(args, **kw):
    subprocess.run([str(a) for a in args], check=True, **kw)

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directory",type=Path)
    args=parser.parse_args()
    deps=args.directory.resolve()
    deps.mkdir(parents=True,exist_ok=True)
    for name,pin in PINS.items():
        repo=deps/name
        if not repo.exists():
            repo.mkdir()
            run(["git","init","-q",repo])
            run(["git","-C",repo,"fetch","--depth","1","--no-tags",f"https://github.com/xiph/{name}.git",pin])
            run(["git","-C",repo,"checkout","-q","--detach","FETCH_HEAD"])
        actual=subprocess.check_output(["git","-C",repo,"rev-parse","HEAD"],text=True).strip()
        if actual!=pin:
            raise SystemExit(f"Existing {name} revision {actual} differs from {pin}")
        # Generated ignored object files are fine; reject locally modified source.
        tracked=subprocess.check_output(["git","-C",repo,"status","--porcelain","--untracked-files=no"],text=True)
        if tracked:
            raise SystemExit(f"Existing {name} has modified tracked source")
    cc=os.environ.get("CC","cc")
    ar=os.environ.get("AR","ar")
    env=os.environ.copy()
    env["CFLAGS"]="-fPIC -DHAVE_LRINTF"
    # The Opus-provided ordinary Unix library recipe doesn't require CMake,
    # autotools, optional neural-network model downloads or benchmark tools.
    run(["make","-C",deps/"opus","-f","Makefile.unix","-j2","lib"],env=env)
    generated=deps/"include/ogg"
    generated.mkdir(parents=True,exist_ok=True)
    template=(deps/"ogg/include/ogg/config_types.h.in").read_text()
    for key,value in {
        "INCLUDE_INTTYPES_H":"1","INCLUDE_STDINT_H":"1","INCLUDE_SYS_TYPES_H":"1",
        "SIZE16":"int16_t","USIZE16":"uint16_t","SIZE32":"int32_t","USIZE32":"uint32_t",
        "SIZE64":"int64_t","USIZE64":"uint64_t",
    }.items():
        template=template.replace("@"+key+"@",value)
    assert "@" not in template
    (generated/"config_types.h").write_text(template)
    objects=deps/"objects"
    objects.mkdir(exist_ok=True)
    names=[deps/"ogg/src"/f for f in ("bitwise.c","framing.c")]
    names += [deps/"opusfile/src"/f for f in ("info.c","internal.c","opusfile.c","stream.c")]
    built=[]
    for source in names:
        obj=objects/(source.stem+".o")
        run([cc,"-O2","-fPIC","-DHAVE_LRINTF","-I",deps/"include",
             "-I",deps/"ogg/include","-I",deps/"opus/include",
             "-I",deps/"opusfile/include","-c",source,"-o",obj])
        built.append(obj)
    archive=objects/"libogg_opusfile.a"
    archive.unlink(missing_ok=True)
    run([ar,"crs",archive,*built])
    print(f"Prepared pinned host archives: {deps}")

if __name__=="__main__":
    main()
