#!/usr/bin/env python3
"""Exercise exact visual music-night ownership during ProfileActivity view rebuild."""
from pathlib import Path
import subprocess
import tempfile

root=Path(__file__).resolve().parents[2]
ui=root/"TMessagesProj/src/main/java/org/telegram/ui"
p=(ui/"ProfileActivity.java").read_text()
g=(ui/"Stars/ProfileGiftsView.java").read_text()

def method(s,signature):
    start=s.index(signature)
    end=s.index("{",start)+1
    depth=1
    while depth:
        ch=s[end]; depth+=(ch=="{")-(ch=="}");end+=1
    return s[start:end]

methods="\n".join(method(p,sig) for sig in (
    "private void bindProfileMusicGroove()",
    "private void retireProfileMusicGroove()",
    "private void setProfileV2MusicNight(float night)",
))
assert "retireProfileMusicGroove();" in method(p,"public void clearViews()")
assert "retireProfileMusicGroove();" in method(p,"public void onFragmentDestroy()")
assert p.rindex("retireProfileMusicGroove();", 0, p.index("giftsView = new ProfileGiftsView")) < p.index("giftsView = new ProfileGiftsView") < p.index("bindProfileMusicGroove();")
assert "giftsView.setMusicGrooveListener(this::setProfileV2MusicNight)" not in p

# Verified original source still delivers groove on animator updates; listener
# installation/uninstallation use only the real setMusicGrooveListener contract.
animator=method(g,"public void setMusicPlaying(boolean playing)")
assert "musicClubAnimator.addUpdateListener" in animator and "notifyMusicGrooveChanged();" in animator
setter=method(g,"public void setMusicGrooveListener(MusicGrooveListener listener)")
notifier=method(g,"private void notifyMusicGrooveChanged()")
night_setter=method(g,"public void setMusicNight(float night)")
harness=r"""
class GrooveOwnerCheck {
    interface MusicGrooveListener {void onMusicGrooveChanged(float groove);}
    static class Utilities {static float clamp01(float x){return Math.min(1,Math.max(0,x));}}
    static class View {int invalidations;void invalidate(){invalidations++;}}
    static class TopView extends View {boolean hasColorById=true;}
    static class ProfileGiftLayer extends View {
       MusicGrooveListener musicGrooveListener;
       float musicNight,reportedMusicGroove=-1,visibleGroove;
       float getVisibleMusicGroove(){return visibleGroove;}
       boolean ensureProfileGiftOwnerCurrent(){return true;} // retained account owner tested separately
       void deliver(float night){visibleGroove=night;notifyMusicGrooveChanged();}
""" + setter + "\n" + notifier + "\n" + night_setter + r"""
    }
    private float profileV2MusicNight;
    private int profileMusicGrooveGeneration;
    ProfileGiftLayer giftsView;
    TopView topView=new TopView();
    View listView=new View(),fragmentView=new View();
    int currentAccount=0;long peer=10;
    long getDialogId(){return peer;}
""" + methods + r"""
    void create() {retireProfileMusicGroove();giftsView=new ProfileGiftLayer();bindProfileMusicGroove();}
    static void check(boolean x,String why){if(!x)throw new AssertionError(why);}
    static void near(float a,float b,String why){check(Math.abs(a-b)<.00001f,why);}
    public static void main(String[] args){
       GrooveOwnerCheck c=new GrooveOwnerCheck();
       c.create();
       ProfileGiftLayer old=c.giftsView;
       old.deliver(.8f);
       near(c.profileV2MusicNight,.8f,"initial color groove");
       MusicGrooveListener stale=old.musicGrooveListener;
       int frames=c.listView.invalidations;
       c.retireProfileMusicGroove();
       near(c.profileV2MusicNight,0,"clear reset");
       near(old.musicNight,0,"old view reset");
       check(old.musicGrooveListener==null,"listener retired");
       stale.onMusicGrooveChanged(.9f); // queued callback after clear but before replacement
       near(c.profileV2MusicNight,0,"queued old callback before rebuild");
       check(c.listView.invalidations==frames,"old callbacks cannot cause palette repaint");
       c.create();
       ProfileGiftLayer fresh=c.giftsView;
       fresh.deliver(.2f);
       stale.onMusicGrooveChanged(.95f);
       old.deliver(.98f);
       near(c.profileV2MusicNight,.2f,"old and fresh same account/peer");
       near(fresh.musicNight,.2f,"old callback cannot darken fresh gifts");
       c.topView.hasColorById=false;
       fresh.deliver(.6f);
       near(c.profileV2MusicNight,0,"absent peer-color stops override");
       c.topView.hasColorById=true;
       fresh.deliver(.7f);
       near(c.profileV2MusicNight,.7f,"color reapplied current source");
       c.currentAccount=1;
       fresh.deliver(.9f);
       near(c.profileV2MusicNight,.7f,"wrong-account callback ignored");
       c.create();
       near(c.profileV2MusicNight,0,"new-account reset");
       c.giftsView.deliver(.3f);
       c.peer=11;
       c.giftsView.deliver(.6f);
       near(c.profileV2MusicNight,.3f,"wrong-peer callback ignored");
       c.retireProfileMusicGroove();
       near(c.profileV2MusicNight,0,"destroy reset");
       check(c.giftsView.musicGrooveListener==null,"destroy unregister");
       c.retireProfileMusicGroove();
       near(c.profileV2MusicNight,0,"repeated destroy safe");
       System.out.println("PASS: real groove callback and listener APIs; clear/rebuild same scope, stale callbacks, absent/readded peer color, changed account/peer, teardown idempotent");
    }
}
"""
with tempfile.TemporaryDirectory() as tmp:
    java=Path(tmp)/"GrooveOwnerCheck.java";java.write_text(harness)
    subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main","-d",tmp,str(java)],check=True)
    subprocess.run(["java","-cp",tmp,"GrooveOwnerCheck"],check=True)
