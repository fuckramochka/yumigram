#!/usr/bin/env python3
"""Check the production Java contrast selector on a JVM; no Android build."""
from pathlib import Path
import subprocess
import tempfile

base = Path(__file__).resolve().parents[1]
java = (base / "TMessagesProj/src/main/java/com/exteragram/messenger/badges/YumiBadgeDrawable.java").read_text()
methods = "    static int pigment" + java.split("    static int pigment", 1)[1].split("    @Override public void draw", 1)[0]
harness = """
public class BadgeContrastCheck {
    static class Color { static final int WHITE=0xffffffff, BLACK=0xff000000; }
    // Only AndroidX color arithmetic is substituted in this JVM harness.
    static class ColorUtils {
        static int blendARGB(int c,int d,float t){
            int out=0;
            for(int shift:new int[]{0,8,16,24})
                out|=(int)(((c>>>shift)&255)*(1-t)+((d>>>shift)&255)*t)<<shift;
            return out;
        }
        static int setAlphaComponent(int c,int a){return (c&0xffffff)|(a<<24);}
        static double channel(int c){double s=c/255.0;return s<=.04045?s/12.92:Math.pow((s+.055)/1.055,2.4);}
        static double luminance(int c){return .2126*channel((c>>>16)&255)+.7152*channel((c>>>8)&255)+.0722*channel(c&255);}
        static double calculateContrast(int a,int b){
            double first=luminance(a),second=luminance(b);
            return (Math.max(first,second)+.05)/(Math.min(first,second)+.05);
        }
    }
    METHODS
    static void verify(boolean b,String msg){if(!b)throw new AssertionError(msg);}
    public static void main(String[] args){
        int pigment=0xff6850db;
        var panels=new int[]{0xff635edd,0xff9a97e8,0xff6460dd};
        var old=new int[]{0xff333333,0xffffffff,0xff333333};
        for(int i=0;i<panels.length;i++){
            int inset=highContrastInset(panels[i],old[i]);
            double before=ColorUtils.calculateContrast(old[i],panels[i]);
            double after=ColorUtils.calculateContrast(inset,panels[i]);
            verify(before<3&&after>=4.5,"Layers interior stroke must stand out");
            System.out.printf(java.util.Locale.ROOT,"%d: %.2f → %.2f:1%n",i+1,before,after);
        }
        // An already readable theme pigment is kept instead of forced B/W.
        verify(highContrastInset(0xff1b2130,0xffe5d7b2)==0xffe5d7b2,"preserve readable theme pigment");
        verify(highContrastInset(0xff1b2130,0x88e5d7b2)==0xffe5d7b2,"use actual opaque paint pigment");
        verify(pigment(pigment,0xff4da0eb,false)==0xff635edd,"identical existing accent blend");
    }
}
"""
with tempfile.TemporaryDirectory() as tmp:
    path = Path(tmp) / "BadgeContrastCheck.java"
    path.write_text(harness.replace("METHODS", methods))
    subprocess.run(["java", str(path)], check=True)
