#!/usr/bin/env python3
"""Compile and exercise actual Yumigram plugin-cell routing methods, without Android or plugins.

No downloads, network connections, accounts, plugin loading, or plugin execution are performed.
Provide an already installed JVM and the project's pinned Kotlin 2.2.21 compiler dependencies
from Maven Central in a local directory (verify each artifact with the repository checksum):
  org.jetbrains.kotlin:kotlin-compiler-embeddable:2.2.21
  org.jetbrains.kotlin:kotlin-stdlib:2.2.21
  org.jetbrains.kotlin:kotlin-script-runtime:2.2.21
  org.jetbrains.kotlin:kotlin-reflect:1.6.10
  org.jetbrains.kotlin:kotlin-daemon-embeddable:2.2.21
  org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm:1.8.0
  org.jetbrains:annotations:13.0

Run the candidate fixture:
  python3 Tools/standard-tests/check_yumior_plugin_owner_kotlin.py --compiler-dir /path/to/jars
Optionally reproduce the historical failures with local git object 51d5489:
  python3 Tools/standard-tests/check_yumior_plugin_owner_kotlin.py --compiler-dir /path/to/jars \
    --baseline 51d54890657a84ef0126bc0cc57fb1f220b5795e

Only the real togglePlugin callback, PluginCell.Factory equality/diff functions, and current
bound-owner predicate are extracted; fake in-memory UI, adapter, and controller are test seams.
Validates callback retirement and model identity, not the full Android renderer/build, layout,
TalkBack, plugin engine runtime, network, or device behavior.
"""

from __future__ import annotations

import argparse
import os
from pathlib import Path
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[2]
ACTIVITY = "TMessagesProj/src/main/java/com/exteragram/messenger/plugins/ui/PluginsActivity.kt"
CELL = "TMessagesProj/src/main/java/com/exteragram/messenger/plugins/ui/components/PluginCell.kt"
JARS = (
    "kotlin-compiler-embeddable-2.2.21.jar",
    "kotlin-stdlib-2.2.21.jar",
    "kotlin-script-runtime-2.2.21.jar",
    "kotlin-reflect-1.6.10.jar",
    "kotlin-daemon-embeddable-2.2.21.jar",
    "kotlinx-coroutines-core-jvm-1.8.0.jar",
    "annotations-13.0.jar",
)
BASELINE_FAILURES = {
    "recycle": "completion must not alter recycled plugin B",
    "generation": "stale view completion ignored",
    "staleClick": "stale recycled cell click must not dispatch",
    "identity": "real IDs distinguish colliding hashes",
}

# Fake in-memory dependencies surround verbatim source fragments; they never run a plugin.
FIXTURE = r"""

open class View
class Plugin(private val id:String, private val name:String=id, var enabled:Boolean=false, var notResponding:Boolean=false) {
 fun getId()=id
 fun getName()=name
 fun isEnabled()=enabled
 fun isNotResponding()=notResponding
 override fun equals(other:Any?)=other is Plugin && id==other.id
 override fun hashCode()=id.hashCode()
}
class PluginCell(var plugin:Plugin?):View() {
 var pluginCellDelegate:Any?=Any()
 var checked=plugin?.enabled?:false
 var directMutations=0
 fun setChecked(value:Boolean, animated:Boolean){checked=value;directMutations++}
 fun rebind(next:Plugin){plugin=next; checked=next.enabled}
@@BOUND_GUARD@@
}
class PluginsController {
 val plugins=mutableMapOf<String,Plugin>()
 var pending:((String?)->Unit)?=null
 var dispatches=0
 fun setPluginEnabled(pluginId:String,targetValue:Boolean,callback:(String?)->Unit) {dispatches++;pending=callback}
 companion object { private val singleton=PluginsController(); fun getInstance()=singleton }
}
object AndroidUtilities {
 val ui=ArrayList<()->Unit>()
 fun runOnUIThread(action:()->Unit){ui.add(action)}
 fun addToClipboard(value:String)=true
 fun drain(){while(ui.isNotEmpty())ui.removeAt(0).invoke()}
}
object PluginsWatchdog{fun showNotRespondingAlert(plugin:Plugin){}}
object R{
 object raw{const val error=1}
 object string{const val PluginEnableError=2;const val PluginDisableError=3;const val TextCopied=4}
}
object LocaleController {
 fun formatString(res:Int,name:String)=name
 fun getString(res:Int)=""
}
object LocaleUtils{fun createCopySpan(a:PluginsActivity)=Unit}
class Bulletin(val report:()->Unit){fun show(){report()}}
class BulletinFactory{
 fun createSimpleBulletin(res:Int,msg:String,span:Unit,action:()->Unit)=Bulletin{reports++}
 fun createCopyBulletin(msg:String)=Bulletin{}
 companion object {var reports=0;fun of(a:PluginsActivity)=BulletinFactory()}
}
class Adapter{var updates=0;fun update(animated:Boolean){updates++}}
class ListView{val adapter=Adapter()}
interface Delegate{fun togglePlugin(view:View)}
class PluginsActivity{
 var viewGeneration=1L
 var fragmentView:Any?=Any()
 var parentActivity:Any?=Any()
 val listView=ListView()
 fun delegate(plugin:Plugin)=object:Delegate{
@@TOGGLE@@

 }
}
class UItem(val id:Int,val `object`:Any?,val intValue:Int=0)
interface FactoryBase {
 fun equals(a:UItem,b:UItem):Boolean
 fun contentsEquals(a:UItem,b:UItem):Boolean
}
class Factory:FactoryBase {
@@FACTORY@@

}
private var assertions=0
fun yes(condition:Boolean,label:String){assertions++; check(condition){label}}
data class Fixture(val a:Plugin,val b:Plugin,val cell:PluginCell,val fragment:PluginsActivity)
fun fixture():Fixture{
 val c=PluginsController.getInstance()
 c.plugins.clear();c.pending=null;c.dispatches=0;BulletinFactory.reports=0;AndroidUtilities.ui.clear()
 val a=Plugin("Aa");val b=Plugin("BB");c.plugins[a.getId()]=a;c.plugins[b.getId()]=b
 return Fixture(a,b,PluginCell(a),PluginsActivity())
}
fun complete(error:String?){val c=PluginsController.getInstance();c.pending!!.invoke(error);AndroidUtilities.drain()}
fun main(args:Array<String>){
 val c=PluginsController.getInstance()
 val mode=args.firstOrNull()?:"all"
 if(mode=="all"||mode=="recycle"){
  val f=fixture();f.fragment.delegate(f.a).togglePlugin(f.cell)
  yes(c.dispatches==1,"real action admitted")
  f.cell.rebind(f.b);f.a.enabled=true;complete(null)
  yes(f.cell.plugin===f.b,"cell owner B")
  yes(!f.cell.checked&&f.cell.directMutations==0,"completion must not alter recycled plugin B")
  yes(f.fragment.listView.adapter.updates==1,"actual adapter refreshed")
 }
 if(mode=="all"||mode=="generation"){
  val f=fixture();f.fragment.delegate(f.a).togglePlugin(f.cell)
  f.fragment.viewGeneration++;complete("error")
  yes(f.fragment.listView.adapter.updates==0&&BulletinFactory.reports==0,"stale view completion ignored")
 }
 if(mode=="all"||mode=="staleClick"){
  val f=fixture();val stale=f.fragment.delegate(f.a);f.cell.rebind(f.b)
  stale.togglePlugin(f.cell)
  yes(c.dispatches==0,"stale recycled cell click must not dispatch")
 }
 if(mode=="all"||mode=="replacement"){
  val f=fixture();f.fragment.delegate(f.a).togglePlugin(f.cell)
  c.plugins[f.a.getId()]=Plugin(f.a.getId());complete("error")
  yes(f.fragment.listView.adapter.updates==1,"adapter refreshes replacement")
  yes(BulletinFactory.reports==0,"stale owner's error not presented on replacement")
 }
 if(mode=="all"||mode=="error"){
  val f=fixture();f.fragment.delegate(f.a).togglePlugin(f.cell);complete("error")
  yes(!f.cell.checked&&f.cell.directMutations==0,"failed request uses actual state")
  yes(f.fragment.listView.adapter.updates==1&&BulletinFactory.reports==1,"current error shown and refreshes")
 }
 if(mode=="all"||mode=="identity"){
  val f=fixture();val factory=Factory()
  val a=UItem(f.a.hashCode(),f.a)
  val b=UItem(f.b.hashCode(),f.b)
  yes(a.id==b.id,"test hash collision")
  yes(!factory.equals(a,b),"real IDs distinguish colliding hashes")
  val replacement=UItem(a.id,Plugin(f.a.getId()))
  yes(factory.equals(a,replacement),"replacement same logical ID")
  yes(!factory.contentsEquals(a,replacement),"replacement requires fresh bind")
  yes(factory.contentsEquals(a,UItem(a.id,f.a)),"same identity/state no redundant rebind")
  yes(!factory.contentsEquals(a,UItem(a.id,f.a,2)),"state bit change refreshes")
 }
 println("PASS "+assertions+" extracted actual Kotlin callback and item diff assertions")
}

"""


def source(path: str, revision: str | None) -> str:
    if revision is None:
        return (ROOT / path).read_text(encoding="utf-8")
    return subprocess.check_output(
        ["git", "show", f"{revision}:{path}"], cwd=ROOT, text=True
    )


def between(text: str, start: str, end: str) -> str:
    begin = text.index(start)
    return text[begin : text.index(end, begin)]


def render(revision: str | None) -> str:
    activity = source(ACTIVITY, revision)
    cell = source(CELL, revision)
    toggle = between(
        activity,
        "            override fun togglePlugin(view: View) {",
        "            override fun openPluginSettings()",
    )
    factory = between(
        cell,
        "        override fun equals(a: UItem, b: UItem)",
        "        override fun isClickable(): Boolean = false",
    )
    guard_start = "    fun isBoundTo(candidate: Plugin): Boolean ="
    if guard_start in cell:
        bound_guard = between(cell, guard_start, "\n\n")
    elif revision is not None:
        # The historical implementation never called this seam.
        bound_guard = (
            " fun isBoundTo(candidate:Plugin): Boolean = "
            "plugin === candidate && pluginCellDelegate != null"
        )
    else:
        raise AssertionError("Candidate lost its bound-owner predicate")
    return (
        FIXTURE.replace("@@TOGGLE@@", toggle)
        .replace("@@FACTORY@@", factory)
        .replace("@@BOUND_GUARD@@", bound_guard)
    )


def run(command: list[str], *, expect_success: bool = True) -> subprocess.CompletedProcess:
    result = subprocess.run(
        command, cwd=ROOT, text=True, stdout=subprocess.PIPE, stderr=subprocess.PIPE
    )
    if expect_success and result.returncode != 0:
        raise RuntimeError(
            f"Command failed with exit code {result.returncode}:\n"
            + result.stdout + result.stderr
        )
    return result


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--compiler-dir", required=True, type=Path)
    parser.add_argument("--java", default="java")
    parser.add_argument("--baseline", help="Optional pre-fix revision already present in local git")
    args = parser.parse_args()

    compiler_dir = args.compiler_dir.resolve()
    jars = [compiler_dir / name for name in JARS]
    missing = [str(path) for path in jars if not path.is_file()]
    if missing:
        parser.error("missing local Kotlin 2.2.21 dependencies: " + ", ".join(missing))
    compiler_cp = os.pathsep.join(map(str, jars))
    stdlib = compiler_dir / "kotlin-stdlib-2.2.21.jar"
    annotations = compiler_dir / "annotations-13.0.jar"
    compiler_cmd = [args.java, "-cp", compiler_cp, "org.jetbrains.kotlin.cli.jvm.K2JVMCompiler"]
    compile_cp = os.pathsep.join(map(str, (stdlib, annotations)))

    with tempfile.TemporaryDirectory(prefix="yumior-plugin-owner-") as temp:
        work = Path(temp)

        def compile_fixture(label: str, revision: str | None) -> list[str]:
            src = work / f"{label}.kt"
            out = work / label
            out.mkdir()
            src.write_text(render(revision), encoding="utf-8")
            run(
                compiler_cmd
                + ["-no-stdlib", "-no-reflect", "-classpath", compile_cp,
                   "-jvm-target", "17", "-d", str(out), str(src)]
            )
            return [args.java, "-cp", os.pathsep.join(map(str, (out, stdlib))),
                    label.capitalize() + "Kt"]

        if args.baseline:
            baseline = compile_fixture("baseline", args.baseline)
            for mode, expected_message in BASELINE_FAILURES.items():
                result = run(baseline + [mode], expect_success=False)
                if result.returncode == 0 or expected_message not in result.stderr:
                    raise AssertionError(
                        f"Baseline failed to reproduce {mode}:\n" + result.stdout + result.stderr
                    )
                print(f"Expected baseline failure ({mode}): {expected_message}", flush=True)

        candidate = run(compile_fixture("candidate", None))
        if "PASS 16 extracted actual Kotlin callback and item diff assertions" not in candidate.stdout:
            raise AssertionError(candidate.stdout + candidate.stderr)
        print(candidate.stdout.strip(), flush=True)


if __name__ == "__main__":
    main()
