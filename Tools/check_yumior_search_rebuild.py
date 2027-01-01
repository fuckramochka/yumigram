"""Execute production search-rebuild resets and listener bodies against isolated JVM fixtures."""
from pathlib import Path
import re
import subprocess
from tempfile import TemporaryDirectory

root = Path(__file__).resolve().parents[1] / "TMessagesProj/src/main/java/org/telegram/ui"

def block(src, needle, offset=0):
    start = src.index(needle, offset)
    first = src.index("{", start)
    depth = 0
    for end in range(first, len(src)):
        if src[end] == "{":
            depth += 1
        elif src[end] == "}":
            depth -= 1
            if not depth:
                return src[first+1:end]
    raise AssertionError(needle)

routes = [
    ("Hub", "YumiSettingsActivity", "settingsQuery", "editText"),
    ("Diagnostics", "YumiDiagnosticsActivity", "query", "value"),
    ("Favorites", "YumiMusicFavoritesActivity", "query", "input"),
]
classes = []
presentation=(root/"YumiSettingsPresentation.java").read_text().replace("package org.telegram.ui;","")
hub=(root/"YumiSettingsActivity.java").read_text()
search_transition=block(hub,"private void setSettingsSearchOpen(boolean open)")

for name, filename, query, parameter in routes:
    source = (root / (filename + ".java")).read_text()
    create = block(source, "public View createView(Context context)")
    before_fill, after_fill = create.split("fragmentView = super.createView(context);", 1)
    # A closed new toolbar and adapter must agree on the first synchronous fill.
    resets = re.findall(r"^\s*((?:settingsQuery|settingsSearchItem|settingsSearchHint|query)\s*=\s*(?:\"\"|null);)\s*$",
                        before_fill, re.M)
    assert f'{query} = "";' in resets, filename
    assert (len(resets) == 3 if name == "Hub" else len(resets) == 1), (filename, resets)
    assert "final View searchHost = fragmentView;" in after_fill, filename
    assert "setIsSearchField(true)" in after_fill and "openSearchField" not in after_fill, filename
    oncollapse = block(after_fill, "void onSearchCollapse()")
    onexpand = block(after_fill, "void onSearchExpand()") if name == "Hub" else ""
    ontext = block(after_fill, f"void onTextChanged(android.widget.EditText {parameter})")
    onreorder = block(after_fill, "reorderAction.setOnClickListener(v ->") if name == "Favorites" else ""
    bind_presentation = ""
    if name == "Hub":
        assert "presentation.bindOwner(currentAccount, settingsOwner);" in before_fill
        bind_presentation = "presentation.bindOwner(0,owner);"
    classes.append(f'''
    static class {name} extends Fixture {{
      void beforeFill() {{ {' '.join(resets)} {bind_presentation} }}
      String activeQuery() {{ return {query}; }}
      boolean ownsAccount() {{ return {str(name != "Diagnostics").lower()}; }}
      Listener newView() {{
        beforeFill();
        check(activeQuery().isEmpty(),"adapter initial fill has no hidden search");
        check(category==3 && period==2 && errors && reorderMode && tracks.size()==3 && owner==42,
              "unrelated state was retained");
        fragmentView = new View();
        simpleActionBar = new Bar();
        settingsSearchItem = simpleActionBar;
        final View searchHost = fragmentView;
        return new Listener() {{
          void collapse() {{ {oncollapse} }}
          void expand() {{ {onexpand} }}
          void text(android.widget.EditText {parameter}) {{ {ontext} }}
          void reorder() {{ {onreorder} }}
        }};
      }}
    }}''')

java = r'''
import java.util.*;
public class SearchRebuild {
 static class android {static class widget {
   static class EditText {
     String text="";
     CharSequence getText(){return text;}
   }
 }}
 static class View {}
 static class Bar {
   final android.widget.EditText field=new android.widget.EditText();
   boolean visible;
   boolean isSearchFieldVisible(){return visible;}
   android.widget.EditText getSearchField(){return field;}
 }
 static abstract class Listener {
   abstract void collapse();abstract void expand();
   abstract void text(android.widget.EditText field);abstract void reorder();
 }
 static abstract class Fixture {
   View fragmentView;
   Bar simpleActionBar,settingsSearchItem;
   String settingsSearchHint="old hint", query="",settingsQuery="";
   boolean isFinished,accountCurrent=true,errors=true,reorderMode=true;
   int category=3,period=2,refreshes,reorderRebinds;
   long owner=42;
   List<Integer> tracks=List.of(1,2,3);
   boolean ownerCurrent(){return accountCurrent;}
   boolean isSettingsAccountCurrent(){return accountCurrent;}
   final YumiSettingsPresentation presentation=new YumiSettingsPresentation();
   class Dashboard {
     boolean orbitActive=true;
     void setDepthOrbitActive(boolean active){orbitActive=active;}
     void stopReleaseStatusPolling(){}
     void refresh(){orbitActive=presentation.showOrbit();}
   }
   void updateSettingsList(){refresh();}
   void scrollSettingsToTop(){}
   void setSettingsSearchOpen(boolean open){SEARCH_TRANSITION}
   final Dashboard dashboard=new Dashboard();
   void updateReorderAction(){reorderRebinds++;}
   void refresh(){refreshes++;}
   // Hub query update itself is covered by check_yumi_search_dispatch.py.
   // These fixtures execute the actual new-view reset/callback paths.
   void applySettingsQuery(String next){
      if(isFinished||!accountCurrent||settingsQuery.equals(next))return;
      settingsQuery=next;refresh();
   }
   abstract Listener newView();
   abstract String activeQuery();
   abstract boolean ownsAccount();
 }
 CLASSES
 static void check(boolean condition,String message){
   if(!condition)throw new AssertionError(message);
 }
 static void enter(Fixture f, Listener l,String text){
    var field=f.simpleActionBar.field;field.text=text;l.text(field);
 }
 static void verify(Fixture f){
   Listener retired=f.newView();
   f.simpleActionBar.visible=true;retired.expand();enter(f,retired,"old");
   if(f instanceof Hub)check(!f.dashboard.orbitActive&&f.presentation.isSearchOpen(),"search expansion retires orbit host");
   check(f.activeQuery().equals("old"),"old field filters");
   var oldField=f.simpleActionBar.field;
   Listener current=f.newView();
   check(f.activeQuery().isEmpty()&&!f.simpleActionBar.visible,"new field is closed and unfiltered");
   f.simpleActionBar.visible=true;current.expand();enter(f,current,"new");
   int previous=f.refreshes;
   oldField.text="stale";retired.text(oldField);retired.collapse();retired.expand();
   check(f.activeQuery().equals("new")&&f.refreshes==previous,"retired toolbar cannot overwrite new query");
   if(f instanceof Hub)check(!f.dashboard.orbitActive,"retired toolbar cannot reactivate host");
   current.text(oldField);
   check(f.activeQuery().equals("new"),"foreign input cannot overwrite new query");
   if(f instanceof Favorites){
      boolean mode=f.reorderMode;
      retired.reorder();
      check(f.reorderMode==mode,"retired toolbar cannot change reorder");
   }
   f.simpleActionBar.visible=false;current.collapse();
   check(f.activeQuery().isEmpty(),"collapse clears current query");previous=f.refreshes;
   if(f instanceof Hub)check(f.dashboard.orbitActive==!f.presentation.isListMode()&&!f.presentation.isSearchOpen(),"search collapse restores previous chosen mode");
   enter(f,current,"hidden");
   check(f.activeQuery().isEmpty()&&f.refreshes==previous,"collapsed field cannot filter invisibly");
   f.simpleActionBar.visible=true;current.expand();enter(f,current,"again");
   int count=f.refreshes;enter(f,current,"again");
   check(f.refreshes==count,"equal query does not rebind");
   if(f.ownsAccount()){
      f.accountCurrent=false;enter(f,current,"foreign account");current.collapse();
      check(f.activeQuery().equals("again"),"retired account search ignored");
      if(f instanceof Hub)check(!f.dashboard.orbitActive,"stale account collapse cannot reactivate orbit");
      f.accountCurrent=true;
   }
   f.isFinished=true;enter(f,current,"closed fragment");current.collapse();
   check(f.activeQuery().equals("again"),"finished fragment ignored");
   if(f instanceof Hub)check(!f.dashboard.orbitActive,"finished fragment cannot reactivate orbit");
 }
 public static void main(String[] args){
   verify(new Hub());
   Hub list=new Hub();list.presentation.bindOwner(0,list.owner);list.presentation.setListMode(true);list.dashboard.orbitActive=false;
   verify(list);
   verify(new Diagnostics());verify(new Favorites());
   System.out.println("PASS: hub, diagnostics and favorites new-view reset and stale callbacks; unrelated filters/reorder/data retained");
 }
}
'''.replace("CLASSES", "\n".join(classes)).replace("SEARCH_TRANSITION",search_transition)
with TemporaryDirectory() as tmp:
    source = Path(tmp) / "SearchRebuild.java"
    source.write_text(java+"\n"+presentation)
    subprocess.run(["java", "-m", "jdk.compiler/com.sun.tools.javac.Main", "-d", tmp, str(source)], check=True)
    subprocess.run(["java", "-cp", tmp, "SearchRebuild"], check=True)
