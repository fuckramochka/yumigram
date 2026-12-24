package org.telegram.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LightingColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Uses the actual Android Canvas helper, not the host geometry approximation. */
@RunWith(AndroidJUnit4.class)
public class ProfileV2CornerMaskTest {
    @Test
    public void cornersMatchLiveGradientForBothPalettesAndAnimatedSections() {
        ProfileV2CornerMask mask = new ProfileV2CornerMask();
        int[][] palettes = {{0xff719ccb,0xff894db0,0xffe9eaec,0xfff5f5ff},
                {0xff3c4879,0xff501f65,0xff20242b,0xff3c2451}};
        for (int[] colors : palettes) {
            for (int offset : new int[]{0, 48, 112}) {
                LinearGradient gradient = new LinearGradient(0,-offset,0,437-offset,
                        colors[0],colors[1], Shader.TileMode.CLAMP);
                Bitmap backdrop = Bitmap.createBitmap(180,420,Bitmap.Config.ARGB_8888);
                Bitmap card = Bitmap.createBitmap(180,420,Bitmap.Config.ARGB_8888);
                try {
                    Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
                    paint.setShader(gradient);
                    new Canvas(backdrop).drawRect(0,0,180,420,paint);
                    for (int top : new int[]{12,96,280}) {
                        for (int radius : new int[]{13,26}) {
                            Canvas canvas = new Canvas(card);
                            paint.setShader(gradient);
                            canvas.drawRect(0,0,180,420,paint);
                            paint.setShader(null);
                            paint.setColor(colors[3]);
                            int left=20, right=160, bottom=top+72;
                            canvas.drawRect(left,top,right,bottom,paint);
                            int saved = canvas.getSaveCount();
                            for (int corner=0; corner<4; corner++) {
                                int x=(corner&1)==0?left:right-radius;
                                int y=corner<2?top:bottom-radius;
                                assertTrue(mask.draw(canvas,gradient,null,corner,x,y,x+radius,y+radius));
                                assertEquals(saved,canvas.getSaveCount());
                            }
                            int[][] outer={{21,top+1},{158,top+1},{21,top+70},{158,top+70}};
                            for (int[] p:outer) {
                                assertEquals(backdrop.getPixel(p[0],p[1]),card.getPixel(p[0],p[1]));
                                assertTrue(card.getPixel(p[0],p[1])!=colors[2]);
                            }
                            assertEquals(colors[3],card.getPixel(90,top+36));
                            assertEquals(backdrop.getPixel(18,top+1),card.getPixel(18,top+1));
                        }
                    }
                } finally {
                    card.recycle();
                    backdrop.recycle();
                }
            }
        }
    }

    @Test
    public void nightBackdropAndCornersMatchAndReturnToWarmPalette() {
        ProfileV2CornerMask mask = new ProfileV2CornerMask();
        LinearGradient gradient = new LinearGradient(0, -48, 0, 389,
                0xffb967b5, 0xff7a52c4, Shader.TileMode.CLAMP);
        Bitmap backdrop = Bitmap.createBitmap(80, 80, Bitmap.Config.ARGB_8888);
        Bitmap card = Bitmap.createBitmap(80, 80, Bitmap.Config.ARGB_8888);
        try {
            Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            Canvas backdropCanvas = new Canvas(backdrop), cardCanvas = new Canvas(card);
            int warmPixel = 0;
            for (int multiplier : new int[]{255, 191, 127, 223, 255}) {
                final ColorFilter filter = multiplier == 255 ? null : new LightingColorFilter(
                        Color.rgb(multiplier, multiplier, multiplier), 0);
                paint.setShader(gradient);
                paint.setColorFilter(filter);
                backdropCanvas.drawRect(0, 0, 80, 80, paint);
                final int filteredPixel = backdrop.getPixel(5, 5);
                if (warmPixel == 0) warmPixel = filteredPixel;
                for (int shift : new int[]{16, 8, 0}) {
                    final int expected = (((warmPixel >>> shift) & 255) * multiplier + 127) / 255;
                    // Native Skia color quantization may round a shader sample
                    // one unit differently from the CPU card sample.
                    assertTrue(Math.abs(((filteredPixel >>> shift) & 255) - expected) <= 1);
                }
                if (multiplier == 255) assertEquals(warmPixel, filteredPixel);
                cardCanvas.drawRect(0, 0, 80, 80, paint);
                paint.setShader(null);
                paint.setColorFilter(null);
                paint.setColor(0xff304060);
                cardCanvas.drawRect(10, 10, 70, 70, paint);
                for (int corner = 0; corner < 4; corner++) {
                    int x = (corner & 1) == 0 ? 10 : 50;
                    int y = corner < 2 ? 10 : 50;
                    assertTrue(mask.draw(cardCanvas, gradient, filter, corner, x, y, x + 20, y + 20));
                }
                for (int[] point : new int[][]{{11,11},{68,11},{11,68},{68,68}}) {
                    assertEquals(backdrop.getPixel(point[0], point[1]), card.getPixel(point[0], point[1]));
                }
                assertEquals(0xff304060, card.getPixel(40, 40));
                assertEquals(backdrop.getPixel(5, 5), card.getPixel(5, 5));
            }
        } finally {
            card.recycle();
            backdrop.recycle();
        }
    }
}
