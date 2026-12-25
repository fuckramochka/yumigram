#!/usr/bin/env python3
"""Source-extracted Now Playing slider: no Android, actual account or media playback."""
from pathlib import Path
import os
import subprocess
import sys
import tempfile

root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[1]
source=(root/'TMessagesProj/src/main/java/org/telegram/ui/YumiDashboard.java').read_text()
legacy='private void seekNowPlaying(' not in source

def method(text, signature):
    start=text.index(signature)
    i=text.index('{',start)+1
    depth=1
    while depth:
        depth+=(text[i]=='{')-(text[i]=='}')
        i+=1
    return text[start:i]

start=source.index('        nowPlayingProgress.setOnSeekBarChangeListener(')
end=source.index('        LayoutParams nowPlayingProgressParams',start)
listener=source[start:end]
helper='' if legacy else method(source,'private void seekNowPlaying(')
if not legacy:
    bind=method(source,'private void bindNowPlaying()')
    assert 'nowPlayingBoundTrack = null;' in bind and 'nowPlayingBoundTrack = track;' in bind
    assert 'if (nowPlayingSeeking && nowPlayingBoundTrack != track) nowPlayingSeekTrack = null;' in bind
    assert 'nowPlayingBoundTrack = null;\n            nowPlayingSeekTrack = null;' in bind
    assert 'nowPlayingBoundTrack = nowPlayingSeekTrack = null;' in method(source,'void refresh()')
    assert 'fromUser && seekBar == nowPlayingProgress && !nowPlayingSeeking' in listener
    assert 'current != expected' in helper and 'isDashboardPollingCurrent(this)' in helper
valid_bind='' if legacy else bind[bind.index('        // Invalidate the original drag'):bind.index('        String title =',bind.index('        // Invalidate the original drag'))]
invalid_bind='' if legacy else bind[bind.index('            nowPlayingBoundTrack = null;'):bind.index('            setNowPlayingCover(null);')]
java=r'''
public class Check {
    static class MessageObject {
        int currentAccount; boolean music;
        MessageObject(int a, boolean m) { currentAccount=a; music=m; }
        boolean isMusic() { return music; }
    }
    static class MediaController {
        static MediaController INSTANCE=new MediaController();
        MessageObject playing, sought; boolean allow=true; int calls; float progress;
        static MediaController getInstance() {return INSTANCE;}
        MessageObject getPlayingMessageObject() {return playing;}
        boolean seekToProgress(MessageObject m,float p) {calls++;sought=m;progress=p;return allow;}
    }
    static class Owner {
        boolean current=true, resumed=true; int account=0,errors; YumiDashboard dashboard;
        boolean isSettingsAccountCurrent() {return current;}
        boolean isDashboardPollingCurrent(YumiDashboard d) {return current && resumed && dashboard==d;}
        void showSettingsAccountChanged(){errors++;}
        int getCurrentAccount(){return account;}
    }
    static class SeekBar {
        interface OnSeekBarChangeListener {
            void onProgressChanged(SeekBar v,int p,boolean fromUser);
            void onStartTrackingTouch(SeekBar v);
            void onStopTrackingTouch(SeekBar v);
        }
        int progress;
        OnSeekBarChangeListener listener;
        int getProgress(){return progress;}
        void setOnSeekBarChangeListener(OnSeekBarChangeListener l){listener=l;}
        void start(){listener.onStartTrackingTouch(this);}
        void progress(int p,boolean user){progress=p;listener.onProgressChanged(this,p,user);}
        void stop(){listener.onStopTrackingTouch(this);}
    }
    static class YumiDashboard {
        Owner owner=new Owner();
        SeekBar nowPlayingProgress;
        boolean nowPlayingSeeking;
        MessageObject nowPlayingBoundTrack, nowPlayingSeekTrack;
        int binds;
        YumiDashboard(){owner.dashboard=this; rebuild(); bindNowPlaying();}
        void rebuild() {
            nowPlayingProgress=new SeekBar();
            nowPlayingSeeking=false;
            nowPlayingBoundTrack=nowPlayingSeekTrack=null;
            LISTENER
        }
        // Only count/identity surrogates; assertions above anchor actual bind body.
        void bindNowPlaying(){
            binds++;
            MessageObject t=MediaController.INSTANCE.playing;
            MessageObject track=t;
            if(t!=null&&t.currentAccount==owner.account&&t.music){
                VALID_BIND
            } else {
                INVALID_BIND
            }
        }
        HELPER
    }
    static int checks;
    static void req(boolean ok,String why){checks++;if(!ok)throw new AssertionError(why);}
    static void setup(MessageObject t){MediaController.INSTANCE=new MediaController();MediaController.INSTANCE.playing=t;}
    public static void main(String[] args) {
        MessageObject a=new MessageObject(0,true), b=new MessageObject(0,true), c=new MessageObject(1,true);
        setup(a); YumiDashboard d=new YumiDashboard(); MediaController m=MediaController.INSTANCE;
        d.nowPlayingProgress.progress(450,true);
        if (LEGACY) {
            req(m.calls==0 && d.nowPlayingSeeking,"baseline keyboard/TalkBack leaves seek stuck");
            d.nowPlayingProgress.start();
            m.playing=b;
            d.nowPlayingProgress.stop();
            req(m.calls==1 && m.sought==b,"baseline stale drag seeks replacement track");
            System.out.println("REPRODUCED "+checks+" baseline seek defects; synthetic");
            return;
        }
        req(m.calls==1 && m.sought==a && m.progress==.45f && !d.nowPlayingSeeking,"direct accessibility/keyboard seeks bound track exactly once");
        d.nowPlayingProgress.progress(500,false);
        req(m.calls==1,"programmatic progress does not seek");
        for (int i=0;i<10;i++) d.nowPlayingProgress.progress(500+i,true);
        req(m.calls==11 && !d.nowPlayingSeeking,"one seek per direct user change; no feedback loop");
        d.nowPlayingProgress.start();
        for (int i=0;i<10;i++) d.nowPlayingProgress.progress(600+i,true);
        req(m.calls==11 && d.nowPlayingSeeking,"touch movement stays local until release");
        d.nowPlayingProgress.stop();
        req(m.calls==12 && m.progress==.609f && !d.nowPlayingSeeking && d.nowPlayingSeekTrack==null,"one touch release");
        d.nowPlayingProgress.stop();
        req(m.calls==12,"duplicate release inert");
        // Displayed track changed without the next poll.
        d.nowPlayingProgress.start(); d.nowPlayingProgress.progress(700,true);
        m.playing=b; d.bindNowPlaying(); d.nowPlayingProgress.progress(720,true);
        d.nowPlayingProgress.stop();
        req(m.calls==12 && d.nowPlayingBoundTrack==b && !d.nowPlayingSeeking,"touch release cannot seek replacement track");
        d.nowPlayingProgress.start();
        m.playing=a; d.bindNowPlaying();
        m.playing=b; d.bindNowPlaying();
        d.nowPlayingProgress.progress(740,true);
        d.nowPlayingProgress.stop();
        req(m.calls==12 && d.nowPlayingBoundTrack==b && !d.nowPlayingSeeking,"A→B→A identity cycle invalidates old drag");
        m.playing=a; d.nowPlayingProgress.progress(760,true);
        req(m.calls==12 && d.nowPlayingBoundTrack==a,"direct callback cannot seek unbound replacement track");
        d.nowPlayingProgress.progress(770,true);
        req(m.calls==13 && m.sought==a,"fresh direct action after bind works");
        m.playing=c; d.bindNowPlaying(); d.nowPlayingProgress.progress(780,true);
        req(m.calls==13,"wrong account rejected");
        m.playing=new MessageObject(0,false); d.bindNowPlaying();
        d.nowPlayingProgress.progress(790,true);
        req(m.calls==13,"nonmusic rejected");
        m.playing=a; d.bindNowPlaying();
        d.owner.current=false; d.nowPlayingProgress.progress(800,true);
        req(m.calls==13&&d.owner.errors==1,"owner guard");
        d.owner.current=true; d.owner.resumed=false; d.nowPlayingProgress.progress(810,true);
        req(m.calls==13,"paused view rejected");
        d.owner.resumed=true;
        SeekBar old=d.nowPlayingProgress;
        old.start(); old.progress(820,true); d.rebuild(); d.bindNowPlaying();
        old.stop(); old.progress(830,true);
        req(m.calls==13&&!d.nowPlayingSeeking,"stale replaced slider inert");
        m.allow=false; int count=d.binds;
        d.nowPlayingProgress.progress(850,true);
        req(m.calls==14 && d.binds==count+1 && !d.nowPlayingSeeking,"failed actual seek rebinds");
        m.allow=true;
        d.nowPlayingProgress.progress(-1,true);
        req(m.calls==15 && m.progress==0f,"bounded low seek");
        d.nowPlayingProgress.progress(2000,true);
        req(m.calls==16 && m.progress==1f,"bounded high seek");
        System.out.println("PASS "+checks+" source-exact touch/direct/rebinding seek assertions; synthetic");
    }
}
'''
java=java.replace('LISTENER',listener).replace('HELPER',helper).replace('INVALID_BIND',invalid_bind).replace('VALID_BIND',valid_bind).replace('LEGACY','true' if legacy else 'false')
with tempfile.TemporaryDirectory() as tmp:
    p=Path(tmp)/'Check.java';p.write_text(java)
    subprocess.run([os.environ.get('JAVAC','javac'),'-d',tmp,str(p)],check=True)
    subprocess.run(['java','-cp',tmp,'Check'],check=True)
