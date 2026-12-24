package org.telegram.ui;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Random;
import javax.imageio.ImageIO;

/** Reference render of the Android corner geometry using a live list-local gradient. */
public final class ProfileV2CornerGeometryCheck {
    private static int checks;
    private static void require(boolean condition, String what) {
        checks++;
        if (!condition) throw new AssertionError(what);
    }

    private static Graphics2D graphics(BufferedImage bitmap) {
        Graphics2D g = bitmap.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        return g;
    }

    private static void gradient(BufferedImage bitmap, LinearGradientPaint gradient) {
        Graphics2D g = graphics(bitmap);
        g.setPaint(gradient);
        g.fillRect(0,0,bitmap.getWidth(),bitmap.getHeight());
        g.dispose();
    }

    private static void corner(Graphics2D g, int corner, int left, int top, int right, int bottom) {
        final float radius = ProfileV2CornerGeometry.radius(left,top,right,bottom);
        final float cx = ProfileV2CornerGeometry.centerX(corner,left,right);
        final float cy = ProfileV2CornerGeometry.centerY(corner,top,bottom);
        Path2D.Float mask = new Path2D.Float(Path2D.WIND_EVEN_ODD);
        Rectangle2D.Float square = new Rectangle2D.Float(left,top,right-left,bottom-top);
        mask.append(square,false);
        mask.append(new Ellipse2D.Float(cx-radius,cy-radius,2*radius,2*radius),false);
        g.clip(square);
        g.fill(mask);
    }

    private static BufferedImage draw(LinearGradientPaint gradient, Color card, Color backgroundGray,
                                      int cardTop, int animatedRadius, boolean corrected) {
        BufferedImage bitmap = new BufferedImage(180,420,BufferedImage.TYPE_INT_ARGB);
        gradient(bitmap,gradient);
        Graphics2D g = graphics(bitmap);
        g.setColor(card);
        final int left = 20, top = cardTop, right = 160, bottom = cardTop + 72;
        g.fillRect(left,top,right-left,bottom-top);
        g.dispose();
        final int r = animatedRadius;
        for (int n=0;n<4;n++) {
            int a = (n&1)==0?left:right-r, b = n<2?top:bottom-r;
            Graphics2D cornerGraphics = graphics(bitmap);
            cornerGraphics.setPaint(corrected ? gradient : backgroundGray);
            corner(cornerGraphics,n,a,b,a+r,b+r);
            cornerGraphics.dispose();
        }
        return bitmap;
    }

    public static void main(String[] args) throws Exception {
        Random random = new Random(4334025);
        for (int i=0;i<10000;i++) {
            float x = random.nextFloat()*1200, y = random.nextFloat()*1400-400;
            float r = random.nextFloat()*26+1;
            for(int corner = 0; corner<4;corner++){
                float cx = ProfileV2CornerGeometry.centerX(corner,x,x+r);
                float cy = ProfileV2CornerGeometry.centerY(corner,y,y+r);
                require(cx == ((corner&1)==0?x+r:x),"mirrored center x");
                require(cy == (corner<2?y+r:y),"mirrored center y");
                require(Math.abs(ProfileV2CornerGeometry.radius(x,y,x+r,y+r)-r)<.001f,"animated radius");
            }
        }
        int oldGrayWedges=0;
        BufferedImage sampleBefore = null, sampleAfter = null;
        Color[][] palettes = {
                {new Color(0x719CCB),new Color(0x894DB0),new Color(0xE9EAEC),new Color(0xFFF5FF)},
                {new Color(0x3C4879),new Color(0x501F65),new Color(0x20242B),new Color(0x3C2451)}
        };
        for(Color[] palette: palettes){
            Color middle = new Color((int)(palette[0].getRed()*.25+palette[1].getRed()*.75),
                    (int)(palette[0].getGreen()*.25+palette[1].getGreen()*.75),
                    (int)(palette[0].getBlue()*.25+palette[1].getBlue()*.75));
            for (int listOffset: new int[]{0,48,112}){
                LinearGradientPaint gradient = new LinearGradientPaint(0,-listOffset,0,437-listOffset,
                        new float[]{0f,306f/437f,1f},new Color[]{palette[0],middle,palette[1]});
                for (int top : new int[]{12,96,280}){
                    for(int r:new int[]{13,26}){
                        BufferedImage reference = new BufferedImage(180,420,BufferedImage.TYPE_INT_ARGB);
                        gradient(reference,gradient);
                        BufferedImage before=draw(gradient,palette[3],palette[2],top,r,false);
                        BufferedImage after=draw(gradient,palette[3],palette[2],top,r,true);
                        int[][] outer={{21,top+1},{158,top+1},{21,top+70},{158,top+70}};
                        for(int[] p:outer){
                            require(before.getRGB(p[0],p[1])==palette[2].getRGB(),"old flat gray wedge reproduced");
                            require(after.getRGB(p[0],p[1])==reference.getRGB(p[0],p[1]),"new mask matches gradient exactly");
                            require(before.getRGB(p[0],p[1])!=reference.getRGB(p[0],p[1]),"old mask visibly foreign to gradient");
                            oldGrayWedges++;
                        }
                        require(after.getRGB(90,top+36)==palette[3].getRGB(),"card inner untouched");
                        require(after.getRGB(18,top+1)==reference.getRGB(18,top+1),"adjacent backdrop untouched");
                        if (sampleBefore==null){
                            sampleBefore=before; sampleAfter=after;
                        }
                    }
                }
            }
        }
        if(args.length>0){
            BufferedImage comparison = new BufferedImage(360,420,BufferedImage.TYPE_INT_ARGB);
            Graphics2D g=graphics(comparison);
            g.drawImage(sampleBefore,0,0,null);
            g.drawImage(sampleAfter,180,0,null);
            g.dispose();
            ImageIO.write(comparison,"png",new File(args[0]));
        }
        System.out.println(checks+" corner geometry/render assertions passed; "+oldGrayWedges+" old gray wedge pixels reproduced and corrected");
    }
}
