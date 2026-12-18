package org.telegram.messenger.yumigram.media;

import android.graphics.Bitmap;
import java.nio.charset.StandardCharsets;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=30, manifest=Config.NONE, application=android.app.Application.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class StaticSvgNativeTest {
    private byte[] svg(String viewport, String body) {
        return ("<svg xmlns=\"http://www.w3.org/2000/svg\" " + viewport + ">" + body + "</svg>").getBytes(StandardCharsets.UTF_8);
    }
    @Test public void primitivePixelsAndLetterbox() {
        byte[] b=svg("viewBox=\"10 20 40 20\"", "<g><rect x=\"10\" y=\"20\" width=\"40\" height=\"20\" fill=\"#f00\"/><circle cx=\"20\" cy=\"30\" r=\"4\" fill=\"#0f0\"/></g>");
        Bitmap bmp=StaticSvgCanvas.render(b,80,80);
        assertNotNull(bmp);
        assertEquals(0,bmp.getPixel(5,5));
        assertEquals(0xffff0000,bmp.getPixel(60,40));
        assertEquals(0xff00ff00,bmp.getPixel(20,40));
        bmp.recycle();
    }
    @Test public void solidStrokeAndNoFill() {
        byte[] b=svg("width=\"20\" height=\"20\"", "<line x1=\"1\" y1=\"10\" x2=\"19\" y2=\"10\" stroke=\"#123456\" stroke-width=\"4\"/>");
        Bitmap bmp=StaticSvgCanvas.render(b,40,40);
        assertNotNull(bmp);
        assertEquals(0xff123456,bmp.getPixel(20,20));
        assertEquals(0,bmp.getPixel(20,10));
        bmp.recycle();
    }
    @Test public void rejectsUnsupportedSemantics() {
        for(String shape:new String[]{"<path d=\"M0 0 L9Z\"/>","<rect width=\"6\" height=\"6\" rx=\"2\"/>","<g fill=\"white\"><circle r=\"2\"/></g>","<circle r=\"4\" opacity=\"1\"/>","<image href=\"http://invalid\"/>","<circle r=\"4\"><line/></circle>","<animate/>","<circle r=\"4\" fill=\"url(#p)\"/>","<circle r=\"4\" style=\"fill:white\"/>","<g transform=\"matrix(1 0 0 1 0 0)\"/>"}) {
            assertNull(shape,StaticSvgCanvas.render(svg("viewBox=\"0 0 20 20\"",shape),40,40));
        }
        byte[] good=svg("width=\"20\" height=\"20\"", "<circle r=\"4\"/>");
        assertNull(StaticSvgCanvas.render(good,513,1));
        assertNull(StaticSvgCanvas.render(good,1,0));
    }

    @Test public void boundedPathDrawsAndRejectsMalformedCommands() {
        String box="viewBox=\"0 0 20 20\"";
        byte[] b=svg(box, "<path d=\"M2 2 H18 V18 H2 Z M6 6 Q10 2 14 6 C16 8 16 12 14 14 L6 14 Z\" fill=\"#f50\"/>");
        Bitmap bmp=StaticSvgCanvas.render(b,40,40);
        assertNotNull(bmp);
        assertEquals(0xffff5500,bmp.getPixel(8,8));
        assertEquals(0,bmp.getPixel(1,1));
        bmp.recycle();
        for(String d:new String[]{"L1 2","M0 0 L5", "M,0 0 L1 2", "M0 0 L1-2", "M0 0 Q4097 2 3 4", "M0 0 l1 2", "M0 0 A1 2 3 4 5 6 7", "M0 0 Z L1 2", "M0 0 "+"L1 2 ".repeat(128)}) {
            assertNull(d,StaticSvgCanvas.render(svg(box,"<path d=\""+d+"\"/>"),40,40));
        }
        String many="<path d=\"M0 0 "+"L1 2 ".repeat(120)+"\"/>";
        assertNull(StaticSvgCanvas.render(svg(box,many.repeat(3)),40,40));
    }
}
