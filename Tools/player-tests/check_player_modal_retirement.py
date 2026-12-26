#!/usr/bin/env python3
"""The player's reusable sheet must retire before any menu action consumes it."""
from pathlib import Path
import os
import subprocess
import tempfile

root = Path(__file__).resolve().parents[2]
source = (root / "TMessagesProj/src/main/java/org/telegram/ui/music/YumiGlassSheet.java").read_text()
assert "action(r, () -> dispatchMenuAction(item.onClick));" in source
assert "dismissing = false;" in source
assert "if (!isShowing() || dismissing) return;" in source[source.index("void dismissSmooth()"):]
start = source.index("private void dispatchMenuAction(")
end = source.index("\n    }", start) + len("\n    }")
body = source[start:end]
test = """
public class ModalRetirement {
  static final class Animation { boolean canceled; void cancel(){canceled=true;} }
  static final class V { final Animation a=new Animation(); Animation animate(){return a;} }
  boolean showing=true, dismissing=false;
  V sheet=new V(), backdrop=new V();
  int dismisses, actions;
  boolean isShowing(){return showing;}
  void dismiss(){dismisses++;showing=false;}
  %BODY%
  void fire(){dispatchMenuAction(()->{ if(showing)throw new AssertionError("nested modal"); actions++;});}
  static void require(boolean condition){if(!condition)throw new AssertionError();}
  public static void main(String[] args){
    ModalRetirement open=new ModalRetirement(); open.fire();open.fire();
    require(open.dismisses==1 && open.actions==1 && open.sheet.a.canceled && open.backdrop.a.canceled);
    ModalRetirement closed=new ModalRetirement();closed.showing=false;closed.fire();
    require(closed.dismisses==0 && closed.actions==0);
    ModalRetirement departing=new ModalRetirement();departing.dismissing=true;departing.fire();
    require(departing.dismisses==0 && departing.actions==0);
    ModalRetirement unmeasured=new ModalRetirement();unmeasured.sheet=null;unmeasured.backdrop=null;unmeasured.fire();
    require(unmeasured.dismisses==1 && unmeasured.actions==1);
    ModalRetirement empty=new ModalRetirement();empty.dispatchMenuAction(null);
    require(empty.dismisses==1 && empty.actions==0);
    System.out.println("PASS: actual player menu retirement, duplicate tap, hidden/closing, null view/action");
  }
}
""".replace("%BODY%",body)
with tempfile.TemporaryDirectory() as tmp:
    p=Path(tmp)/"ModalRetirement.java";p.write_text(test)
    subprocess.run([os.environ.get("JAVAC","javac"),"-d",tmp,str(p)],check=True)
    subprocess.run([os.environ.get("JAVA","java"),"-cp",tmp,"ModalRetirement"],check=True)
