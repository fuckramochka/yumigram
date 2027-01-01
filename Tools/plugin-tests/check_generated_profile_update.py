#!/usr/bin/env python3
"""Exercise actual 13.5 generated account.updateProfile optional string semantics."""
from pathlib import Path
import tempfile,subprocess,sys
root=Path(__file__).resolve().parents[2]
generated=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else root/'TMessagesProj/build/generated/java/generateTlMethods'
matches=sorted(generated.rglob('TLMethod_account_updateProfile.java'))
if len(matches)!=1:
    raise SystemExit(f'expected exactly one generated account.updateProfile source under {generated}; found {len(matches)}')
source=matches[0]
engine=(root/'TMessagesProj/src/main/java/org/telegram/messenger/yumigram/ai/YumiAgentEngine.java').read_text()
begin=engine.index('        TLMethod_account_updateProfile request =')
end=engine.index('        if (request.first_name == null',begin)
assignment=engine[begin:end]
assert '.flags' not in assignment
with tempfile.TemporaryDirectory() as d:
    p=Path(d)
    def put(n,s):
        f=p/n;f.parent.mkdir(parents=True,exist_ok=True);f.write_text(s);return f
    files=[source,
        put('org/telegram/tgnet/InputSerializedData.java','package org.telegram.tgnet; public interface InputSerializedData {}'),
        put('org/telegram/tgnet/OutputSerializedData.java','package org.telegram.tgnet; public interface OutputSerializedData {void writeInt32(int i);void writeString(String s);}'),
        put('org/telegram/tgnet/TLMethod.java','''package org.telegram.tgnet;
public abstract class TLMethod<T> {
 protected static final int FLAG_0=1,FLAG_1=2,FLAG_2=4;
 protected static int setFlag(int v,int bit,boolean on){return on?v|bit:v&~bit;}
 protected static boolean hasFlag(int v,int bit){return (v&bit)!=0;}
 public abstract String getName();
 public abstract T deserializeResponseT(InputSerializedData in,int c,boolean e);
 public abstract void serializeToStream(OutputSerializedData out);
}'''),
        put('org/telegram/tlgen/TLGen_User.java','package org.telegram.tlgen; import org.telegram.tgnet.InputSerializedData; public class TLGen_User {public static TLGen_User TLdeserialize(InputSerializedData i,int c,boolean e){return null;}}'),
        put('Check.java','''import java.util.*;import org.telegram.tgnet.*;import org.telegram.tlgen.*;
class Check {
 static class TextUtils {static boolean isEmpty(String s){return s==null||s.isEmpty();}}
 static TLMethod_account_updateProfile make(String firstName,String lastName,String bio) {
'''+assignment+''' return request;}
 public static void main(String[] args) {
 int assertions=0;
 String[] variants={null,"","new"};
 for(String first:variants)for(String last:variants)for(String bio:variants){
   TLMethod_account_updateProfile req=make(first,last,bio);
   List<Object> actual=new ArrayList<>();
   req.serializeToStream(new OutputSerializedData() {
    public void writeInt32(int i){actual.add(i);}public void writeString(String s){actual.add(s);}
   });
   int flags=(!TextUtils.isEmpty(first)?1:0)|(!TextUtils.isEmpty(last)?2:0)|(!TextUtils.isEmpty(bio)?4:0);
   List<Object> expected=new ArrayList<>();expected.add(TLMethod_account_updateProfile.constructor);expected.add(flags);
   if((flags&1)!=0)expected.add(first);if((flags&2)!=0)expected.add(last);if((flags&4)!=0)expected.add(bio);
   if(!expected.equals(actual))throw new AssertionError("fields "+flags);
   assertions++;
 }
 System.out.println(assertions+" exact generated profile-update serialization cases PASS");
 }
}''')]
    subprocess.run(['javac','-d',d,*map(str,files)],check=True)
    subprocess.run(['java','-cp',d,'Check'],check=True)
