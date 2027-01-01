#!/usr/bin/env python3
"""Run independent, exact Git-source Java parser versus isolated Rust candidate.
No actual message text, account or user data. Requires Java source launcher,
pinned Rust toolchain (or cargo/rustc), and Git objects for oracle commit.
"""
from pathlib import Path
import hashlib
import os
import random
import subprocess
import tempfile
import sys

HERE = Path(__file__).resolve().parent
REPO = HERE.parents[2]
ORACLE = "f04ace45b68add2621f5ff475fdb7a090ba56f4c"
JAVA_PATH = "TMessagesProj/src/main/java/org/telegram/messenger/Emoji.java"
DATA_PATH = "TMessagesProj/src/main/java/org/telegram/messenger/EmojiData.java"

def git(path):
    return subprocess.check_output(["git", "-C", str(REPO), "show", f"{ORACLE}:{path}"], text=True)

JAVA = git(JAVA_PATH)
DATA = git(DATA_PATH)
RANGES = JAVA[JAVA.index("    public static class EmojiSpanRange"):JAVA.index("    public static boolean fullyConsistsOfEmojis")]
PARSE = JAVA[JAVA.index("    public static ArrayList<EmojiSpanRange> parseEmojis(CharSequence cs, int[] emojiOnly)"):JAVA.index("    public static CharSequence replaceEmoji(")]
DATA_DECL = DATA[DATA.index("    public static final char[] dataChars ="):DATA.index("};", DATA.index("    public static final char[] dataChars =")) + 2]
JAVA_ORACLE = """import java.util.*;
import java.io.*;
class Oracle {
    static class FileLog { static void e(Exception e) { throw new AssertionError(e); } }
    static class EmojiData {
""" + DATA_DECL + """
        static final HashMap<Character,Boolean> dataCharsMap = new HashMap<>();
        static { for (char c : dataChars) dataCharsMap.put(c,true); }
    }
""" + RANGES + PARSE + """
    static char[] hex(String s) {
        char[] a=new char[s.length()/4];
        for(int i=0;i<a.length;i++) a[i]=(char)Integer.parseInt(s.substring(4*i,4*i+4),16);
        return a;
    }
    static String format(ArrayList<EmojiSpanRange> ranges, int[] only) {
        StringBuilder sb = new StringBuilder();
        sb.append(only == null ? "-" : Integer.toString(only[0]));
        for(EmojiSpanRange r : ranges) {
            sb.append('|').append(r.start).append(':').append(r.end).append(':');
            for(int i=0;i<r.code.length();i++){
                int x=r.code.charAt(i);
                for(int shift=12;shift>=0;shift-=4) sb.append("0123456789abcdef".charAt((x>>shift)&15));
            }
        }
        return sb.toString();
    }
    public static void main(String[] args) throws Exception {
        try(BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
            BufferedWriter out = new BufferedWriter(new OutputStreamWriter(System.out))){
            // The Rust reader receives the exact map from the same file.
            for(String row=in.readLine();row!=null;row=in.readLine()){
                int sp=row.indexOf(' ');
                String prefix=row.substring(0,sp);
                int[] only=prefix.equals("-")?null:new int[]{Integer.parseInt(prefix)};
                String str=new String(hex(row.substring(sp+1)));
                out.write(format(parseEmojis(str,only),only)); out.newLine();
            }
        }
    }
}
"""

def encode_units(code):
    return "".join(f"{u:04x}" for u in code)

def units(s):
    data = s.encode("utf-16-le", "surrogatepass")
    return [data[i] | data[i+1]<<8 for i in range(0,len(data),2)]

def make_cases():
    import re
    rng = random.Random(0x45524A33)
    table = [int(x,16) for x in re.findall(r"0x([0-9A-Fa-f]+)",DATA_DECL)]
    # Exhaustive Java single-code-unit input (including all surrogates), plus
    # combinations spanning all relevant state-machine branch boundaries.
    cases=[(init,[]) for init in ("-",0,5,-1,2**31-1)]
    cases += [(0,[n]) for n in range(65536)]
    alphabet = [0,9,10,13,32,33,35,42,48,57,65,0xa9,0xae,0x410,
                0x200d,0x20e3,0x2640,0x2642,0x2695,0x2764,0x3299,
                0xfe00,0xfe0e,0xfe0f,0xd800,0xd83b,0xd83c,0xd83d,0xd83e,
                0xd83f,0xdb40,0xdc00,0xdde6,0xddff,0xdff4,0xdffb,0xdfff,0xffff]
    cases += [(init,[a,b]) for init in ("-",0,5,2**31-1) for a in alphabet for b in alphabet]
    cases += [(0,[a,b,c]) for a in alphabet for b in alphabet for c in alphabet]
    for s in ("Hello!", "Привіт! 🇺🇦", "🧑‍🤝‍🧑", "🧑🏾‍🚒", "👩‍❤️‍💋‍👩", "⛹️‍♀️",
              "🏴\U000e0067\U000e0062\U000e0065\U000e006e\U000e0067\U000e007f",
              "♟︎🏳️‍⚧️️", "*️⃣ #⃣ 9️⃣", "مرحبا world", "🫶\t\n ",
              "\ud83c\ud83d\ud83e\ud83d\ud83e\ud83c\udfff"):
        for init in ("-",0,5,-1,2**31-1):
            cases.append((init,units(s)))
    extended=alphabet+table
    for _ in range(32000):
        a=[rng.choice(extended) if rng.random()<0.92 else rng.randrange(65536) for _ in range(rng.randrange(1,80))]
        cases.append((rng.choice(("-",0,5,-1,2**31-1)),a))
    cases += [(0,[rng.choice(alphabet) for _ in range(n)]) for n in (128,1024,4096,16384,32768)]
    cases += [(0,units("text and ASCII sample ")*n) for n in (1,16,256)]
    return table,cases

def main():
    table,cases=make_cases()
    toolbin=REPO.parent/"Yumigram-Rust-Toolchain/bin"
    env=os.environ.copy()
    if toolbin.exists(): env["PATH"]=str(toolbin)+os.pathsep+env["PATH"]
    with tempfile.TemporaryDirectory(prefix="r3-emoji-") as tmp0:
        tmp=Path(tmp0)
        java_source=tmp/"Oracle.java"
        java_source.write_text(JAVA_ORACLE)
        target=tmp/"target"
        command=["cargo","build","--release","--locked","--manifest-path",str(HERE/"Cargo.toml"),"--target-dir",str(target)]
        subprocess.run(command,env=env,check=True)
        payload="".join(f"{n} {encode_units(a)}\n" for n,a in cases).encode()
        want=subprocess.check_output(["java",str(java_source)],input=payload)
        got=subprocess.check_output([str(target/"release/yumi-emoji-candidate")],input=(encode_units(table)+"\n").encode()+payload)
        aa=want.splitlines(); bb=got.splitlines()
        assert len(aa)==len(bb)==len(cases),(len(aa),len(bb),len(cases))
        bad=[]
        for i,(x,y) in enumerate(zip(aa,bb)):
            if x!=y:
                bad.append((i,cases[i],x,y))
                if len(bad)>=10: break
        if bad:
            for row in bad: print("DIFF",row)
            return 1
        print(f"Exact Java parser SHA256 {hashlib.sha256(PARSE.encode()).hexdigest()}")
        print(f"Exact Java table SHA256 {hashlib.sha256(DATA_DECL.encode()).hexdigest()}")
        print(f"Parity passed: {len(cases):,} cases; {len(table)} Java table entries; {len(payload):,} input bytes")
        print(f"Output SHA256 {hashlib.sha256(want).hexdigest()}")
    return 0

if __name__=="__main__": sys.exit(main())
