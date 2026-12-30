package org.telegram.ui;
import org.telegram.messenger.yumigram.style.InterfaceStyle;
public class OrbitSessionAudit {
 static int checks;
 static void yes(boolean pass,String why){checks++;if(!pass)throw new AssertionError(why);}
 public static void main(String... args){
  InterfaceStyle baseline=InterfaceStyle.STANDARD_TELEGRAM;
  for(int account=0;account<16;account++)for(InterfaceStyle style:InterfaceStyle.values()){
   YumiDepthOrbitSession s=new YumiDepthOrbitSession();
   s.bindOwner(account,21,style);
   s.select(4,7);yes(s.selectedIndex()==4,"root selection");
   s.openStyles(style);yes(s.stylesOpen(),"nested open");
   yes(YumiDepthOrbitSession.STYLES[s.selectedIndex()]==style,"currently active opens foreground");
   for(int i=0;i<4;i++){
    s.select(i,7);yes(s.selectedIndex()==i,"stable nested selection");
    InterfaceStyle candidate=YumiDepthOrbitSession.STYLES[i];
    InterfaceStyle target=s.nestedToggleTarget(i,style);
    yes(target==(candidate==style?baseline:candidate),"exclusive apply/revert");
   }
   int prior=s.selectedIndex();s.select(-1,7);s.select(4,7);yes(s.selectedIndex()==prior,"nested stale indices ignored");
   s.closeStyles();yes(!s.stylesOpen()&&s.selectedIndex()==4,"root selection restored");
   InterfaceStyle remembered=style==baseline?InterfaceStyle.YUMI:style;
   yes(s.rootToggleTarget(style)==(style==baseline?remembered:baseline),"root toggle real style fallback");
   yes(s.rootToggleTarget(baseline)==remembered,"same session remembers style");
   s.openStyles(style);s.select(3,7);
   s.bindOwner(account,21,baseline);yes(s.stylesOpen()&&s.selectedIndex()==3,"same owner rebuild preserves session");
   s.bindOwner(account,22,baseline);yes(!s.stylesOpen()&&s.selectedIndex()==0,"replacement account owner retires nested state");
   yes(s.rootToggleTarget(baseline)==InterfaceStyle.YUMI,"replacement owner no previous choice leak");
  }
  System.out.println("PASS "+checks+" native session assertions");
 }
}
