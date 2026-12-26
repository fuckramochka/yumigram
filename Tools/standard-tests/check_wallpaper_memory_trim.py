#!/usr/bin/env python3
"""Host replay of actual OS trim routing and real LruCache, with API36 signature gate.
No Android process, bitmap memory/RSS, or device exit behavior is measured here.
"""
from pathlib import Path
import os
import shutil
import subprocess
import tempfile

root = Path(__file__).resolve().parents[2]
msg = root / 'TMessagesProj/src/main/java/org/telegram/messenger'
app = (msg / 'ApplicationLoader.java').read_text()
loader = (msg / 'ImageLoader.java').read_text()

def block(s, needle):
    i = s.index(needle)
    j = s.index('{', i) + 1
    depth = 1
    while depth:
        depth += (s[j] == '{') - (s[j] == '}')
        j += 1
    return s[i:j]

callback = block(app, 'public void onTrimMemory(int level)')
trim = block(loader, 'static void trimWallpaperCacheIfInitialized()')
cache = block(loader, 'wallpaperMemCache = new LruCache<BitmapDrawable>')
assert 'entryRemoved' not in cache, 'wallpaper eviction must never recycle'
assert 'bitmapUseCounts' not in trim and 'getInstance(' not in trim and 'clearMemory(' not in trim
assert 'memCache.evictAll' not in trim and 'lottieMemCache' not in trim
assert 'protected void entryRemoved(boolean evicted, String key, T oldValue, T newValue) {}' in (msg/'LruCache.java').read_text()
assert 'public void clearMemory() {\n        smallImagesMemCache.evictAll();\n        memCache.evictAll();\n        lottieMemCache.evictAll();\n    }' in loader

java = shutil.which('java')
javac = shutil.which('javac')
qa = root.parent / 'T8-QA'
if not java or not javac:
    java = str(qa/'jdk/bin/java')
    javac = str(qa/'jdk/bin/javac')

with tempfile.TemporaryDirectory() as temp:
    p = Path(temp)
    (p/'org/telegram/messenger').mkdir(parents=True)
    (p/'org/telegram/utils/twidget').mkdir(parents=True)
    shutil.copyfile(msg/'LruCache.java', p/'org/telegram/messenger/LruCache.java')
    (p/'org/telegram/utils/twidget/WidgetEngineService.java').write_text('''package org.telegram.utils.twidget;
public final class WidgetEngineService {
    public static boolean isolated;
    public static boolean isEngineProcess() { return isolated; }
}''')
    (p/'Replay.java').write_text('''import org.telegram.messenger.LruCache;
import org.telegram.utils.twidget.WidgetEngineService;
class Application {
    static final int TRIM_MEMORY_RUNNING_CRITICAL=15, TRIM_MEMORY_BACKGROUND=40;
    int calls, latest;
    public void onTrimMemory(int level) { calls++; latest=level; }
}
class ApplicationLoader extends Application {
    @Override CALLBACK
}
class ImageLoader {
    static volatile ImageLoader Instance;
    static int created;
    ImageLoader() { created++; }
    static ImageLoader getInstance() { if (Instance==null) Instance=new ImageLoader(); return Instance; }
    static class Drawable { boolean recycled; }
    static class Cache extends LruCache<Drawable> {
        Cache() { super(100); }
        @Override protected void entryRemoved(boolean e, String k, Drawable d, Drawable n) {d.recycled=true;}
    }
    final LruCache<Drawable> wallpaperMemCache=new LruCache<>(100);
    final Cache memCache=new Cache(), smallImagesMemCache=new Cache(), lottieMemCache=new Cache();
    TRIM
}
public class Replay {
    static int n;
    static void require(boolean x) { n++; if (!x) throw new AssertionError("check "+n); }
    public static void main(String[] args) {
        ApplicationLoader app=new ApplicationLoader();
        app.onTrimMemory(40);
        require(app.calls==1 && app.latest==40);
        require(ImageLoader.Instance==null && ImageLoader.created==0);
        ImageLoader loader=ImageLoader.getInstance();
        ImageLoader.Drawable normal=new ImageLoader.Drawable(), small=new ImageLoader.Drawable(), animated=new ImageLoader.Drawable();
        loader.memCache.put("common",normal); loader.smallImagesMemCache.put("small",small); loader.lottieMemCache.put("lottie",animated);
        ImageLoader.Drawable active=new ImageLoader.Drawable();
        for(int level:new int[]{0,5,10,20,39}) {
            loader.wallpaperMemCache.put("a@a_f",active);
            app.onTrimMemory(level);
            require(app.latest==level && loader.wallpaperMemCache.get("a@a_f")==active);
        }
        WidgetEngineService.isolated=true;
        app.onTrimMemory(40);
        require(app.calls==7 && loader.wallpaperMemCache.size()==1);
        WidgetEngineService.isolated=false;
        for(int level:new int[]{15,40,60,80}) {
            loader.wallpaperMemCache.put("a@a_f",active);
            app.onTrimMemory(level);
            require(app.latest==level && loader.wallpaperMemCache.size()==0);
            require(loader.wallpaperMemCache.getFilterKeys("a")==null);
            require(!active.recycled);
            require(loader.memCache.get("common")==normal && !normal.recycled);
            require(loader.smallImagesMemCache.get("small")==small && !small.recycled);
            require(loader.lottieMemCache.get("lottie")==animated && !animated.recycled);
        }
        require(ImageLoader.created==1 && app.calls==11);
        System.out.println("OS wallpaper trim host replay: "+n+" checks passed");
    }
}
'''.replace('CALLBACK',callback).replace('    TRIM\n','    '+trim+'\n',1))
    files=[str(x) for x in p.rglob('*.java')]
    subprocess.run([javac,'-d',str(p)]+files,check=True)
    subprocess.run([java,'-cp',str(p),'Replay'],check=True)
    api=qa/'android/android.jar'
    if api.exists():
        api_file=p/'Api36.java'
        api_file.write_text('import android.app.Application;\nclass Api36 extends Application { @Override '+callback+' }')
        subprocess.run([javac,'-cp',str(api)+os.pathsep+str(p),'-d',str(p),str(api_file)],check=True)
        print('API36 exact Application.onTrimMemory override compiled')
    else:
        print('API36 jar unavailable; host replay only')
