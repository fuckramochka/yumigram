#!/usr/bin/env python3
"""Check the real Java compatibility adapter against Telegram's exact old-name map."""
from pathlib import Path
from collections import defaultdict
import subprocess,tempfile
root=Path(__file__).resolve().parents[2]
names=defaultdict(set)
for line in (root/'Tools/old_method_names.txt').read_text().splitlines():
    if not line.strip() or line.startswith('#'):continue
    old,new=line.split()
    if '.' in new or not new.startswith(('TLMethod_','TLGen_Update_','TLGen_Updates_')):continue
    names[new].add(old.split('.')[-1])
assert all(len(v)==1 for v in names.values())
source=root/'TMessagesProj/src/main/java/com/exteragram/messenger/plugins/YumiProtocolHookNames.java'
with tempfile.TemporaryDirectory() as temp:
    out=Path(temp)
    fixture=out/'ProtocolNamesCheck.java'
    fixture.write_text('''import com.exteragram.messenger.plugins.YumiProtocolHookNames;
public class ProtocolNamesCheck {
static int checks;
static void expect(String input,String expected) {
    if (!java.util.Objects.equals(YumiProtocolHookNames.legacyName(input),expected)) throw new AssertionError(input);
    checks++;
}
public static void main(String[] args) {
'''+''.join(f'expect("{k}","{next(iter(v))}");\n' for k,v in sorted(names.items()))+
'''expect(null,null);
expect("TL_messages_sendMessage","TL_messages_sendMessage");
expect("TLMethod_future_unknown","TLMethod_future_unknown");
expect("send_message","send_message");
System.out.println(checks+" real hook key alias assertions passed.");
}
}
''')
    subprocess.run(['javac','-d',temp,str(source),str(fixture)],check=True)
    subprocess.run(['java','-cp',temp,'ProtocolNamesCheck'],check=True)
