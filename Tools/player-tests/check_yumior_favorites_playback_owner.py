#!/usr/bin/env python3
"""Exercise source-extracted active favorite identity, reopen, and rendered actions.
All playlist wrappers and media behavior are synthetic. No files/audio/network/account data."""
from pathlib import Path
import tempfile, subprocess, os
root = Path(__file__).resolve().parents[2]
base = root/'TMessagesProj/src/main/java/org/telegram'
media=(base/'messenger/MediaController.java').read_text()
page=(base/'ui/YumiMusicFavoritesActivity.java').read_text()
def block(s, signature):
    start=s.index(signature); end=s.index('{',start)+1; level=1
    while level:
        level+=(s[end]=='{')-(s[end]=='}');end+=1
    return s[start:end]
assert 'currentYumiFavoritesPlaylist = false;' in block(media,'private void clearPlaylist(')
assert 'currentYumiFavoritesPlaylist = preserveOrder;' in block(media,'private boolean setPlaylistInternal(')
assert 'return setPlaylistInternal(messageObjects, current, mergeDialogId, false, null, 0, true);' in block(media,'public boolean setPlaylistPreservingOrder(')
fill=block(page,'protected void fillItems(')
assert 'PlaybackAction action = playbackAction(track, playing, paused);' in fill
assert 'row.object2 = action;' in fill
assert 'action == PlaybackAction.RESUME' in fill and 'R.drawable.filled_gift_pause_24' in fill
assert 'setStateDescription(v, current ? playbackState : null)' in fill
click=block(page,'protected void onClick(')
assert click.index('if (item.object2 != action) { refresh(); return; }') < click.index('controller.playMessage(playing)')
assert 'getActiveYumiFavoritesPlaylist(currentAccount, owner)' in block(page,'private void reload(')
fixture=r'''
import java.util.*;
class MessageObject {
 final int currentAccount, id; final long dialog;
 Doc doc; boolean music=true;
 MessageObject(int account,long owner,int id,long document){
  currentAccount=account;dialog=owner;this.id=id;doc=new Doc(document);
 }
 Doc getDocument(){return doc;}
 int getId(){return id;}
 long getDialogId(){return dialog;}
 boolean isMusic(){return music;}
}
class Doc{long id;Doc(long id){this.id=id;}}
class UserConfig {
 static int MAX_ACCOUNT_COUNT=16,selectedAccount=1;
 static long[] owners=new long[16]; static{owners[1]=42;owners[2]=99;}
 static UserConfig getInstance(int a){UserConfig c=new UserConfig();c.account=a;return c;}
 int account; long getClientUserId(){return owners[account];}
}
class MediaController {
 static MediaController singleton=new MediaController();
 static MediaController getInstance(){return singleton;}
 boolean currentYumiFavoritesPlaylist, paused;
 MessageObject playingMessageObject;
 final ArrayList<MessageObject> playlist=new ArrayList<>();
 int resumes, pauses, starts;
 MessageObject getPlayingMessageObject(){return playingMessageObject;}
 boolean isMessagePaused(){return paused;}
 boolean playMessage(MessageObject exact){if(exact!=playingMessageObject)throw new AssertionError("not exact active wrapper");resumes++;paused=false;return true;}
 boolean pauseMessage(MessageObject exact){if(exact!=playingMessageObject)throw new AssertionError("not exact active wrapper");pauses++;paused=true;return true;}
 boolean setPlaylistPreservingOrder(ArrayList<MessageObject> queue,MessageObject selected,long owner){
  if(!queue.contains(selected))throw new AssertionError("wrong queue");
  starts++;playlist.clear();playlist.addAll(queue);
  playingMessageObject=selected;paused=false;currentYumiFavoritesPlaylist=true;
  return true;
 }
 ACTIVE
}
class YumiMusicLibrary {
 static long[] docs={10,20,30}; static int synthetic=-1000;
 static ArrayList<MessageObject> messages(int account,long owner){
  ArrayList<MessageObject> fresh=new ArrayList<>();
  for(long id:docs)fresh.add(new MessageObject(account,owner,--synthetic,id));
  return fresh;
 }
}
class YumiLocale {static String getString(int id){return "";}}
class R{static class string {static int YumiMusicFavoritesPlayFailed=1;}}
class View {}
class UItem {int id=1;Object object,object2;}
public class Test {
 enum PlaybackAction { PLAY, RESUME, PAUSE }
 static final int TRACK=1;
 int currentAccount=1;
 long owner=42;
 final ArrayList<MessageObject> tracks=new ArrayList<>();
 int refreshes;
 void updateReorderAction(){}
 void refresh(){refreshes++;}
 Object getParentActivity(){return null;} // never launch UI/player
 Object getResourceProvider(){return null;}
 METHODS
 UItem render(MessageObject m){
  UItem i=new UItem();i.object=m;
  MediaController c=MediaController.getInstance();
  i.object2=playbackAction(m,c.getPlayingMessageObject(),c.isMessagePaused());
  return i;
 }
 static int checks;
 static void check(boolean valid,String why){checks++;if(!valid)throw new AssertionError(why);}
 public static void main(String[] args){
  MediaController c=MediaController.getInstance();
  MessageObject a=new MessageObject(1,42,-11,10), b=new MessageObject(1,42,-12,20), removed=new MessageObject(1,42,-13,40);
  c.currentYumiFavoritesPlaylist=true; c.playingMessageObject=a;c.playlist.addAll(List.of(a,b,removed));
  ArrayList<MessageObject> owned=c.getActiveYumiFavoritesPlaylist(1,42);
  check(owned.size()==3&&owned.get(0)==a&&owned.get(1)==b,"exact queue wrappers");
  owned.clear();check(c.playlist.size()==3,"snapshot cannot mutate controller queue");
  Test fresh=new Test();fresh.reload();
  check(fresh.tracks.size()==3&&fresh.tracks.get(0)==a&&fresh.tracks.get(1)==b,"new fragment retains queue identity");
  check(fresh.tracks.get(2)!=removed&&fresh.documentId(fresh.tracks.get(2))==30,"removed queue entry never resurrected");
  UItem pause=fresh.render(a);
  check(pause.object2==PlaybackAction.PAUSE,"render active pause icon");
  fresh.onClick(pause,new View(),0,0f,0f);
  check(c.pauses==1&&c.resumes==0&&c.starts==0,"exact pause without restarting queue");
  fresh.onClick(pause,new View(),0,0f,0f);
  check(c.pauses==1&&c.resumes==0&&c.starts==0,"stale pause must not resume");
  Test reopened=new Test();reopened.reload();
  check(reopened.tracks.get(0)==a,"paused queue still exact wrapper");
  UItem resume=reopened.render(a);
  check(resume.object2==PlaybackAction.RESUME,"reopened paused icon");
  reopened.onClick(resume,new View(),0,0f,0f);
  check(c.resumes==1&&c.starts==0,"exact resume without restarting queue");
  reopened.onClick(resume,new View(),0,0f,0f);
  check(c.pauses==1&&c.resumes==1,"stale resume must not pause");
  UItem oldPlay=reopened.render(b);
  check(oldPlay.object2==PlaybackAction.PLAY,"other favorite rendered play");
  c.playingMessageObject=b;
  reopened.onClick(oldPlay,new View(),1,0f,0f);
  check(c.pauses==1&&c.resumes==1&&c.starts==0,"stale PLAY does not pause newly active row");
  c.playingMessageObject=a;
  reopened.onClick(oldPlay,new View(),1,0f,0f);
  check(c.starts==1&&c.playingMessageObject==b,"actual play route still runs once");
  check(c.getActiveYumiFavoritesPlaylist(1,42).size()==3,"new queue retained");
  c.currentYumiFavoritesPlaylist=false;
  check(c.getActiveYumiFavoritesPlaylist(1,42).isEmpty(),"ordinary queue rejected even same wrappers");
  Test ordinary=new Test();ordinary.reload();
  check(ordinary.tracks.get(1)!=b&&ordinary.playbackAction(ordinary.tracks.get(1),b,false)==PlaybackAction.PLAY,"ordinary queue doc collision does not claim active");
  c.currentYumiFavoritesPlaylist=true;
  check(c.getActiveYumiFavoritesPlaylist(-1,42).isEmpty()&&c.getActiveYumiFavoritesPlaylist(16,42).isEmpty(),"invalid account rejected");
  check(c.getActiveYumiFavoritesPlaylist(1,0).isEmpty()&&c.getActiveYumiFavoritesPlaylist(1,99).isEmpty(),"wrong owner rejected");
  UserConfig.selectedAccount=2;check(c.getActiveYumiFavoritesPlaylist(1,42).isEmpty(),"unselected slot rejected"); UserConfig.selectedAccount=1;
  UserConfig.owners[1]=77;check(c.getActiveYumiFavoritesPlaylist(1,42).isEmpty()&&c.getActiveYumiFavoritesPlaylist(1,77).isEmpty(),"slot replacement cannot reuse old wrappers");UserConfig.owners[1]=42;
  MessageObject[] invalid={new MessageObject(2,42,-20,50),new MessageObject(1,77,-20,50),new MessageObject(1,42,20,50),new MessageObject(1,42,-20,0),new MessageObject(1,42,-20,20),new MessageObject(1,42,-20,50),new MessageObject(1,42,-20,50),null};
  invalid[5].music=false;invalid[6].doc=null;
  for(int j=0;j<invalid.length;j++){
   c.playlist.add(invalid[j]);
   check(c.getActiveYumiFavoritesPlaylist(1,42).isEmpty(),"malformed/mixed/duplicate queue rejects "+j);
   c.playlist.remove(c.playlist.size()-1);
  }
  c.playingMessageObject=new MessageObject(1,42,-12,20);
  check(c.getActiveYumiFavoritesPlaylist(1,42).isEmpty(),"active must be exact pointer owned by playlist");
  c.playingMessageObject=null;
  check(c.getActiveYumiFavoritesPlaylist(1,42).isEmpty(),"retired queue rejected");
  System.out.println(checks+" actual favorite queue/reopen/rendered playback action assertions passed (synthetic)");
 }
}
'''
methods='\n'.join(block(page,n) for n in ['private long documentId(','private MessageObject currentFavorite(','private boolean ownerCurrent(','private PlaybackAction playbackAction(','private void reload(','protected void onClick('])
fixture=fixture.replace(' ACTIVE',block(media,'public ArrayList<MessageObject> getActiveYumiFavoritesPlaylist(')).replace(' METHODS',methods)
jdk=Path(os.environ.get('JAVA_HOME',str(root.parent/'T8-QA/jdk')))
with tempfile.TemporaryDirectory(prefix='yumior-favorites-playback-') as td:
    p=Path(td);(p/'Test.java').write_text(fixture)
    stubs={
        'android/widget/Toast.java':'package android.widget;public class Toast{public static int LENGTH_LONG=1; public static Toast makeText(Object c,String t,int d){return new Toast();}public void show(){}}',
        'org/telegram/ui/music/YumiMusicPlayer.java':'package org.telegram.ui.music;public class YumiMusicPlayer{public static YumiMusicPlayer open(Object a,Object p){throw new AssertionError("no device player expected");}public void show(){}}',
        'org/telegram/messenger/yumigram/YumiDiagnostics.java':'package org.telegram.messenger.yumigram;public class YumiDiagnostics{public enum Event{TRACK_PLAY_FAILED}public static void record(Event e){throw new AssertionError("unexpected playback failure");}}',
    }
    for name,source in stubs.items():
        f=p/name;f.parent.mkdir(parents=True,exist_ok=True);f.write_text(source)
    subprocess.run([str(jdk/'bin/javac'),'-d',td,*map(str,p.rglob('*.java'))],check=True)
    subprocess.run([str(jdk/'bin/java'),'-cp',td,'Test'],check=True)
