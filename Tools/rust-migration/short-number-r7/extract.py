from pathlib import Path
import subprocess,sys
repo=Path(sys.argv[1]).resolve();base='c350160e9194215f36eabc895b7c34a916b4791c'
loc='TMessagesProj/src/main/java/org/telegram/messenger/LocaleController.java';utils='TMessagesProj/src/main/java/org/telegram/messenger/AndroidUtilities.java'
def show(rev,path):return subprocess.check_output(['git','show',f'{rev}:{path}'],cwd=repo,text=True)
def extract(src,a,b):return src[src.index(a):src.index(b,src.index(a))]
oldloc=show(base,loc);oldutils=show(base,utils)
actualLoc=(repo/loc).read_text();actualUtils=(repo/utils).read_text()
short=extract(oldloc,'    public static String formatShortNumber(int number','    public static String formatUserStatus(')
whole=extract(oldutils,'    public static String formatWholeNumber(int v','    public static byte[] decodeQuotedPrintable(')
actualShort=extract(actualLoc,'    public static String formatShortNumber(int number','    public static String formatUserStatus(')
actualWhole=extract(actualUtils,'    public static String formatWholeNumber(int v','    public static byte[] decodeQuotedPrintable(')
assert whole.replace('return String.format(Locale.ENGLISH, "%s%s", AndroidUtilities.formatCount((int) num_), numbersSignatureArray[count]);','return AndroidUtilities.formatCount((int) num_) + numbersSignatureArray[count];')==actualWhole, 'unexpected whole-number rounding/locale behavior change'
# Both oracle/candidate use exact current formatCount owner, already qualified.
count=extract(actualUtils,'    public static String formatCount(int count)','    public static final String[] numbersSignatureArray')
suffix=extract(actualUtils,'    public static final String[] numbersSignatureArray','    public static String formatWholeNumber(int v')
Path('NumberOracle.java').write_text('import java.util.*;\nfinal class NumberOracle {\n'+short+count+suffix+whole.replace('AndroidUtilities.formatCount','formatCount')+'}\n')
Path('NumberFast.java').write_text('import java.util.*;\nfinal class NumberFast {\n'+actualShort+count+suffix+actualWhole.replace('AndroidUtilities.formatCount','formatCount')+'}\n')
print('T32 source blobs',subprocess.check_output(['git','rev-parse',f'{base}:{loc}'],cwd=repo,text=True).strip(),subprocess.check_output(['git','rev-parse',f'{base}:{utils}'],cwd=repo,text=True).strip())

assert subprocess.check_output(['git','rev-parse',f'{base}:{loc}'],cwd=repo,text=True).strip()=='559fa8e82e420869934a2668ac762b0916fa14f0'
assert subprocess.check_output(['git','rev-parse',f'{base}:{utils}'],cwd=repo,text=True).strip()=='a647acc3f979a871a41b2ac690b3a7af233af34f'
