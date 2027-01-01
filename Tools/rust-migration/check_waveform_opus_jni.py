#!/usr/bin/env python3
"""Compare the exact MediaController JNI waveform body on real Ogg Opus.

Prerequisite: a local checkout of the project's exact libopus/libogg/libopusfile
gitlinks with position-independent host archives (see D09 R2 receipt).
Uses a real host JVM/JNI rather than stubbed JNI. Synthetic PCM fixtures only;
not a physical Android/native aggregate APK test.
"""
import argparse
import os
from pathlib import Path
import random
import shutil
import struct
import subprocess
import tempfile
import wave

ROOT = Path(__file__).resolve().parents[2]
R1 = "f04ace45b68add2621f5ff475fdb7a090ba56f4c"
REL_AUDIO = "TMessagesProj/jni/audio.c"
JNI = ROOT / "TMessagesProj/jni"
SYMBOL = "Java_org_telegram_messenger_MediaController_getWaveform"
PINS = {
    "ogg": "be05b13e98b048f0b5a0f5fa8ce514d56db5f822",
    "opus": "22244de5a79bd1d6d623c32e72bf1954b56235be",
    "opusfile": "a55c164e9891a9326188b7d4d216ec9a88373739",
}
COMMON = r"""
#include <jni.h>
#include <stdint.h>
#include <stdlib.h>
#include <opusfile.h>
#define LOGE(...) ((void)0)
#define MAX(a,b) ((a)>(b)?(a):(b))
#define MIN(a,b) ((a)<(b)?(a):(b))
#include "yumi-core/include/yumi_waveform.h"
"""

JAVA = r"""
package org.telegram.messenger;
import java.util.*;
import java.util.concurrent.*;
import java.nio.file.*;

public final class MediaController {
    private static native byte[] baselineWaveform(String path);
    private static native byte[] getWaveform(String path);
    private static native int bridgeCalls();
    private static void check(boolean pass, String hint) {
        if (!pass) throw new AssertionError(hint);
    }
    public static void main(String[] args) throws Exception {
        System.load(args[0]);
        String mode = args[1];
        var paths = Arrays.copyOfRange(args, 2, args.length);
        byte[][] expected = new byte[paths.length][];
        int valid = 0, invalid = 0, count = 0;
        Set<String> distinct = new HashSet<>();
        int initialBridgeCalls = bridgeCalls();
        for (int i=0; i<paths.length; i++) {
            byte[] old = baselineWaveform(paths[i]);
            byte[] now = getWaveform(paths[i]);
            check(Arrays.equals(old, now), "sequential difference " + paths[i]);
            expected[i] = old;
            if (old == null) invalid++;
            else {
                valid++;
                check(old.length == 63, "unexpected packed length");
                check((old[62] & 0xe0) == 0, "packed high bits");
                distinct.add(Arrays.toString(old));
            }
            count++;
        }
        check(valid >= 8 && invalid >= 2 && distinct.size() >= 5,
              "fixture coverage valid="+valid+" invalid="+invalid+" distinct="+distinct.size());
        check(getWaveform(null)==null, "null argument");
        // Reuse independent decoder entry from eight JVM threads. Do not run the
        // R1 legacy implementation concurrently: that is a genuine C data race.
        ExecutorService pool = Executors.newFixedThreadPool(8);
        CountDownLatch ready = new CountDownLatch(8), start = new CountDownLatch(1);
        List<Future<Integer>> done = new ArrayList<>();
        for (int w=0; w<8; w++) {
            final int offset=w;
            done.add(pool.submit(() -> {
                ready.countDown(); start.await();
                for (int n=0; n<paths.length*5; n++) {
                    int i=(n+offset*3)%paths.length;
                    check(Arrays.equals(expected[i],getWaveform(paths[i])),
                          "parallel difference "+paths[i]);
                }
                return paths.length*5;
            }));
        }
        check(ready.await(30,TimeUnit.SECONDS), "worker start");
        start.countDown();
        try{
            for(var future:done) count += future.get(120,TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }
        int actualBridgeCalls = bridgeCalls()-initialBridgeCalls;
        check(mode.equals("native") ? actualBridgeCalls>0 :
              mode.equals("mismatch") ? actualBridgeCalls>0 :
              actualBridgeCalls==0, "unexpected ABI version probing "+actualBridgeCalls);
        System.out.printf("PASS %s: %d real native/JNI comparisons, %d valid, %d invalid, %d distinct, ABI probes=%d%n",
                          mode,count,valid,invalid,distinct.size(),actualBridgeCalls);
    }
}
"""

def run(args, **kw):
    subprocess.run([str(a) for a in args], check=True, **kw)

def extract(source, symbol):
    start = source.index("static inline void set_bits")
    end = source.index("JNIEXPORT void JNICALL Java_org_telegram_ui_Stories_recorder_FfmpegAudioWaveformLoader_init", start)
    return COMMON + source[start:end].replace(SYMBOL, symbol)

def write_pcm(path, frames, channels, seed, silence=False, transient=False):
    rng = random.Random(seed)
    pcm = bytearray()
    for i in range(frames):
        for ch in range(channels):
            if silence:
                value = 0
            elif transient:
                value = (32767 if i%193==0 else -32768 if i%389==0 else 0)
            else:
                # Independent channels and a variable noise envelope. No musical material.
                value = int(rng.randint(-32768,32767) * ((i//733+ch*7)%31+1)/32)
            pcm += struct.pack("<h", value)
    with wave.open(str(path), "wb") as wav:
        wav.setnchannels(channels)
        wav.setsampwidth(2)
        wav.setframerate(48000)
        wav.writeframes(pcm)

def fixtures(tmp):
    files = []
    cases = [
        ("one-frame",1,1,False,True),("very-short",17,1,False,True),
        ("short",999,1,False,False),("quiet",48000,1,True,False),
        ("mono-noise",49691,1,False,False),("mono-transient",100191,1,False,True),
        ("stereo",71573,2,False,False),("long",48000*9+123,1,False,False),
        ("surround",48212,6,False,False),("stereo-transient",52277,2,False,True),
    ]
    for idx,(name,n,ch,silence,transient) in enumerate(cases):
        raw=tmp/(name+".wav")
        out=tmp/(name+".opus")
        write_pcm(raw,n,ch,0x234567+idx,silence,transient)
        opts = ["-channel_layout","5.1"] if ch==6 else []
        run(["ffmpeg","-nostdin","-v","error","-y","-i",raw,*opts,
             "-c:a","libopus","-application","voip","-frame_duration","20",out])
        files.append(out)
    # Valid Ogg chained links with both the same and different channel counts.
    for name, parts in (("chain-mono",(files[4],files[5])),("chain-stereo-mono",(files[6],files[4]))):
        out=tmp/(name+".opus")
        out.write_bytes(b"".join(p.read_bytes() for p in parts))
        files.append(out)
    malformed=tmp/"invalid.opus"
    malformed.write_bytes(b"not-an-ogg-stream")
    truncated=tmp/"truncated.opus"
    truncated.write_bytes(files[7].read_bytes()[:128])
    return files+[malformed,truncated,tmp/"missing.opus"]

def main():
    ap=argparse.ArgumentParser(description=__doc__)
    ap.add_argument("--deps",type=Path,required=True,
                    help="prepared host decoder dependencies (D09 receipt)")
    ap.add_argument("--jni-headers",type=Path,help="host JDK include directory if JRE has no headers")
    args=ap.parse_args()
    deps=args.deps.resolve()
    for repo,pin in PINS.items():
        actual=subprocess.check_output(["git","-C",deps/repo,"rev-parse","HEAD"],text=True).strip()
        assert actual==pin,(repo,actual,pin)
    java_home=Path(os.environ["JAVA_HOME"]) if "JAVA_HOME" in os.environ else Path(shutil.which("java")).resolve().parents[1]
    java=java_home/"bin/java"
    headers=args.jni_headers.resolve() if args.jni_headers else java_home/"include"
    assert (headers/"jni.h").is_file(),"supply --jni-headers from host JDK"
    rustc=os.environ.get("RUSTC","rustc")
    cc=os.environ.get("CC","cc")
    with tempfile.TemporaryDirectory(prefix="yumi-opus-jni-") as d:
        tmp=Path(d)
        (tmp/"base.c").write_text(extract(subprocess.check_output(
            ["git","show",f"{R1}:{REL_AUDIO}"],cwd=ROOT,text=True),
            "Java_org_telegram_messenger_MediaController_baselineWaveform"))
        (tmp/"candidate.c").write_text(extract((ROOT/REL_AUDIO).read_text(),SYMBOL))
        (tmp/"MediaController.java").write_text(JAVA)
        version=tmp/"version.c"
        version.write_text(r"""
#include <jni.h>
#include <stdint.h>
#include <stdatomic.h>
static atomic_int calls;
#ifdef ABI_VERSION
uint32_t yumi_core_abi_version(void) { atomic_fetch_add(&calls, 1); return ABI_VERSION; }
#endif
JNIEXPORT jint JNICALL Java_org_telegram_messenger_MediaController_bridgeCalls(JNIEnv *env,jclass cls){
    (void)env; (void)cls; return atomic_load(&calls);
}
""")
        flags=["-std=c11","-O2","-fPIC","-ffast-math","-fno-strict-aliasing",
               "-I",headers,"-I",headers/"linux",
               "-I",deps/"include","-I",deps/"ogg/include",
               "-I",deps/"opus/include","-I",deps/"opusfile/include","-I",JNI]
        run([cc,*flags,"-c",tmp/"base.c","-o",tmp/"base.o"])
        run([rustc,"--edition=2024","--crate-type=staticlib","-C","opt-level=3",
             "--crate-name","waveform_opus_jni",JNI/"yumi-core/src/waveform.rs",
             "-o",tmp/"waveform.a"])
        run([java,"-m","jdk.compiler/com.sun.tools.javac.Main","-d",tmp,tmp/"MediaController.java"])
        paths=fixtures(tmp)
        for mode in ("legacy","missing","mismatch","native"):
            enabled=[] if mode=="legacy" else ["-DYUMI_CORE_WAVEFORM_EXPERIMENT=1"]
            ver=[] if mode in ("legacy","missing") else ["-DABI_VERSION="+("1" if mode=="native" else "2")]
            rs=[] if not ver else ["-Wl,--whole-archive",tmp/"waveform.a","-Wl,--no-whole-archive"]
            run([cc,*flags,*enabled,"-c",tmp/"candidate.c","-o",tmp/"candidate.o"])
            run([cc,*flags,*ver,"-c",version,"-o",tmp/"version.o"])
            lib=tmp/("lib"+mode+".so")
            run([cc,"-shared","-Wl,--no-undefined",tmp/"base.o",tmp/"candidate.o",tmp/"version.o",
                 deps/"objects/libogg_opusfile.a",deps/"opus/libopus.a",*rs,"-ldl","-lpthread","-lm","-o",lib])
            run([java,"-Xcheck:jni","-cp",tmp,"org.telegram.messenger.MediaController",lib,mode,*paths])

if __name__ == "__main__":
    main()
