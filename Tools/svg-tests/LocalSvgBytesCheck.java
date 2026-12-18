package org.telegram.messenger.yumigram.media;
import java.io.ByteArrayInputStream;
import org.telegram.messenger.yumigram.media.*;
public class LocalSvgBytesCheck {
    public static void main(String[] args) throws Exception {
       int cap=StaticSvgGate.MAX_BYTES;
       check(LocalSvgBytes.read(new ByteArrayInputStream(new byte[cap])).length==cap);
       var tooBig=new ByteArrayInputStream(new byte[cap+80]);
       check(LocalSvgBytes.read(tooBig)==null);
       check(tooBig.available()==79);
       check(LocalSvgBytes.read(new ByteArrayInputStream(new byte[0]))==null);
       check(LocalSvgBytes.isSvg("test.SvG", "application/octet-stream"));
       check(LocalSvgBytes.isSvg("noext", "IMAGE/SVG+XML"));
       check(!LocalSvgBytes.isSvg("image.svg.pdf", "application/pdf"));
       check(LocalSvgBytes.safeBasename("4_125253.svg"));
       for(String name:new String[]{"../doc.svg","x/1.svg","file:///x.svg","a\\doc.svg","a..svg"}) check(!LocalSvgBytes.safeBasename(name));
       System.out.println("13 bounded read, classification and trusted basename cases passed");
    }
    static void check(boolean b) { if(!b)throw new AssertionError(); }
}
