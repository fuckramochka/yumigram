from pathlib import Path
import subprocess,sys
repo=Path(sys.argv[1]).resolve();p='TMessagesProj/src/main/java/org/telegram/messenger/AndroidUtilities.java';base='c350160e9194215f36eabc895b7c34a916b4791c'
def show(rev):return subprocess.check_output(['git','show',f'{rev}:{p}'],cwd=repo,text=True)
def extract(src):
 a=src.index('    public static String formatShortDuration(int duration)');b=src.index('    public static final String[] numbersSignatureArray',a);return src[a:b]
source=show(base);actual=(repo/p).read_text();blob=subprocess.check_output(['git','rev-parse',f'{base}:{p}'],cwd=repo,text=True).strip();assert blob=='a647acc3f979a871a41b2ac690b3a7af233af34f'
Path('DurationOracle.java').write_text('import java.util.*;\nfinal class DurationOracle {\n'+extract(source)+'}\n')
print('baseline display methods blob',blob)

a=actual.index('    private static void appendDurationNumber(')
b=actual.index('    public static final String[] numbersSignatureArray',a)
Path('DurationFast.java').write_text('final class DurationFast {\n'+actual[a:b]+'}\n')
