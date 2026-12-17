#!/usr/bin/env python3
"""Execute the profile's real audio beat wiring with a detached stub controller."""
from pathlib import Path
import subprocess
import sys
import tempfile

root = Path(__file__).resolve().parents[2]
file = Path("TMessagesProj/src/main/java/org/telegram/ui/ProfileActivity.java")
source = (root / file).read_text() if len(sys.argv)==1 else subprocess.check_output(
    ["git","show",f"{sys.argv[1]}:{file}"],cwd=root,text=True
)
def method(marker):
    start = source.index(marker)
    left = source.index("{", start)
    depth = 0
    for i in range(left,len(source)):
        if source[i]=="{":depth+=1
        if source[i]=="}":
            depth-=1
            if depth==0:return source[start:i+1]
    raise AssertionError("could not read "+marker)

assert "attachVisibleProfileAudioBeat();" in method("public void onResume()"), "returning to a rebuilt profile must attach the currently enabled beat listener"
assert "setProfileAudioBeatListener(" not in method("public boolean onFragmentCreate()")
for terminal in ("onPause", "clearViews", "onFragmentDestroy"):
    assert "detachProfileAudioBeat();" in method(f"public void {terminal}()"), terminal+" left a live callback"
code = method("private void attachVisibleProfileAudioBeat()") + "\n" + method("private void detachProfileAudioBeat()")
harness = """
public class ProfileBeatLifecycle {
    static class UserConfig { static int selectedAccount=1; }
    interface Beat {
        void pulse(int account,long dialog,float beat,float bass,float energy,boolean analyzed);
    }
    static class MediaController {
        static final MediaController INSTANCE=new MediaController();
        static MediaController getInstance(){return INSTANCE;}
        Object owner;
        Beat listener;
        void setProfileAudioBeatListener(Object owner,Beat listener){this.owner=owner;this.listener=listener;}
        void clearProfileAudioBeatListener(Object owner){if(this.owner==owner){this.owner=null;listener=null;}}
    }
    static class Row {
        int paints;
        void setMusicPulse(float a,float b,float c){paints++;}
        void setMusicPulse(float a,float b,float c,boolean z){paints++;}
    }
    final int currentAccount=1;
    long getDialogId(){return 5L;}
    boolean v2;
    boolean isProfileV2User(){return v2;}
    Object fragmentView=new Object();
    volatile int profileAudioBeatGeneration;
    float profileMusicBeat,profileMusicBass,profileMusicEnergy;
    boolean profileMusicAnalyzed;
    final Row giftsView=new Row(),musicView=new Row();
    METHODS
    static void expect(boolean b,String label){if(!b)throw new AssertionError(label);}
    public static void main(String[] args){
        var p=new ProfileBeatLifecycle();
        var media=MediaController.INSTANCE;
        p.attachVisibleProfileAudioBeat();
        expect(media.listener==null,"legacy profile must not request audio analysis");
        p.v2=true;p.attachVisibleProfileAudioBeat();
        Beat first=media.listener;
        expect(first!=null,"existing profile attaches after toggling V2 on");
        first.pulse(2,5,.8f,.8f,.8f,true);
        first.pulse(1,6,.8f,.8f,.8f,true);
        expect(p.musicView.paints==0,"wrong account or dialog ignored");
        first.pulse(1,5,.8f,.8f,.8f,true);
        expect(p.musicView.paints==1&&p.giftsView.paints==1,"a correct event reaches both attached visible rows");
        UserConfig.selectedAccount=2; first.pulse(1,5,.8f,.8f,.8f,true);
        expect(p.musicView.paints==1,"live selected account guard");
        UserConfig.selectedAccount=1;
        p.detachProfileAudioBeat();
        expect(media.listener==null&&p.profileMusicBeat==0&&!p.profileMusicAnalyzed,"pause or rebuild stops analysis and resets displayed pulse");
        int afterDetach=p.musicView.paints;
        first.pulse(1,5,.8f,.8f,.8f,true);
        expect(p.musicView.paints==afterDetach,"queued stale callback ignored");
        p.attachVisibleProfileAudioBeat();
        expect(media.listener!=null&&media.listener!=first,"return to same V2 installs new callback");
        first.pulse(1,5,.8f,.8f,.8f,true);
        expect(p.musicView.paints==afterDetach,"callback from prior view/visibility session rejected");
        p.v2=false;p.attachVisibleProfileAudioBeat();
        expect(media.listener==null,"switching off stops beat effect without destroying fragment");
        p.v2=true;p.fragmentView=null;p.attachVisibleProfileAudioBeat();
        expect(media.listener==null,"no detached profile subscriber");
        System.out.println("Profile audio: repeated V2 changes, pause/rebuild, account/dialog, and stale callbacks passed");
    }
}
"""
with tempfile.TemporaryDirectory() as tmp:
    path=Path(tmp)/"ProfileBeatLifecycle.java"
    path.write_text(harness.replace("METHODS",code))
    subprocess.run(["java",str(path)],check=True)
