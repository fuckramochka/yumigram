from pathlib import Path
import subprocess, tempfile

ROOT = Path(__file__).resolve().parents[2]
SRC = ROOT / "TMessagesProj/src/main/java/org/telegram/messenger"
def body(text, signature):
    start = text.index(signature)
    opening = text.index("{", start)
    depth = 1
    end = opening + 1
    while depth:
        if text[end] == "{": depth += 1
        elif text[end] == "}": depth -= 1
        end += 1
    return text[start:end]
push = (SRC / "PushListenerController.java").read_text()
util = (SRC / "Utilities.java").read_text()
old = body(util, "public static Integer parseInt(CharSequence value)")
new = body(push, "static long parsePushUserId(Object value)")
assert "json.has(\"user_id\")" in push
assert "userIdObject == null\n                            ? UserConfig.getInstance(UserConfig.selectedAccount).getClientUserId()\n                            : parsePushUserId(userIdObject)" in push
assert "if (accountUserId <= 0)" in push
assert push.index("if (accountUserId <= 0)") < push.index("int account = UserConfig.selectedAccount;", push.index("if (accountUserId <= 0)"))
fixture = """
class PushRouteFixture {
 OLD
 NEW
 static int checks;
 static void eq(long actual,long expected) {checks++; if(actual!=expected) throw new AssertionError(actual+" != "+expected);}
 static int route(Object value, boolean absent) {
   long id=absent?123L:parsePushUserId(value);
   if(id<=0)return -1;
   long[] ids={0,5000000000L,123L}; boolean[] active={false,true,true};
   for(int i=0;i<ids.length;i++) if(ids[i]==id) return active[i]?i:-1;
   return -1;
 }
 public static void main(String[] args) {
   eq(parseInt((CharSequence)"5000000000"),0);
   long[] valid={1,2147483647L,2147483648L,5000000000L,Long.MAX_VALUE};
   for(long n:valid){eq(parsePushUserId(n),n);eq(parsePushUserId(Long.toString(n)),n);}
   eq(parsePushUserId(7),7);
   Object[] bad={null,0,-1,-1L,0L,"","0","-1","+1"," 1","1 ","1\\n","１２٣","1.0","1e3","9223372036854775808","123x",1.0,true,new Object()};
   for(Object x:bad) {eq(parsePushUserId(x),0);eq(route(x,false),-1);}
   eq(route("5000000000",false),1);
   eq(route(5000000000L,false),1);
   eq(route("999",false),-1);
   eq(route(null,true),2);
   System.out.println("PushRouteFixture: "+checks+" passed");
 }
}
"""
with tempfile.TemporaryDirectory() as d:
    p=Path(d)/"PushRouteFixture.java"
    p.write_text(fixture.replace(" OLD",old).replace(" NEW",new))
    subprocess.run(["java",str(p)],check=True)
