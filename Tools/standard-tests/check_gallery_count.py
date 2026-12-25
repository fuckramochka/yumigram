#!/usr/bin/env python3
"""Exercise production gallery resume checks with synthetic cursors/queues only.

No gallery, Android app, permissions, files, media or account is accessed.
"""
from pathlib import Path
import subprocess
import sys
import tempfile

root = Path(sys.argv[1]).resolve() if len(sys.argv) > 1 else Path(__file__).resolve().parents[2]
source = (root / "TMessagesProj/src/main/java/org/telegram/messenger/MediaController.java").read_text()


def method(signature):
    start = source.index(signature)
    end = source.index("{", start) + 1
    depth = 1
    while depth:
        depth += (source[end] == "{") - (source[end] == "}")
        end += 1
    return source[start:end]


production = method("public static void checkGallery()")
if "private static int countGalleryRows(Uri uri)" in source:
    production += "\n" + method("private static int countGalleryRows(Uri uri)")

fixture = r"""
import java.util.*;

class GalleryCountFixture {
    static class Uri { final int kind; Uri(int i) { kind=i; } }
    static class Build { static class VERSION { static int SDK_INT=33; } }
    static class Manifest { static class permission {
        static final String READ_MEDIA_IMAGES="images", READ_MEDIA_VIDEO="videos",
            READ_MEDIA_AUDIO="audio", READ_EXTERNAL_STORAGE="storage";
    } }
    static class PackageManager { static final int PERMISSION_GRANTED=0; }
    static final Set<String> allowed=new HashSet<>();
    static class Context {
        int checkSelfPermission(String s) { return allowed.contains(s) ? 0 : -1; }
        Object getContentResolver() { return this; }
    }
    static class ApplicationLoader { static final Context applicationContext=new Context(); }
    static final int NULL=-1, EMPTY=-2, THROW=-3, MOVE_THROW=-4, CLOSE_THROW=-5;
    static final int[] results={0,0}, queries={0,0};
    static int closed, cursorCount, logged, reloads, cancelled, offUiMutations, assertions;
    static boolean ui=true;
    static final ArrayList<Runnable> worker=new ArrayList<>(), uiTasks=new ArrayList<>();
    static class Cursor implements AutoCloseable {
        final int result;
        boolean didClose;
        Cursor(int r) {result=r;cursorCount++;}
        boolean moveToNext() {
            if (result==MOVE_THROW) throw new SecurityException("synthetic cursor failure");
            return result!=EMPTY;
        }
        int getInt(int column) { require(column==0,"count column");return result==CLOSE_THROW?1:result; }
        public void close() {
            require(!didClose,"cursor closed once");
            didClose=true;closed++;
            if(result==CLOSE_THROW) throw new IllegalStateException("synthetic close failure");
        }
    }
    static class MediaStore {
        static class Images { static class Media {
            static final Uri EXTERNAL_CONTENT_URI=new Uri(0);
            static Cursor query(Object resolver, Uri uri, String[] projection, String selection, String args, String sort) {
                require(!ui,"query stays on worker");
                require(resolver==ApplicationLoader.applicationContext,"native resolver");
                require(Arrays.equals(projection,new String[]{"COUNT(_id)"})&&selection==null&&args==null&&sort==null,"native count projection");
                queries[uri.kind]++;
                int r=results[uri.kind];
                if(r==THROW) throw new SecurityException("synthetic permission failure");
                return r==NULL ? null : new Cursor(r);
            }
        } }
        static class Video { static class Media { static final Uri EXTERNAL_CONTENT_URI=new Uri(1); } }
    }
    static class FileLog { static void e(Throwable t) {logged++;} }
    static class Utilities {
        static final Queue globalQueue=new Queue();
        static class Queue {
            void postRunnable(Runnable r,long delay) { require(ui&&delay==2000,"original two-second resume scheduling");worker.add(r); }
        }
    }
    static class AndroidUtilities {
        static void runOnUIThread(Runnable r) { uiTasks.add(r); }
        static void cancelRunOnUIThread(Runnable r) {
            if(!ui)offUiMutations++;
            require(r==refreshGalleryRunnable,"same scheduled refresh");
            cancelled++;
        }
    }
    static class AlbumEntry {
        final List<Integer> photos;
        AlbumEntry(int n){photos=new ArrayList<>(Collections.nCopies(n,0));}
    }
    static AlbumEntry allMediaAlbumEntry, allPhotosAlbumEntry, allVideosAlbumEntry;
    static long galleryCheckGeneration;
    static Runnable refreshGalleryRunnable;
    static void loadGalleryPhotosAlbums(int guid) {if(!ui)offUiMutations++;require(guid==0,"original reload route");reloads++;}
    static void require(boolean condition,String detail) {
        assertions++;
        if(!condition) throw new AssertionError(detail);
    }
    static void publish(int photos, int videos) {
        allPhotosAlbumEntry=photos==0?null:new AlbumEntry(photos);
        allVideosAlbumEntry=videos==0?null:new AlbumEntry(videos);
        allMediaAlbumEntry=photos+videos==0?null:new AlbumEntry(photos+videos);
    }
    static void reset(int photos,int videos,int queriedPhotos,int queriedVideos) {
        ui=true;worker.clear();uiTasks.clear();
        reloads=cancelled=closed=cursorCount=logged=offUiMutations=0;
        queries[0]=queries[1]=0;
        Build.VERSION.SDK_INT=33;
        allowed.clear();allowed.add("images");allowed.add("videos");
        results[0]=queriedPhotos;results[1]=queriedVideos;
        publish(photos,videos);
        refreshGalleryRunnable=()->{};
    }
    static void runWorker(int i) {ui=false;worker.remove(i).run();ui=true;}
    static void runUI(int i) {ui=true;uiTasks.remove(i).run();}
    static void checkOnce() {
        checkGallery();
        while(!worker.isEmpty())runWorker(0);
        while(!uiTasks.isEmpty())runUI(0);
    }
    static void expect(int expected,String detail) {
        require(reloads==expected,detail+" reload count "+reloads+" expected "+expected);
        require(cancelled==expected,detail+" cancels "+cancelled);
        require(offUiMutations==0,detail+" shared refresh/reload state remains on UI");
        require((refreshGalleryRunnable==null)==(expected>0),detail+" refresh retention");
        require(cursorCount==closed,detail+" cursors "+closed+"/"+cursorCount);
    }

    public static void main(String[] args) {
        // Stable mixed gallery is the old implementation's repeat-full-scan defect.
        reset(10,3,10,3);checkOnce();expect(0,"unchanged mixed");
        reset(2,0,2,0);checkOnce();expect(0,"unchanged photo-only");
        reset(0,2,0,2);checkOnce();expect(0,"unchanged video-only");
        reset(0,2,0,3);checkOnce();expect(1,"video-only changed");
        reset(3,1,2,2);checkOnce();expect(1,"same total different composition");
        int matrix=0;
        for(int p=0;p<=5;p++)for(int v=0;v<=5;v++)if(p+v>0)
            for(int qp=0;qp<=5;qp++)for(int qv=0;qv<=5;qv++) {
                reset(p,v,qp,qv);checkOnce();
                expect(p==qp&&v==qv?0:1,"count matrix "+p+"/"+v+" -> "+qp+"/"+qv);
                require(queries[0]==1&&queries[1]==1,"one count per type");
                matrix++;
            }
        // Unknown results must not be converted to zero even with missing album type.
        for(int unknown:new int[]{NULL,EMPTY,THROW,MOVE_THROW,CLOSE_THROW}) {
            reset(3,0,3,unknown);checkOnce();expect(1,"unknown video count "+unknown);
            require(queries[0]==1&&queries[1]==1,"partial query isolated");
            reset(0,3,unknown,3);checkOnce();expect(1,"unknown photo count "+unknown);
            require(queries[0]==1&&queries[1]==1,"other query still runs");
        }
        reset(2,1,2,1);allowed.clear();checkOnce();expect(1,"permissions denied, conservative reload");
        require(queries[0]+queries[1]==0,"no denied provider access");
        for(String permission:new String[]{"images","videos","audio","storage"}) {
            reset(2,1,2,1);allowed.clear();allowed.add(permission);checkOnce();
            expect(0,"unchanged existing permission predicate "+permission);
            require(queries[0]==1&&queries[1]==1,"unchanged permissioned queries");
        }
        reset(2,1,2,1);Build.VERSION.SDK_INT=32;allowed.clear();allowed.add("storage");
        checkOnce();expect(0,"legacy authorized");require(queries[0]+queries[1]==2,"legacy counts");
        reset(2,1,2,1);Build.VERSION.SDK_INT=32;checkOnce();expect(1,"legacy no storage permission");
        require(queries[0]+queries[1]==0,"no unauthorized legacy query");
        reset(2,1,2,1);Build.VERSION.SDK_INT=23;checkOnce();expect(0,"pre24 unchanged guard");
        require(queries[0]+queries[1]==0,"no pre24 query");
        reset(0,0,0,0);checkOnce();expect(0,"no previous album unchanged guard");
        require(queries[0]+queries[1]==0,"no preexisting album query");
        reset(2,1,3,1);checkOnce();expect(1,"raw count includes skipped empty-path row");
        // Newer request invalidates older callback even if it arrives after newer result.
        reset(2,1,3,1);checkGallery();runWorker(0);
        results[0]=2;checkGallery();runWorker(0);runUI(1);runUI(0);
        expect(0,"older stale mismatch after newer unchanged");
        reset(2,1,3,1);checkGallery();runWorker(0);
        checkGallery();runWorker(0);runUI(0);runUI(0);
        expect(1,"only newest changed request reloads");
        reset(2,1,3,1);checkGallery();checkGallery();
        runWorker(1);results[0]=2;runWorker(0);runUI(1);runUI(0);
        expect(1,"reordered workers and UI callbacks retain newest generation");
        reset(2,1,THROW,1);checkGallery();runWorker(0);
        results[0]=2;checkGallery();runWorker(0);runUI(0);runUI(0);
        expect(0,"older failing query cannot force refresh");
        reset(2,1,2,1);allowed.clear();checkGallery();runWorker(0);
        allowed.add("storage");checkGallery();runWorker(0);runUI(1);runUI(0);
        expect(0,"older denied query cannot force refresh");
        // A newly published explicit load supersedes a delayed probe.
        reset(2,1,3,1);checkGallery();runWorker(0);publish(3,1);runUI(0);expect(0,"new published album");
        reset(2,1,4,1);checkGallery();runWorker(0);publish(3,1);runUI(0);expect(0,"newer publication wins stale mismatch");
        reset(2,1,THROW,1);checkGallery();runWorker(0);publish(4,1);runUI(0);expect(0,"new publication wins unknown");
        reset(2,1,3,1);checkGallery();runWorker(0);publish(0,0);runUI(0);expect(0,"cleared album supersedes probe");
        reset(2,1,3,1);checkGallery();runWorker(0);allPhotosAlbumEntry.photos.add(0);runUI(0);
        expect(0,"latest same-snapshot size used");
        reset(2,1,3,1);checkOnce();expect(1,"same snapshot known mismatch");
        System.out.println("Gallery count: "+matrix+" synthetic photo/video count combinations, "+assertions+" assertions passed");
    }
"""
with tempfile.TemporaryDirectory() as tmp:
    java = Path(tmp, "GalleryCountFixture.java")
    java.write_text(fixture + production + "\n}\n")
    subprocess.run(["java", str(java)], check=True)
