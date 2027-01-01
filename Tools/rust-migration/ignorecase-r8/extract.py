from pathlib import Path
import subprocess,sys
repo=Path(sys.argv[1]).resolve();p='TMessagesProj/src/main/java/org/telegram/messenger/AndroidUtilities.java';base='c350160e9194215f36eabc895b7c34a916b4791c'
def show(rev):return subprocess.check_output(['git','show',f'{rev}:{p}'],cwd=repo,text=True)
def block(src):
 a=src.index('    public static int indexOfIgnoreCase(');b=src.index('    public static float distance(',a);return src[a:b]
source=show(base);actual=(repo/p).read_text();blob=subprocess.check_output(['git','rev-parse',f'{base}:{p}'],cwd=repo,text=True).strip();assert blob=='a647acc3f979a871a41b2ac690b3a7af233af34f'
Path('IndexOracle.java').write_text('final class IndexOracle {\n'+block(source)+'}\n')
print('T32 exact block; single 2-argument indexOfIgnoreCase method, no fromIndex overload')

Path('IndexProduction.java').write_text('final class IndexProduction {\n'+block(actual)+'}\n')
