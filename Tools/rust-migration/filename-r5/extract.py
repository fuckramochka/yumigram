from pathlib import Path
import subprocess,sys
repo=Path(sys.argv[1]).resolve();p='TMessagesProj/src/main/java/org/telegram/messenger/FileLoader.java'
base='c350160e9194215f36eabc895b7c34a916b4791c'
def show(rev):return subprocess.check_output(['git','show',f'{rev}:{p}'],cwd=repo,text=True)
def method(src):
 a=src.index('    public static String fixFileName(String fileName)');b=src.index('    public static String getDocumentFileName(',a);return src[a:b]
source=show(base);actual=(repo/p).read_text();blob=subprocess.check_output(['git','rev-parse',f'{base}:{p}'],cwd=repo,text=True).strip();print('baseline blob',blob)
assert blob=='b1d54ae325cabfb29e4fa771f1c650a76fc00ce0',blob
old=method(source)
Path('FilenameOracle.java').write_text('final class FilenameOracle {\n'+old+'}\n')
# Preserve exact original regex bytes when deriving precompiled comparator.
line=next(x.strip() for x in old.splitlines() if '.replaceAll(' in x)
pattern=line.split('replaceAll(',1)[1].rsplit(', "")',1)[0]
Path('FilenamePattern.java').write_text('final class FilenamePattern {\n private static final java.util.regex.Pattern UNSAFE=java.util.regex.Pattern.compile('+pattern+');\n static String fixFileName(String s){return s==null?null:UNSAFE.matcher(s).replaceAll("").trim();}\n}\n')

a=actual.index('    private static boolean isRemovedFilenameChar(char c)')
b=actual.index('    public static String getDocumentFileName(',a)
Path('FilenameFast.java').write_text('final class FilenameFast {\n'+actual[a:b]+'}\n')
