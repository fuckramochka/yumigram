#!/usr/bin/env python3
"""Run production Yumi preference/selection code over synthetic dialog filters."""
from pathlib import Path
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[2]
JAVA = ROOT / "TMessagesProj/src/main/java"
STYLE = JAVA / "org/telegram/messenger/yumigram/style"
STUBS = {
    "android/content/SharedPreferences.java": """
package android.content;
import java.util.*;
public interface SharedPreferences {
    String getString(String key, String fallback);
    boolean getBoolean(String key, boolean fallback);
    Map<String, ?> getAll();
    boolean contains(String key);
    Editor edit();
    interface Editor {
        Editor remove(String key);
        Editor putString(String key, String value);
        Editor putBoolean(String key, boolean value);
        Editor putInt(String key, int value);
        Editor putLong(String key, long value);
        Editor putFloat(String key, float value);
        Editor putStringSet(String key, Set<String> value);
        void apply();
    }
}
""",
    "org/telegram/messenger/UserConfig.java": """
package org.telegram.messenger;
public final class UserConfig {
    public static final int MAX_ACCOUNT_COUNT = 4;
    private static final UserConfig[] slots = {new UserConfig(), new UserConfig(), new UserConfig(), new UserConfig()};
    private long owner;
    public static UserConfig getInstance(int account) { return slots[account]; }
    public static void setOwner(int account, long owner) { slots[account].owner = owner; }
    public long getClientUserId() { return owner; }
}
""",
    "org/telegram/messenger/MessagesController.java": """
package org.telegram.messenger;
import android.content.SharedPreferences;
import java.util.*;
public final class MessagesController {
    private static Scratch memory = new Scratch(new HashMap<>());
    public static SharedPreferences getGlobalMainSettings() { return memory; }
    public static void reopenSettings() { memory = new Scratch(new HashMap<>(memory.values)); }
    public static final class DialogFilter {
        public final int id;
        public DialogFilter(int id) { this.id = id; }
        public boolean isDefault() { return id == 0; }
    }
    private record Scratch(Map<String,Object> values) implements SharedPreferences {
        public String getString(String k,String f){return (String)values.getOrDefault(k,f);}
        public boolean getBoolean(String k,boolean f){return (Boolean)values.getOrDefault(k,f);}
        public boolean contains(String k){return values.containsKey(k);}
        public Map<String,?> getAll(){return new HashMap<>(values);}
        public Editor edit(){return new Editor(){
            final Map<String,Object> changes=new HashMap<>();
            public Editor remove(String k){changes.put(k,null);return this;}
            public Editor putString(String k,String v){changes.put(k,v);return this;}
            public Editor putBoolean(String k,boolean v){changes.put(k,v);return this;}
            public Editor putInt(String k,int v){changes.put(k,v);return this;}
            public Editor putLong(String k,long v){changes.put(k,v);return this;}
            public Editor putFloat(String k,float v){changes.put(k,v);return this;}
            public Editor putStringSet(String k,Set<String> v){changes.put(k,v);return this;}
            public void apply(){changes.forEach((k,v)->{if(v==null)values.remove(k);else values.put(k,v);});}
        };}
    }
}
""",
}


def main():
    with tempfile.TemporaryDirectory() as temp:
        work = Path(temp)
        stubs = []
        for name, content in STUBS.items():
            file = work / name
            file.parent.mkdir(parents=True, exist_ok=True)
            file.write_text(content)
            stubs.append(file)
        subprocess.run(["java", "-m", "jdk.compiler/com.sun.tools.javac.Main", "-source", "17", "-target", "17",
                        "-Xlint:-options", "-d", work, *stubs,
                        *(STYLE / f"YumiSpace{stem}.java" for stem in ("Navigation", "Preferences", "Icons", "Labels", "Order")),
                        ROOT / "Tools/spaces-tests/YumiSpaceNavigationTest.java"], check=True)
        subprocess.run(["java", "-cp", work, "org.telegram.messenger.yumigram.style.YumiSpaceNavigationTest"], check=True)
        subprocess.run(["java", ROOT / "Tools/player-tests/PlayerJavacParse.java", *(
            JAVA / "org/telegram/ui" / filename for filename in ("DialogsActivity.java", "MainTabsActivity.java"))], check=True)


if __name__ == "__main__":
    main()
